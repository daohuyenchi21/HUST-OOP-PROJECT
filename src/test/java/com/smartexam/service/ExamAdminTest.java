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
import com.smartexam.model.MultipleChoiceQuestion;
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

/** Quản lý nội dung đề đã tạo: sửa, gỡ, thêm câu, đồng bộ từ ngân hàng và xóa đề. */
class ExamAdminTest {
    @TempDir Path tempDir;

    private record Env(Database database, QuestionDao questions, ExamDao exams, QuestionService bank, ExamService examService,
                       ExamAdminService admin, GradingService grading, ReviewService reviews, AuthService auth, long adminId, String topicName) {}

    private static Env env(Database database) {
        TagDao tags = new TagDao(database);
        TopicDao topics = new TopicDao(database);
        QuestionDao questions = new QuestionDao(database, tags);
        AttemptDao attempts = new AttemptDao(database);
        ExamDao exams = new ExamDao(database, questions);
        QuestionService bank = new QuestionService(questions, topics, new CourseDao(database), tags, new ExtractorFactory());
        ExamService examService = new ExamService(exams, topics, new RandomExamGenerator(questions), new TopicExamGenerator(questions),
            new WeaknessExamGenerator(questions, attempts), new BalancedExamGenerator(questions));
        UserDao users = new UserDao(database);
        Env env = new Env(database, questions, exams, bank, examService, new ExamAdminService(exams, questions, bank), new GradingService(exams, attempts),
            new ReviewService(new ReviewDao(database), questions, exams, attempts, topics), new AuthService(users), users.findByUsername("admin").orElseThrow().getId(), topics.findAll().get(1).name());
        QuestionService.ImportReport report = bank.importContent("a.json", bankJson(env.topicName(), "v1"));
        assertEquals(0, report.errors().size(), report.errors().toString());
        report.ids().forEach(bank::approve);
        return env;
    }

    private static String bankJson(String topic, String stamp) {
        JsonArray questions = new JsonArray();
        for (int i = 1; i <= 10; i++) questions.add(editorJson("adm-" + i, topic, "Câu " + i + " " + stamp, 1));
        JsonObject root = new JsonObject();
        root.addProperty("schema", 2);
        root.addProperty("course", "IT3100");
        root.add("questions", questions);
        return root.toString();
    }

    /** JSON một câu MCQ ở định dạng trình sửa; {@code answer} là chỉ số đáp án đúng. */
    private static JsonObject editorJson(String id, String topic, String content, int answer) {
        JsonObject q = new JsonObject();
        q.addProperty("id", id);
        q.addProperty("type", "MCQ");
        q.addProperty("topic", topic);
        q.addProperty("difficulty", 2);
        q.addProperty("content", content);
        JsonArray options = new JsonArray();
        for (String o : new String[]{"một", "hai", "ba", "bốn"}) options.add(o);
        q.add("options", options);
        q.addProperty("answer", answer);
        q.addProperty("solution", "Lời giải");
        return q;
    }

    private static JsonElement pick(int index) { return new JsonPrimitive(index); }

