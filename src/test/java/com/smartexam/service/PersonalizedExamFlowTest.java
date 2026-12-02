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
import com.smartexam.exception.ExamAccessDeniedException;
import com.smartexam.exception.InvalidRequestException;
import com.smartexam.exception.NotEnoughDataException;
import com.smartexam.model.Exam;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.PrivateAudience;
import com.smartexam.model.PublicAudience;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.model.User;
import com.smartexam.util.Password;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Luồng Hướng B trong idea.md: đề riêng, đề phần yếu, quyền truy cập và kiểm tra đầu vào. */
class PersonalizedExamFlowTest {
    private static final String INHERITANCE = "OOP-06-KetTapKeThua";
    private static final String POLYMORPHISM = "OOP-08-DaHinh";

    @TempDir Path tempDir;
    private Database database;
    private ExamDao exams;
    private ExamService examService;
    private GradingService grading;
    private UserDao users;
    private long inheritanceId;
    private long polymorphismId;
    private User admin;
    private User sv1;
    private User sv2;

    @BeforeEach void setUp() {
        database = new Database(tempDir.resolve("personal.db").toString());
        TagDao tags = new TagDao(database);
        TopicDao topics = new TopicDao(database);
        QuestionDao questions = new QuestionDao(database, tags);
        AttemptDao attempts = new AttemptDao(database);
        exams = new ExamDao(database, questions);
        users = new UserDao(database);
        QuestionService questionService = new QuestionService(questions, topics, new CourseDao(database), tags, new ExtractorFactory());

        QuestionService.ImportReport report = questionService.importContent("bank.txt", bank());
        assertEquals(0, report.errors().size(), () -> report.errors().toString());
        report.ids().forEach(questionService::approve);

        inheritanceId = topicId(topics, INHERITANCE);
        polymorphismId = topicId(topics, POLYMORPHISM);
        admin = users.findByUsername("admin").orElseThrow();
        sv1 = users.createStudent("sv1", Password.hash("secret12"));
        sv2 = users.createStudent("sv2", Password.hash("secret12"));
        examService = new ExamService(exams, topics, users,
                new RandomExamGenerator(questions), new TopicExamGenerator(questions),
                new WeaknessExamGenerator(questions, attempts, new Random(42)));
        grading = new GradingService(exams, attempts, examService);
    }

    @AfterEach void tearDown() { database.close(); }

    @Test void weaknessExamFocusesOnEachStudentsOwnWeakTopic() {
        long common = examService.generate(request(12, "RANDOM", null), admin.getId());
        // sv1 giỏi Kế thừa, yếu Đa hình. sv2 ngược lại.
        submit(common, sv1, inheritanceId);
        submit(common, sv2, polymorphismId);

        long forSv1 = examService.generate(request(8, "WEAKNESS", sv1.getId()), admin.getId());
        long forSv2 = examService.generate(request(8, "WEAKNESS", sv2.getId()), admin.getId());

        assertTrue(count(forSv1, polymorphismId) > count(forSv1, inheritanceId), "Đề của sv1 phải nghiêng về Đa hình");
        assertTrue(count(forSv2, inheritanceId) > count(forSv2, polymorphismId), "Đề của sv2 phải nghiêng về Kế thừa");
        Exam exam = exams.findById(forSv1).orElseThrow();
        assertInstanceOf(PrivateAudience.class, exam.audience());
        assertEquals("Phần yếu · Riêng · sv1 · 8 câu", exam.title());
    }

    @Test void privateExamIsOnlyVisibleToItsStudentAndAdmins() {
        long common = examService.generate(request(4, "RANDOM", null), admin.getId());
        long privateForSv1 = examService.generate(request(4, "RANDOM", sv1.getId()), admin.getId());

        assertEquals(List.of(privateForSv1, common), ids(examService.list(sv1)));
        assertEquals(List.of(common), ids(examService.list(sv2)));
        assertEquals(List.of(privateForSv1, common), ids(examService.list(admin)));
        assertEquals("Riêng · sv1", examService.list(admin).get(0).audienceLabel());

        examService.get(privateForSv1, sv1);
        examService.get(privateForSv1, admin);
        assertThrows(ExamAccessDeniedException.class, () -> examService.get(privateForSv1, sv2));
        assertThrows(ExamAccessDeniedException.class, () -> grading.submit(privateForSv1, sv2, List.of()));
        assertThrows(ExamAccessDeniedException.class, () -> grading.submit(common, admin, List.of()));
        grading.start(privateForSv1, sv1);
        assertEquals(sv1.getId(), grading.submit(privateForSv1, sv1, List.of()).attempt().studentId());
    }

    @Test void invalidTargetsAreRejected() {
        assertThrows(InvalidRequestException.class, () -> examService.generate(request(4, "WEAKNESS", null), admin.getId()));
        assertThrows(InvalidRequestException.class, () -> examService.generate(request(4, "RANDOM", admin.getId()), admin.getId()));
        assertThrows(InvalidRequestException.class, () -> examService.generate(request(4, "RANDOM", 9999L), admin.getId()));
        assertThrows(NotEnoughDataException.class, () -> examService.generate(request(4, "WEAKNESS", sv1.getId()), admin.getId()));
    }

