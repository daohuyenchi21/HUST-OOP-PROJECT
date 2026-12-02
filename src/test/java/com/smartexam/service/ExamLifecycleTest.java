package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonPrimitive;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.exception.AttemptLimitException;
import com.smartexam.exception.ExamTimeExpiredException;
import com.smartexam.exception.InvalidRequestException;
import com.smartexam.exception.ResourceInUseException;
import com.smartexam.model.Course;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.model.User;
import com.smartexam.util.Password;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiểm tra các tiêu chí "Xong khi" của Bước 2 và Bước 3 trong idea.md:
 * A1 (xoá dữ liệu đang dùng), A3 (đề đúng một môn), A4 (giờ do server kiểm tra),
 * A5 (luật làm bài luyện tập / thi), A6 (không sửa câu đã có người làm).
 */
class ExamLifecycleTest {
    private static final String OOP_TOPIC = "OOP-06-KetTapKeThua";
    private static final String NET_TOPIC = "NET-01-TongQuan";

    /** Đồng hồ chỉnh tay được để giả lập thời gian trôi qua. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-01T08:00:00Z");
        void advanceSeconds(long seconds) { now = now.plusSeconds(seconds); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @TempDir Path tempDir;
    private Database database;
    private TopicDao topics;
    private CourseDao courses;
    private ExamDao exams;
    private QuestionService questionService;
    private CourseService courseService;
    private ExamService examService;
    private GradingService grading;
    private MutableClock clock;
    private User admin;
    private User student;
    private long oopCourseId;
    private long netCourseId;

    @BeforeEach void setUp() {
        database = new Database(tempDir.resolve("lifecycle.db").toString());
        TagDao tags = new TagDao(database);
        topics = new TopicDao(database);
        courses = new CourseDao(database);
        QuestionDao questions = new QuestionDao(database, tags);
        AttemptDao attempts = new AttemptDao(database);
        exams = new ExamDao(database, questions);
        UserDao users = new UserDao(database);
        questionService = new QuestionService(questions, topics, courses, tags, new ExtractorFactory());
        courseService = new CourseService(courses, topics);

        // Môn thứ hai: Mạng máy tính, có chương 1–2 (order_index đánh số riêng trong từng môn).
        oopCourseId = courses.findByCode("IT3100").map(Course::id).orElseThrow();
        netCourseId = courseService.createCourse("NET101", "Mạng máy tính");
        courseService.createTopic(netCourseId, NET_TOPIC, 1);
        courseService.createTopic(netCourseId, "NET-02-TangUngDung", 2);

        QuestionService.ImportReport report = questionService.importContent("bank.txt", bank());
        assertEquals(0, report.errors().size(), () -> report.errors().toString());
        report.ids().forEach(questionService::approve);

        admin = users.findByUsername("admin").orElseThrow();
        student = users.createStudent("sv1", Password.hash("secret12"));
        examService = new ExamService(exams, topics, users,
                new RandomExamGenerator(questions), new TopicExamGenerator(questions),
                new WeaknessExamGenerator(questions, attempts));
        clock = new MutableClock();
        grading = new GradingService(exams, attempts, examService, clock);
    }

    @AfterEach void tearDown() { database.close(); }

    // ---------------------------------------------------------------- A1

    @Test void questionTopicAndCourseInUseCannotBeDeleted() {
        long examId = generate(oopCourseId, "MIXED", 4);
        long used = exams.questions(examId).get(0).getId();
        long topicId = topicId(OOP_TOPIC);

        ResourceInUseException error = assertThrows(ResourceInUseException.class, () -> questionService.delete(used));
        assertEquals(409, error.httpStatus());
        assertTrue(error.getMessage().contains("1 đề"), error.getMessage());
        assertThrows(ResourceInUseException.class, () -> courseService.deleteTopic(topicId));
        assertThrows(ResourceInUseException.class, () -> courseService.deleteCourse(oopCourseId));

        // Câu, topic, môn chưa dùng trong đề thì vẫn xoá bình thường.
        Set<Long> inExam = exams.questions(examId).stream().map(Question::getId).collect(Collectors.toSet());
        long unused = questionService.search(topicId, null, null, null).stream()
                .map(Question::getId).filter(id -> !inExam.contains(id)).findFirst().orElseThrow();
        assertDoesNotThrow(() -> questionService.delete(unused));
        assertDoesNotThrow(() -> courseService.deleteCourse(netCourseId));
    }

    // ---------------------------------------------------------------- A3

    @Test void examWithoutTopicsOnlyUsesTheChosenCourse() {
        long examId = generate(netCourseId, "MIDTERM", 6);
        Set<Long> netTopics = topics.findByCourse(netCourseId).stream().map(Topic::id).collect(Collectors.toSet());
        assertTrue(exams.questions(examId).stream().allMatch(q -> netTopics.contains(q.getTopicId())),
                "Đề Giữa kỳ của môn Mạng chỉ được chứa câu của môn Mạng");

        long oopExam = generate(oopCourseId, "MIXED", 6);
        Set<Long> oopTopics = topics.findByCourse(oopCourseId).stream().map(Topic::id).collect(Collectors.toSet());
        assertTrue(exams.questions(oopExam).stream().allMatch(q -> oopTopics.contains(q.getTopicId())));
    }

    @Test void courseMustBeKnownWhenSeveralCoursesExist() {
        // Không chọn môn, không chọn topic, hệ thống có 2 môn → phải chọn môn.
        InvalidRequestException missing = assertThrows(InvalidRequestException.class, () -> examService.generate(
                new GenerationRequest(4, List.of(), List.of(), "MIXED", "RANDOM", 600), admin.getId()));
        assertEquals("Chọn môn học cho đề", missing.getMessage());
        // Chọn môn OOP nhưng gửi topic của môn Mạng → bị chặn.
        assertThrows(InvalidRequestException.class, () -> examService.generate(new GenerationRequest(
                4, oopCourseId, List.of(topicId(NET_TOPIC)), List.of(), "MIXED", "RANDOM", 600, null), admin.getId()));
        // Topic của hai môn trong cùng một đề → bị chặn.
        assertThrows(InvalidRequestException.class, () -> examService.generate(new GenerationRequest(
                4, List.of(topicId(OOP_TOPIC), topicId(NET_TOPIC)), List.of(), "MIXED", "RANDOM", 600, null), admin.getId()));
        // Chỉ chọn topic (không gửi môn) → suy ra môn từ topic.
        long examId = examService.generate(new GenerationRequest(
                4, List.of(topicId(NET_TOPIC)), List.of(), "MIXED", "RANDOM", 600, null), admin.getId());
        assertTrue(exams.questions(examId).stream().allMatch(q -> q.getTopicId() == topicId(NET_TOPIC)));
    }

    // ---------------------------------------------------------------- A4

    @Test void serverRejectsLateSubmissionAndReloadKeepsTheSameDeadline() {
        long examId = generate(oopCourseId, "MIXED", 4);   // 600 giây
        GradingService.StartedAttempt first = grading.start(examId, student);
        assertEquals(600, first.remainingSec());
        assertEquals(Instant.parse("2026-12-01T08:10:00Z").toString(), first.deadline());

        // Tải lại trang sau 2 phút: cùng lượt, cùng hạn chót, đồng hồ không bị đặt lại.
        clock.advanceSeconds(120);
        GradingService.StartedAttempt reload = grading.start(examId, student);
        assertEquals(first.attemptId(), reload.attemptId());
        assertEquals(first.deadline(), reload.deadline());
        assertEquals(480, reload.remainingSec());

        // Quá hạn chót + thời gian ân hạn → từ chối.
        clock.advanceSeconds(480 + GradingService.GRACE_SECONDS + 1);
        ExamTimeExpiredException late = assertThrows(ExamTimeExpiredException.class,
                () -> grading.submit(examId, student, correctAnswers(examId)));
        assertEquals(409, late.httpStatus());
        assertEquals("Đã hết giờ làm bài", late.getMessage());
    }

    @Test void submissionWithinGraceIsAcceptedAndSubmittingWithoutStartIsRejected() {
        long examId = generate(oopCourseId, "MIXED", 4);
        assertThrows(InvalidRequestException.class, () -> grading.submit(examId, student, correctAnswers(examId)));

        grading.start(examId, student);
        clock.advanceSeconds(600 + GradingService.GRACE_SECONDS - 1);
        GradingService.Submission result = grading.submit(examId, student, correctAnswers(examId));
        assertEquals(4.0, result.attempt().score());
        // Nộp lại lượt đã nộp → không có lượt đang làm.
        assertThrows(InvalidRequestException.class, () -> grading.submit(examId, student, correctAnswers(examId)));
    }

    @Test void expiredUnsubmittedAttemptIsClosedWithZeroWhenStartingAgain() {
        long examId = generate(oopCourseId, "MIXED", 4);
        long abandoned = grading.start(examId, student).attemptId();
        clock.advanceSeconds(10_000);
        long next = grading.start(examId, student).attemptId();   // luyện tập: được làm lượt mới
        assertNotEquals(abandoned, next);
        GradingService.Submission closed = grading.review(abandoned, student);
        assertEquals(0.0, closed.attempt().score());
    }

    // ---------------------------------------------------------------- A5

    @Test void examModeAllowsOneAttemptAndHidesAnswers() {
        long examId = generate(oopCourseId, "MIDTERM", 4);
        grading.start(examId, student);
        GradingService.Submission submitted = grading.submit(examId, student, correctAnswers(examId));
        assertEquals("EXAM", submitted.mode());
        assertFalse(submitted.answersRevealed());
        assertNoAnswers(submitted.results());

        AttemptLimitException limit = assertThrows(AttemptLimitException.class, () -> grading.start(examId, student));
        assertEquals("Bạn đã hết lượt làm đề này", limit.getMessage());
        assertEquals(409, limit.httpStatus());

        // Sinh viên xem lại: không có đáp án. Admin xem lại: có đáp án.
        assertNoAnswers(grading.review(submitted.attempt().id(), student).results());
        GradingService.Submission adminView = grading.review(submitted.attempt().id(), admin);
        assertTrue(adminView.answersRevealed());
        assertTrue(adminView.results().stream().allMatch(item -> item.containsKey("correctAnswer")));

        ExamService.ExamListItem item = listItem(examId);
        assertEquals("EXAM", item.mode());
        assertEquals(4.0, item.score());
    }

    @Test void practiceModeAllowsRetriesAndListsTheBestScore() {
        long examId = generate(oopCourseId, "MIXED", 4);
        grading.start(examId, student);
        GradingService.Submission best = grading.submit(examId, student, correctAnswers(examId));
        assertTrue(best.answersRevealed());
        assertTrue(best.results().stream().allMatch(item -> item.containsKey("correctAnswer")));

        grading.start(examId, student);
        GradingService.Submission worse = grading.submit(examId, student, List.of());
        assertEquals(0.0, worse.attempt().score());

        ExamService.ExamListItem item = listItem(examId);
        assertEquals("PRACTICE", item.mode());
        assertEquals(4.0, item.score(), "Luyện tập hiện điểm cao nhất, không phải lần gần nhất");
        assertEquals(worse.attempt().id(), item.attemptId(), "Nút Xem kết quả mở lượt gần nhất");
    }

    // ---------------------------------------------------------------- A6

    @Test void answeredQuestionCannotBeEditedButUnansweredCan() {
        long examId = generate(oopCourseId, "MIXED", 4);
        grading.start(examId, student);
        grading.submit(examId, student, correctAnswers(examId));
        long answered = exams.questions(examId).get(0).getId();
        String edit = "{\"type\":\"MCQ\",\"topic\":\"" + OOP_TOPIC + "\",\"content\":\"Nội dung đã sửa?\","
                + "\"options\":[\"a\",\"b\",\"c\",\"d\"],\"answer\":0,\"solution\":\"s\"}";

        ResourceInUseException error = assertThrows(ResourceInUseException.class, () -> questionService.update(answered, edit));
        assertEquals(409, error.httpStatus());

        Set<Long> inExam = exams.questions(examId).stream().map(Question::getId).collect(Collectors.toSet());
        long fresh = questionService.search(topicId(OOP_TOPIC), null, null, null).stream()
                .map(Question::getId).filter(id -> !inExam.contains(id)).findFirst().orElseThrow();
        assertDoesNotThrow(() -> questionService.update(fresh, edit));
    }

    // ---------------------------------------------------------------- helpers

    private long generate(long courseId, String type, int count) {
        return examService.generate(new GenerationRequest(count, courseId, List.of(), List.of(),
                type, "RANDOM", 600, null), admin.getId());
    }

    private long topicId(String name) {
        return topics.findAll().stream().filter(t -> t.name().equals(name)).map(Topic::id).findFirst().orElseThrow();
    }

    private ExamService.ExamListItem listItem(long examId) {
        return examService.list(student).stream().filter(item -> item.id() == examId).findFirst().orElseThrow();
    }

    private List<GradingService.SubmittedAnswer> correctAnswers(long examId) {
        List<GradingService.SubmittedAnswer> answers = new ArrayList<>();
        for (Question question : exams.questions(examId)) {
            if (question instanceof MultipleChoiceQuestion mcq) {
                answers.add(new GradingService.SubmittedAnswer(question.getId(), new JsonPrimitive(mcq.getCorrectIndex())));
            } else if (question instanceof TrueFalseQuestion tf) {
                JsonArray value = new JsonArray();
                tf.getStatements().forEach(statement -> value.add(statement.answer()));
                answers.add(new GradingService.SubmittedAnswer(question.getId(), value));
            }
        }
        return answers;
    }

    private static void assertNoAnswers(List<Map<String, Object>> results) {
        for (Map<String, Object> item : results) {
            for (String key : List.of("correctAnswer", "explanations", "solution", "analysis", "hint", "reasoning")) {
                assertFalse(item.containsKey(key), "Đề thi không được trả " + key);
            }
            assertTrue(item.containsKey("score"));
        }
    }

    /** 6 câu OOP (chương 6) và 6 câu Mạng (chương 1), đủ để sinh đề của từng môn. */
    private static String bank() {
        StringBuilder text = new StringBuilder("#SCHEMA: 2\n");
        appendTopic(text, "IT3100", OOP_TOPIC);
        appendTopic(text, "NET101", NET_TOPIC);
        return text.toString();
    }