    private static long count(Database database, String sql) {
        return database.use(c -> { try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) { r.next(); return r.getLong(1); } });
    }

    @Test void adminOperationsOnSqlite() {
        try (Database database = new Database(tempDir.resolve("admin.db").toString())) { scenario(database); }
    }

    @Test void adminOperationsOnPostgres() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            try (Database database = new Database(postgres.getJdbcUrl("postgres", "postgres"))) { scenario(database); }
        }
    }

    static void scenario(Database database) {
        Env env = env(database);
        long examA = env.examService().generate(new GenerationRequest(5, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
        long examB = env.examService().generate(new GenerationRequest(5, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
        List<Question> a = env.exams().questions(examA);
        List<Question> b = env.exams().questions(examB);
        User alice = env.auth().register("alice", "secret12");
        User bob = env.auth().register("bob", "secret12");

        // alice nộp đề A: câu 1 đúng, câu 2 sai, còn lại bỏ trống
        env.grading().start(examA, alice.getId());
        GradingService.Submission aliceResult = env.grading().submit(examA, alice.getId(), List.of(
            new GradingService.SubmittedAnswer(a.get(0).getId(), pick(1)),
            new GradingService.SubmittedAnswer(a.get(1).getId(), pick(0))), true);
        assertEquals(1.0, aliceResult.attempt().score());
        Question third = b.get(2);
        env.reviews().setFlag(bob.getId(), third.getId(), true);

        // --- sửa bản sao CHƯA ai làm (đề B): sửa tại chỗ, id không đổi, tập "cần làm lại" của bob theo bản mới ---
        env.admin().update(examB, third.getId(), editorJson("adm-x", env.topicName(), "Đã sửa trong đề B", 2).toString());
        Question edited = env.questions().findById(third.getId()).orElseThrow();
        assertEquals("Đã sửa trong đề B", edited.getContent());
        assertEquals(2, ((MultipleChoiceQuestion) edited).getCorrectIndex());
        assertEquals(third.getSourceQuestionId(), edited.getSourceQuestionId());
        assertEquals("Đã sửa trong đề B", env.reviews().list(bob.getId()).get(0).get("content"));
        assertEquals(0, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id=" + examB + " AND id NOT IN (SELECT question_id FROM exam_questions WHERE exam_id=" + examB + ")"));
        assertTrue(env.questions().findById(third.getSourceQuestionId()).orElseThrow().getContent().endsWith("v1"), "ngân hàng không đổi");
        assertThrows(IllegalArgumentException.class, () -> env.admin().update(examB, third.getId(), "{\"type\":\"MCQ\"}"));
        assertThrows(IllegalArgumentException.class, () -> env.admin().update(examA, third.getId(), editorJson("x", env.topicName(), "x", 0).toString()), "câu không thuộc đề");

        // --- sửa bản sao ĐÃ có người làm (a[0]): kết quả của alice giữ nguyên, người làm sau chấm theo bản mới ---
        Question first = a.get(0);
        env.admin().update(examA, first.getId(), editorJson("adm-y", env.topicName(), "Đề A câu 1 sau khi sửa đáp án", 3).toString());
        assertEquals(first.getId(), env.exams().questions(examA).get(0).getId(), "id bản sao hiện hành không đổi");
        assertEquals(1, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id=" + examA + " AND id NOT IN (SELECT question_id FROM exam_questions WHERE exam_id=" + examA + ")"),
            "một hàng lịch sử giữ nội dung cũ");
        GradingService.Submission old = env.grading().review(aliceResult.attempt().id(), alice.getId(), false);
        assertEquals(5, old.results().size());
        assertEquals(1.0, old.attempt().score());
        assertEquals(5.0, old.maxScore());
        assertTrue(old.results().stream().anyMatch(r -> String.valueOf(r.get("content")).startsWith("Câu ") && String.valueOf(r.get("content")).endsWith("v1")), "kết quả cũ hiện nội dung cũ");
        assertTrue(old.results().stream().noneMatch(r -> String.valueOf(r.get("content")).contains("sau khi sửa")));
        env.grading().start(examA, bob.getId());
        GradingService.Submission bobResult = env.grading().submit(examA, bob.getId(), List.of(new GradingService.SubmittedAnswer(first.getId(), pick(3))), true);
        assertEquals(1.0, bobResult.attempt().score(), "bob được chấm theo đáp án mới (chỉ số 3)");

        // --- gỡ câu: chưa ai làm thì xóa hẳn (kể cả mục cần làm lại); đã có người làm thì giữ lại cho kết quả cũ ---
        Question fourth = a.get(3);
        env.reviews().setFlag(bob.getId(), fourth.getId(), true);
        env.admin().remove(examA, fourth.getId());
        assertTrue(env.questions().findById(fourth.getId()).isPresent() && env.exams().hasAnswers(fourth.getId()), "bản sao đã có người làm được giữ cho kết quả cũ");
        Question unused = b.get(4);
        env.admin().remove(examB, unused.getId());
        assertTrue(env.questions().findById(unused.getId()).isEmpty(), "bản sao chưa ai làm bị xóa hẳn");
        assertEquals(4, env.exams().questions(examA).size());
        assertEquals(0, count(database, "SELECT COUNT(*) FROM user_question_state WHERE question_id=" + fourth.getId()));
        env.admin().remove(examA, a.get(1).getId());
        assertEquals(3, env.exams().questions(examA).size());
        assertEquals(5, env.grading().review(aliceResult.attempt().id(), alice.getId(), false).results().size(), "kết quả cũ vẫn đủ 5 câu");
        long bobOldAttempt = bobResult.attempt().id();
        assertEquals(5, env.grading().review(bobOldAttempt, bob.getId(), false).results().size());
        env.admin().remove(examA, a.get(4).getId());
        assertEquals(2, env.exams().questions(examA).size());
        env.admin().remove(examA, a.get(0).getId());
        assertThrows(IllegalArgumentException.class, () -> env.admin().remove(examA, third.getId()), "đề phải còn ít nhất một câu");
        assertEquals(1, env.exams().questions(examA).size());

        // --- thêm câu từ ngân hàng ---
        long bankId = env.questions().search(null, "APPROVED", null, null).stream().filter(q -> q.getContent().endsWith("v1"))
            .map(Question::getId).filter(id -> env.exams().questions(examA).stream().noneMatch(q -> id.equals(q.getSourceQuestionId()))).findFirst().orElseThrow();
        long added = env.admin().add(examA, bankId);
        assertEquals(2, env.exams().questions(examA).size());
        assertEquals(added, env.exams().questions(examA).get(1).getId());
        assertEquals(examA, env.questions().findById(added).orElseThrow().getExamId());
        assertThrows(IllegalArgumentException.class, () -> env.admin().add(examA, bankId), "đề đã có câu này");
        assertThrows(IllegalArgumentException.class, () -> env.admin().add(examA, added), "không thêm bản sao của đề khác");

        // --- đồng bộ từ ngân hàng ---
        long src = env.exams().questions(examB).get(0).getSourceQuestionId();
        Question bankQ = env.questions().findById(src).orElseThrow();
        env.bank().importContent("a.json", bankJson(env.topicName(), "v2")).ids().forEach(env.bank()::approve);
        List<Map<String, Object>> copies = env.admin().copiesOf(src);
        assertTrue(copies.stream().anyMatch(c -> (long) c.get("examId") == examB && (boolean) c.get("differs")));
        Set<Long> others = copies.stream().map(c -> (Long) c.get("examId")).filter(id -> id != examB).collect(Collectors.toSet());
        assertEquals(1, env.admin().syncBank(src, List.of(examB)));
        Question synced = env.exams().questions(examB).get(0);
        assertEquals(bankQ.getId(), synced.getSourceQuestionId());
        assertTrue(synced.getContent().endsWith("v2"));
        assertFalse(env.admin().copiesOf(src).stream().filter(c -> (long) c.get("examId") == examB).anyMatch(c -> (boolean) c.get("differs")));
        for (long other : others) assertTrue(env.admin().copiesOf(src).stream().filter(c -> (long) c.get("examId") == other).allMatch(c -> (boolean) c.get("differs")), "đề không chọn giữ nguyên");
        long copyInB = env.exams().questions(examB).get(1).getId();
        env.admin().sync(examB, copyInB);
        assertTrue(env.questions().findById(copyInB).orElseThrow().getContent().endsWith("v2"));
        env.bank().delete(env.questions().findById(copyInB).orElseThrow().getSourceQuestionId());
        assertThrows(IllegalArgumentException.class, () -> env.admin().sync(examB, copyInB), "câu nguồn đã bị xóa");
        assertThrows(IllegalArgumentException.class, () -> env.admin().syncBank(src, List.of()));

        // --- xóa đề A: kéo theo lượt làm, câu trả lời, bản sao, mục cần làm lại; đề B và ngân hàng còn nguyên ---
        ExamDao.Impact impact = env.admin().impact(examA);
        assertEquals(2, impact.attempts());
        assertEquals(2, impact.students());
        long bankCount = count(database, "SELECT COUNT(*) FROM questions WHERE exam_id IS NULL");
        long bCopies = count(database, "SELECT COUNT(*) FROM questions WHERE exam_id=" + examB);
        env.admin().delete(examA);
        assertTrue(env.exams().findById(examA).isEmpty());
        assertEquals(0, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id=" + examA));
        assertEquals(0, count(database, "SELECT COUNT(*) FROM attempts WHERE exam_id=" + examA));
        assertEquals(0, count(database, "SELECT COUNT(*) FROM answers WHERE question_id NOT IN (SELECT id FROM questions)"));
        assertEquals(bankCount, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id IS NULL"));
        assertEquals(bCopies, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id=" + examB));
        assertEquals(4, env.exams().questions(examB).size());
        assertThrows(IllegalArgumentException.class, () -> env.admin().delete(examA));
        assertTrue(env.reviews().list(bob.getId()).stream().noneMatch(m -> Long.valueOf(examA).equals(m.get("examId"))), "mục cần làm lại của đề đã xóa biến mất");
        assertTrue(env.reviews().list(bob.getId()).stream().anyMatch(m -> Long.valueOf(examB).equals(m.get("examId"))), "mục của đề B còn");
    }
}