    @Test void regenerateKeepsTheOriginalAudience() {
        long exam = examService.generate(request(4, "RANDOM", sv1.getId()), admin.getId());
        examService.regenerate(exam, request(4, "RANDOM", sv2.getId()), admin.getId());
        PrivateAudience audience = (PrivateAudience) exams.findById(exam).orElseThrow().audience();
        assertEquals(sv1.getId(), audience.getStudentId());
    }

    @Test void legacyDatabaseGainsTheTargetColumnAndOldExamsStayPublic() throws Exception {
        Path legacy = tempDir.resolve("legacy.db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + legacy); Statement statement = connection.createStatement()) {
            String schema = new String(getClass().getResourceAsStream("/legacy_schema_v1.sql").readAllBytes(), StandardCharsets.UTF_8);
            for (String sql : schema.split(";")) if (!sql.isBlank()) statement.execute(sql);
            statement.execute("INSERT INTO users(username,password_hash,role) VALUES('admin','x','ADMIN')");
            statement.execute("INSERT INTO exams(title,exam_type,time_limit_sec,created_by,created_at) VALUES('Đề cũ','MIDTERM',600,1,'2026-01-01')");
        }
        try (Database upgraded = new Database(legacy.toString())) {
            boolean hasColumn = upgraded.use(c -> {
                try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("PRAGMA table_info(exams)")) {
                    while (r.next()) if (r.getString("name").equals("target_student_id")) return true;
                    return false;
                }
            });
            assertTrue(hasColumn);
            ExamDao upgradedExams = new ExamDao(upgraded, new QuestionDao(upgraded, new TagDao(upgraded)));
            assertInstanceOf(PublicAudience.class, upgradedExams.findById(1).orElseThrow().audience());
        }
    }

    // ---------- helpers ----------

    private GenerationRequest request(int count, String strategy, Long target) {
        return new GenerationRequest(count, List.of(inheritanceId, polymorphismId), List.of(), "MIXED", strategy, 600, target);
    }

    /** Trả lời đúng mọi câu thuộc {@code strongTopic}, sai mọi câu còn lại. */
    private void submit(long examId, User student, long strongTopic) {
        List<GradingService.SubmittedAnswer> answers = new ArrayList<>();
        for (Question question : exams.questions(examId)) {
            boolean right = question.getTopicId() == strongTopic;
            if (question instanceof MultipleChoiceQuestion mcq) {
                int choice = right ? mcq.getCorrectIndex() : (mcq.getCorrectIndex() + 1) % 4;
                answers.add(new GradingService.SubmittedAnswer(question.getId(), new JsonPrimitive(choice)));
            } else if (question instanceof TrueFalseQuestion tf) {
                JsonArray value = new JsonArray();
                tf.getStatements().forEach(statement -> value.add(right == statement.answer()));
                answers.add(new GradingService.SubmittedAnswer(question.getId(), value));
            }
        }
        grading.start(examId, student);
        grading.submit(examId, student, answers);
    }

    private long count(long examId, long topicId) {
        return exams.questions(examId).stream().filter(q -> q.getTopicId() == topicId).count();
    }

    private static List<Long> ids(List<ExamService.ExamListItem> items) {
        return items.stream().map(ExamService.ExamListItem::id).toList();
    }

    private static long topicId(TopicDao topics, String name) {
        return topics.findAll().stream().filter(t -> t.name().equals(name)).map(Topic::id).findFirst().orElseThrow();
    }

    /** 6 MCQ + 3 TF cho mỗi topic Kế thừa và Đa hình. */
    private static String bank() {
        StringBuilder text = new StringBuilder("#SCHEMA: 2\n#COURSE: IT3100\n");
        for (String topic : List.of(INHERITANCE, POLYMORPHISM)) {
            text.append("#TOPIC: ").append(topic).append('\n');
            for (int i = 1; i <= 6; i++) {
                text.append("[MCQ|D:1|ID:").append(topic).append("-mcq-").append(i).append("]\n")
                    .append("Q: Câu trắc nghiệm ").append(i).append(" của ").append(topic).append("?\n")
                    .append("A. Phương án đúng ").append(i).append('\n')
                    .append("B. Phương án nhiễu thứ nhất ").append(i).append('\n')
                    .append("C. Phương án nhiễu thứ hai ").append(i).append('\n')
                    .append("D. Phương án nhiễu thứ ba ").append(i).append('\n')
                    .append("ANS: A\nSOLUTION: A đúng.\n---\n");
            }
            for (int i = 1; i <= 3; i++) {
                text.append("[TF|D:2|ID:").append(topic).append("-tf-").append(i).append("]\n")
                    .append("Q: Nhận định ").append(i).append(" về ").append(topic).append(":\n")
                    .append("a. Ý thứ nhất ").append(i).append('\n')
                    .append("b. Ý thứ hai ").append(i).append('\n')
                    .append("c. Ý thứ ba ").append(i).append('\n')
                    .append("d. Ý thứ tư ").append(i).append('\n')
                    .append("ANS: D S D S\nSOLUTION: a đúng, b sai, c đúng, d sai.\n---\n");
            }
        }
        return text.toString();
    }
}