    private static void appendTopic(StringBuilder text, String course, String topic) {
        text.append("#COURSE: ").append(course).append('\n').append("#TOPIC: ").append(topic).append('\n');
        for (int i = 1; i <= 4; i++) {
            text.append("[MCQ|D:1|ID:").append(topic).append("-mcq-").append(i).append("]\n")
                .append("Q: Câu trắc nghiệm ").append(i).append(" của ").append(topic).append("?\n")
                .append("A. Phương án đúng ").append(i).append('\n')
                .append("B. Phương án nhiễu thứ nhất ").append(i).append('\n')
                .append("C. Phương án nhiễu thứ hai ").append(i).append('\n')
                .append("D. Phương án nhiễu thứ ba ").append(i).append('\n')
                .append("ANS: A\nSOLUTION: A đúng.\n---\n");
        }
        for (int i = 1; i <= 2; i++) {
            text.append("[TF|D:2|ID:").append(topic).append("-tf-").append(i).append("]\n")
                .append("Q: Nhận định ").append(i).append(" về ").append(topic).append(":\n")
                .append("a. Ý thứ nhất ").append(i).append('\n')
                .append("b. Ý thứ hai ").append(i).append('\n')
                .append("c. Ý thứ ba ").append(i).append('\n')
                .append("d. Ý thứ tư ").append(i).append('\n')
                .append("ANS: D S D S\nSOLUTION: a đúng, b sai, c đúng, d sai.\n---\n");
        }
    }
}
