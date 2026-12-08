package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamCourseBackfill;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.ProgressDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.ReviewDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.Course;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;
import com.smartexam.model.User;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tiến độ theo môn → chủ đề → tag (lần trả lời gần nhất của từng câu) và môn của đề. */
class ProgressServiceTest {
    @TempDir Path tempDir;

    private static JsonElement pick(int index) { return new JsonPrimitive(index); }

    private static JsonObject mcq(String id, String course, String topic, String... tags) {
        JsonObject q = new JsonObject();
        q.addProperty("id", id); q.addProperty("type", "MCQ"); q.addProperty("course", course); q.addProperty("topic", topic);
        q.addProperty("difficulty", 2); q.addProperty("content", "Câu " + id); q.addProperty("solution", "Giải " + id);
        JsonArray tagArray = new JsonArray();
        for (String tag : tags) tagArray.add(tag);
        q.add("tags", tagArray);
        JsonArray options = new JsonArray();
        for (String text : List.of("a " + id, "b " + id, "c " + id, "d " + id)) options.add(text);
        q.add("options", options);
        q.addProperty("answer", 1);
        return q;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> topicRow(Map<String, Object> course, String name) {
        return ((List<Map<String, Object>>) course.get("topics")).stream().filter(row -> row.get("name").equals(name)).findFirst().orElseThrow();
    }

    private static double mastery(Map<String, Object> row) { return ((Number) row.get("mastery")).doubleValue(); }

    private void scenario(Database database) {
        TagDao tags = new TagDao(database);
        TopicDao topics = new TopicDao(database);
        CourseDao courses = new CourseDao(database);
        QuestionDao questions = new QuestionDao(database, tags);
        AttemptDao attempts = new AttemptDao(database);
        ExamDao exams = new ExamDao(database, questions);
        QuestionService bank = new QuestionService(questions, topics, courses, tags, new ExtractorFactory());
        ExamService examService = new ExamService(exams, topics, new RandomExamGenerator(questions), new TopicExamGenerator(questions),
            new WeaknessExamGenerator(questions, attempts), new BalancedExamGenerator(questions));
        GradingService grading = new GradingService(exams, attempts);
        ReviewService reviews = new ReviewService(new ReviewDao(database), questions, exams, attempts, topics);
        ProgressService progress = new ProgressService(new ProgressDao(database), courses, topics);
        UserDao users = new UserDao(database);
        long adminId = users.findByUsername("admin").orElseThrow().getId();
        User alice = new AuthService(users).register("alice", "secret12");

        long oop = courses.findByCode("IT3100").orElseThrow().id();
        long net = courses.create(new Course(0, "IT3080", "Mạng máy tính"));
        topics.create(new Topic(0, net, "NET-01-A", 1));
        String oopTopic = topics.findByCourse(oop).get(0).name();
        JsonArray all = new JsonArray();
        for (int i = 0; i < 4; i++) all.add(mcq("o" + i, "IT3100", oopTopic, "code-tracing"));
        for (int i = 4; i < 6; i++) all.add(mcq("o" + i, "IT3100", oopTopic, "ly-thuyet"));
        for (int i = 0; i < 4; i++) all.add(mcq("n" + i, "IT3080", "NET-01-A", "theory"));
        JsonObject root = new JsonObject();
        root.addProperty("schema", 2);
        root.add("questions", all);
        QuestionService.ImportReport report = bank.importContent("p.json", root.toString());
        assertEquals(0, report.errors().size(), report.errors().toString());
        report.ids().forEach(bank::approve);

        long examA = examService.generate(new GenerationRequest(6, List.of(), List.of(), "MIXED", "RANDOM", 600, 1, 10, null, oop), adminId);
        long examB = examService.generate(new GenerationRequest(6, List.of(), List.of(), "MIXED", "RANDOM", 600, 1, 10, null, oop), adminId);
        long examC = examService.generate(new GenerationRequest(4, List.of(), List.of(), "MIXED", "RANDOM", 600, 1, 10, null, net), adminId);
        // Môn của đề được lưu khi tạo.
        assertEquals(oop, exams.findById(examA).orElseThrow().courseId());
        assertEquals(net, exams.findById(examC).orElseThrow().courseId());
        List<Long> listedCourses = examService.list(alice.getId()).stream().map(ExamService.ExamListItem::courseId).toList();
        assertEquals(2, listedCourses.stream().filter(id -> id == oop).count());
        assertEquals(1, listedCourses.stream().filter(id -> id == net).count());

        List<Question> a = exams.questions(examA);
        // Đề A: đúng 2 câu đầu, sai 4 câu còn lại.
        grading.start(examA, alice.getId());
        List<GradingService.SubmittedAnswer> first = new ArrayList<>();
        for (int i = 0; i < a.size(); i++) first.add(new GradingService.SubmittedAnswer(a.get(i).getId(), pick(i < 2 ? 1 : 0)));
        grading.submit(examA, alice.getId(), first, true);
        Map<String, Object> afterA = progress.course(alice.getId(), oop);
        assertEquals(6L, afterA.get("answered"));
        assertEquals(2.0 / 6, mastery(topicRow(afterA, oopTopic)), 1e-9);

        // Làm lại tập: sửa đúng 2 câu sai. Thành thạo theo lần trả lời gần nhất: 4/6 (tính tích lũy sẽ chỉ là 6/12).
        List<GradingService.SubmittedAnswer> fix = new ArrayList<>();
        for (Map<String, Object> item : reviews.list(alice.getId())) fix.add(new GradingService.SubmittedAnswer((Long) item.get("id"), pick(1)));
        assertEquals(4, fix.size());
        reviews.submitRun(alice.getId(), new ArrayList<>(fix.subList(0, 2)));
        Map<String, Object> afterReview = progress.course(alice.getId(), oop);
        assertEquals(6L, afterReview.get("answered"));
        assertEquals(4.0 / 6, mastery(topicRow(afterReview, oopTopic)), 1e-9);
        assertEquals(2L, afterReview.get("reviewCount"));

        // Đề B chứa bản sao của cùng 6 câu: vẫn là 6 câu đã gặp, làm đúng hết thì thành thạo 100%.
        List<Question> b = exams.questions(examB);
        grading.start(examB, alice.getId());
        grading.submit(examB, alice.getId(), b.stream().map(q -> new GradingService.SubmittedAnswer(q.getId(), pick(1))).toList(), true);
        Map<String, Object> afterB = progress.course(alice.getId(), oop);
        assertEquals(6L, afterB.get("answered"));
        assertEquals(1.0, mastery(topicRow(afterB, oopTopic)), 1e-9);
        assertEquals(6L, afterB.get("approved"));
        assertEquals(2L, afterB.get("examAttempts"));
        assertEquals((2.0 / 6 + 1.0) / 2 * 100, ((Number) afterB.get("averagePercent")).doubleValue(), 1e-9);
        assertEquals(3, ((List<?>) afterB.get("history")).size());   // đề A, lượt làm lại, đề B

        // Tag trong chủ đề: code-tracing 4 câu đã gặp, ly-thuyet 2 câu.
        @SuppressWarnings("unchecked") List<Map<String, Object>> tagRows = (List<Map<String, Object>>) topicRow(afterB, oopTopic).get("tags");
        Map<String, Map<String, Object>> byName = tagRows.stream().collect(Collectors.toMap(row -> (String) row.get("name"), row -> row));
        assertEquals(4L, byName.get("code-tracing").get("answered"));
        assertEquals(4L, byName.get("code-tracing").get("approved"));
        assertEquals(2L, byName.get("ly-thuyet").get("answered"));
        // Yếu nhất chỉ xét chủ đề/tag đã gặp ít nhất 3 câu: ly-thuyet (2 câu) bị loại.
        @SuppressWarnings("unchecked") List<Map<String, Object>> weakTags = (List<Map<String, Object>>) afterB.get("weakestTags");
        assertEquals(List.of("code-tracing"), weakTags.stream().map(row -> row.get("name")).toList());

        // Môn thứ hai tách biệt.
        List<Question> c = exams.questions(examC);
        grading.start(examC, alice.getId());
        List<GradingService.SubmittedAnswer> netAnswers = new ArrayList<>();
        for (int i = 0; i < c.size(); i++) netAnswers.add(new GradingService.SubmittedAnswer(c.get(i).getId(), pick(i < 2 ? 1 : 0)));
        grading.submit(examC, alice.getId(), netAnswers, true);
        Map<String, Object> netProgress = progress.course(alice.getId(), net);
        assertEquals(4L, netProgress.get("answered"));
        assertEquals(0.5, mastery(topicRow(netProgress, "NET-01-A")), 1e-9);
        assertEquals(1L, netProgress.get("examAttempts"));
        assertEquals(2L, netProgress.get("reviewCount"));
        assertEquals(6L, progress.course(alice.getId(), oop).get("answered"));
        List<Map<String, Object>> overview = progress.overview(alice.getId());
        assertEquals(2, overview.size());
        assertEquals(List.of(6L, 4L), overview.stream().map(row -> (Long) row.get("answered")).sorted((x, y) -> Long.compare(y, x)).toList());

        // Chủ đề chưa làm: thành thạo rỗng, không chia cho 0.
        Map<String, Object> untouched = topicRow(progress.course(alice.getId(), oop), topics.findByCourse(oop).get(1).name());
        assertNull(untouched.get("mastery"));
        assertEquals(0L, untouched.get("answered"));
        assertThrows(IllegalArgumentException.class, () -> progress.course(alice.getId(), 999_999L));

        // Tập "cần làm lại" tách theo môn: mỗi môn 2 câu, tổng 4.
        assertEquals(2, reviews.list(alice.getId(), oop).size());
        assertEquals(2, reviews.list(alice.getId(), net).size());
        assertEquals(4, reviews.list(alice.getId()).size());
        List<GradingService.SubmittedAnswer> oopRun = reviews.list(alice.getId(), oop).stream().map(m -> new GradingService.SubmittedAnswer((Long) m.get("id"), pick(1))).toList();
        List<GradingService.SubmittedAnswer> netRun = reviews.list(alice.getId(), net).stream().map(m -> new GradingService.SubmittedAnswer((Long) m.get("id"), pick(1))).toList();
        List<GradingService.SubmittedAnswer> mixed = new ArrayList<>(oopRun);
        mixed.addAll(netRun);
        assertThrows(IllegalArgumentException.class, () -> reviews.submitRun(alice.getId(), mixed));   // không chọn môn mà gửi lẫn hai môn
        // Chọn môn IT3080: câu của môn khác trong danh sách gửi lên bị bỏ qua, chỉ làm lại IT3080.
        GradingService.Submission netSubmission = reviews.submitRun(alice.getId(), net, mixed);
        assertEquals(2, netSubmission.results().size());
        assertEquals(net, ((Number) netSubmission.report().get("courseId")).longValue());
        assertEquals(0, ((Number) netSubmission.report().get("remaining")).intValue());
        assertTrue(!netSubmission.report().containsKey("previous"), "lần làm lại trước là của môn khác nên không so sánh");
        assertEquals(2, reviews.list(alice.getId(), oop).size());
        assertEquals(0, reviews.list(alice.getId(), net).size());
        assertEquals(0L, progress.course(alice.getId(), net).get("reviewCount"));
        assertEquals(2L, progress.course(alice.getId(), oop).get("reviewCount"));
        assertTrue(((List<?>) progress.course(alice.getId(), net).get("history")).size() >= 2);   // đề thi + lượt làm lại thuộc môn IT3080
        // Làm lại IT3100 lần nữa: so sánh với lần làm lại IT3100 trước đó.
        GradingService.Submission oopSubmission = reviews.submitRun(alice.getId(), oop, oopRun);
        assertTrue(oopSubmission.report().containsKey("previous"));
        assertEquals(0, ((Number) oopSubmission.report().get("remaining")).intValue());
        List<Map<String, Object>> overviewAfter = progress.overview(alice.getId());
        assertTrue(overviewAfter.stream().allMatch(row -> ((Number) row.get("reviewCount")).intValue() == 0));

        // Môn của đề: điền lại cho đề cũ thiếu môn, và không thêm câu của môn khác vào đề.
        database.use(conn -> { try (var st = conn.createStatement()) { st.executeUpdate("UPDATE exams SET course_id=NULL"); } return null; });
        assertNull(exams.findById(examA).orElseThrow().courseId());
        assertTrue(ExamCourseBackfill.run(database) >= 3);
        assertEquals(oop, exams.findById(examA).orElseThrow().courseId());
        assertEquals(net, exams.findById(examC).orElseThrow().courseId());
        assertEquals(0, ExamCourseBackfill.run(database));   // chạy lại không đổi gì
        Question netBank = questions.search(null, "APPROVED", "MCQ", null).stream().filter(q -> "Câu n0".equals(q.getContent())).findFirst().orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> exams.addQuestion(examA, netBank.getId()));
        assertNotNull(exams.findById(examC));
    }

    @Test void onSqlite() {
        try (Database database = new Database(tempDir.resolve("progress.db").toString())) { scenario(database); }
    }

    @Test void onPostgres() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            try (Database database = new Database(postgres.getJdbcUrl("postgres", "postgres"))) { scenario(database); }
        }
    }
}
