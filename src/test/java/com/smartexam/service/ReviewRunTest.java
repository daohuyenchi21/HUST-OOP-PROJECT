package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.ReviewDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.Question;
import com.smartexam.model.User;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lần làm lại tập câu hỏi: lưu như một lượt đã nộp, báo cáo, và ảnh hưởng khi đề bị xóa hoặc tạo lại. */
class ReviewRunTest {
    @TempDir Path tempDir;

    @Test void onSqlite() {
        try (Database database = new Database(tempDir.resolve("run.db").toString())) { scenario(database); }
    }

    @Test void onPostgres() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            try (Database database = new Database(postgres.getJdbcUrl("postgres", "postgres"))) { scenario(database); }
        }
    }

    private static JsonElement pick(int index) { return new JsonPrimitive(index); }

    private static String bankJson(String topic) {
        JsonArray questions = new JsonArray();
        for (int i = 1; i <= 12; i++) {
            JsonObject q = new JsonObject();
            q.addProperty("id", "run-" + i);
            q.addProperty("type", "MCQ");
            q.addProperty("topic", topic);
            q.addProperty("difficulty", 2);
            q.addProperty("content", "Câu " + i + "\n```java\nint x = " + i + ";\n```\nGiá trị là gì?");
            JsonArray options = new JsonArray();
            for (String o : new String[]{"A" + i, "B" + i, "C" + i, "D" + i}) options.add(o);
            q.add("options", options);
            q.addProperty("answer", 1);
            q.addProperty("solution", "Lời giải " + i);
            questions.add(q);
        }
        JsonObject root = new JsonObject();
        root.addProperty("schema", 2);
        root.addProperty("course", "IT3100");
        root.add("questions", questions);
        return root.toString();
    }

    private static long count(Database database, String sql) {
        return database.use(c -> { try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) { r.next(); return r.getLong(1); } });
    }

    static void scenario(Database database) {
        TagDao tags = new TagDao(database);
        TopicDao topics = new TopicDao(database);
        QuestionDao questions = new QuestionDao(database, tags);
        AttemptDao attempts = new AttemptDao(database);
        ExamDao exams = new ExamDao(database, questions);
        QuestionService bank = new QuestionService(questions, topics, new CourseDao(database), tags, new ExtractorFactory());
        ExamService examService = new ExamService(exams, topics, new RandomExamGenerator(questions), new TopicExamGenerator(questions),
            new WeaknessExamGenerator(questions, attempts), new BalancedExamGenerator(questions));
        GradingService grading = new GradingService(exams, attempts);
        ReviewService reviews = new ReviewService(new ReviewDao(database), questions, exams, attempts, topics);
        ExamAdminService admin = new ExamAdminService(exams, questions, bank);
        UserDao users = new UserDao(database);
        long adminId = users.findByUsername("admin").orElseThrow().getId();
        AuthService auth = new AuthService(users);
        bank.importContent("run.json", bankJson(topics.findAll().get(1).name())).ids().forEach(bank::approve);

        long examA = examService.generate(new GenerationRequest(6, List.of(), List.of(), "MIXED", "RANDOM", 600), adminId);
        long examB = examService.generate(new GenerationRequest(6, List.of(), List.of(), "MIXED", "RANDOM", 600), adminId);
        User alice = auth.register("alice", "secret12");
        List<Question> a = exams.questions(examA);

        // thi đề A: đúng 2 câu đầu, sai 3 câu kế, bỏ trống câu cuối; đánh dấu thêm câu đúng đầu tiên -> tập có 4 câu
        grading.start(examA, alice.getId());
        reviews.setFlag(alice.getId(), a.get(0).getId(), true);
        grading.submit(examA, alice.getId(), List.of(
            new GradingService.SubmittedAnswer(a.get(0).getId(), pick(1)), new GradingService.SubmittedAnswer(a.get(1).getId(), pick(1)),
            new GradingService.SubmittedAnswer(a.get(2).getId(), pick(0)), new GradingService.SubmittedAnswer(a.get(3).getId(), pick(0)),
            new GradingService.SubmittedAnswer(a.get(4).getId(), pick(0))), true);
        Set<Long> expected = Set.of(a.get(0).getId(), a.get(2).getId(), a.get(3).getId(), a.get(4).getId(), a.get(5).getId());
        assertEquals(expected, reviews.list(alice.getId()).stream().map(m -> (Long) m.get("id")).collect(Collectors.toSet()));
        assertTrue(reviews.list(alice.getId()).stream().allMatch(m -> m.containsKey("examTitle")));

        // làm lại lần 1: a0 đúng, a2 đúng, a3 sai, a4 bỏ trống, a5 sai -> còn 3 câu
        GradingService.Submission run = reviews.submitRun(alice.getId(), List.of(
            new GradingService.SubmittedAnswer(a.get(0).getId(), pick(1)), new GradingService.SubmittedAnswer(a.get(2).getId(), pick(1)),
            new GradingService.SubmittedAnswer(a.get(3).getId(), pick(2)), new GradingService.SubmittedAnswer(a.get(4).getId(), null),
            new GradingService.SubmittedAnswer(a.get(5).getId(), pick(3))));
        assertEquals(5, run.results().size());
        assertEquals(2.0, run.attempt().score());
        assertEquals(Set.of(a.get(3).getId(), a.get(4).getId(), a.get(5).getId()), reviews.list(alice.getId()).stream().map(m -> (Long) m.get("id")).collect(Collectors.toSet()));
        Map<String, Object> report = run.report();
        assertEquals(2, ((Number) report.get("correct")).intValue());
        assertEquals(5, ((Number) report.get("total")).intValue());
        assertEquals(40L, ((Number) report.get("percent")).longValue());
        assertEquals(3, ((Number) report.get("remaining")).intValue());
        assertFalse(report.containsKey("previous"));
        List<?> wrongItems = (List<?>) report.get("wrongItems");
        assertEquals(3, wrongItems.size());
        Map<?, ?> first = (Map<?, ?>) wrongItems.get(0);
        assertTrue(((Number) first.get("timesWrong")).intValue() >= 1);
        assertTrue(first.get("preview").toString().contains("‹mã›"), "đề bài được rút gọn, mã nguồn thu gọn");
        assertEquals(5, ((List<?>) report.get("byTopic")).stream().mapToInt(t -> ((Number) ((Map<?, ?>) t).get("total")).intValue()).sum());

        // xem lại kết quả lần làm lại sau này vẫn có báo cáo; lượt thi thường thì không
        GradingService.Submission again = reviews.withReport(grading.review(run.attempt().id(), alice.getId(), false));
        assertTrue(again.attempt().isReview());
        assertEquals(5, again.report().get("total") instanceof Number n ? n.intValue() : -1);
        assertEquals(null, reviews.withReport(grading.review(attempts.history(alice.getId()).stream().filter(h -> !h.isReview()).findFirst().orElseThrow().id(), alice.getId(), false)).report());

        // lần 2 có "so với lần trước"
        GradingService.Submission run2 = reviews.submitRun(alice.getId(), List.of(new GradingService.SubmittedAnswer(a.get(3).getId(), pick(1))));
        assertEquals(2.0, ((Number) ((Map<?, ?>) run2.report().get("previous")).get("score")).doubleValue());

        // thống kê và lịch sử có cả lượt làm lại; danh sách đề không lộ đề chứa riêng
        assertEquals(1 + 2, attempts.history(alice.getId()).size());
        assertTrue(examService.list(alice.getId()).stream().noneMatch(e -> e.title().equals("Tập câu hỏi cần làm lại")));

        // đề B chưa ai thi nhưng một câu đã bị làm lại -> không tạo lại được đề; xóa đề A kéo theo câu trả lời làm lại, không lỗi khóa ngoại
        List<Question> b = exams.questions(examB);
        reviews.setFlag(alice.getId(), b.get(0).getId(), true);
        reviews.submitRun(alice.getId(), List.of(new GradingService.SubmittedAnswer(b.get(0).getId(), pick(3))));
        assertThrows(IllegalArgumentException.class, () -> examService.regenerate(examB, new GenerationRequest(4, List.of(), List.of(), "MIXED", "RANDOM", 600), adminId));
        long runsBefore = count(database, "SELECT COUNT(*) FROM attempts WHERE kind='REVIEW'");
        admin.delete(examA);
        assertEquals(0, count(database, "SELECT COUNT(*) FROM answers a JOIN questions q ON q.id=a.question_id WHERE q.exam_id=" + examA));
        assertEquals(1, count(database, "SELECT COUNT(*) FROM attempts WHERE kind='REVIEW'"), "chỉ còn lượt làm lại có câu trả lời của đề B (đã có " + runsBefore + ")");
        assertTrue(reviews.list(alice.getId()).stream().noneMatch(m -> Long.valueOf(examA).equals(m.get("examId"))));
        assertEquals(1, count(database, "SELECT COUNT(*) FROM exams WHERE created_by=" + alice.getId()), "đề chứa riêng còn nguyên");
    }
}
