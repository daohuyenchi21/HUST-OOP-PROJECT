package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamCopyMigration;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.ReviewDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.Attempt;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.User;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Đề chứa bản sao câu hỏi: tách khỏi ngân hàng, kết quả cũ không đổi, chuyển dữ liệu cũ sang mô hình mới. */
class ExamCopyTest {
    @TempDir Path tempDir;

    private record Env(Database database, QuestionDao questions, ExamDao exams, AttemptDao attempts, ReviewDao reviewDao,
                       QuestionService bank, ExamService examService, GradingService grading, ReviewService reviews,
                       AuthService auth, long adminId, String topicName, long topicId) {}

    private static Env env(Database database) {
        TagDao tags = new TagDao(database);
        TopicDao topics = new TopicDao(database);
        QuestionDao questions = new QuestionDao(database, tags);
        AttemptDao attempts = new AttemptDao(database);
        ExamDao exams = new ExamDao(database, questions);
        ReviewDao reviewDao = new ReviewDao(database);
        QuestionService bank = new QuestionService(questions, topics, new CourseDao(database), tags, new ExtractorFactory());
        ExamService examService = new ExamService(exams, topics, new RandomExamGenerator(questions), new TopicExamGenerator(questions),
            new WeaknessExamGenerator(questions, attempts), new BalancedExamGenerator(questions));
        UserDao users = new UserDao(database);
        var topic = topics.findAll().get(1);
        return new Env(database, questions, exams, attempts, reviewDao, bank, examService, new GradingService(exams, attempts),
            new ReviewService(reviewDao, questions, exams, attempts, topics), new AuthService(users), users.findByUsername("admin").orElseThrow().getId(),
            topic.name(), topic.id());
    }

    /** 12 câu MCQ (tag "copy-test"), đáp án đúng là phương án thứ hai. */
    private static String bankJson(String topic, String stamp) {
        JsonArray questions = new JsonArray();
        for (int i = 1; i <= 12; i++) {
            JsonObject q = new JsonObject();
            q.addProperty("id", "copy-" + i);
            q.addProperty("type", "MCQ");
            q.addProperty("topic", topic);
            q.addProperty("difficulty", 1 + i % 5);
            q.addProperty("content", "Câu " + i + " " + stamp);
            JsonArray options = new JsonArray();
            for (String o : new String[]{"A" + i, "B" + i, "C" + i, "D" + i}) options.add(o);
            q.add("options", options);
            q.addProperty("answer", 1);
            q.addProperty("solution", "Lời giải " + i);
            JsonArray tags = new JsonArray();
            tags.add("copy-test");
            q.add("tags", tags);
            questions.add(q);
        }
        JsonObject root = new JsonObject();
        root.addProperty("schema", 2);
        root.addProperty("course", "IT3100");
        root.add("questions", questions);
        return root.toString();
    }

    private static Env seeded(Database database) {
        Env env = env(database);
        QuestionService.ImportReport report = env.bank().importContent("copy.json", bankJson(env.topicName(), "v1"));
        assertEquals(0, report.errors().size(), report.errors().toString());
        report.ids().forEach(env.bank()::approve);
        return env;
    }

    private static com.google.gson.JsonElement pick(int index) { return new com.google.gson.JsonPrimitive(index); }

    private static long count(Database database, String sql) {
        return database.use(c -> {
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) { r.next(); return r.getLong(1); }
        });
    }

    private static void run(Database database, String sql, Object... params) {
        database.use(c -> {
            try (PreparedStatement s = c.prepareStatement(sql)) {
                for (int i = 0; i < params.length; i++) s.setObject(i + 1, params[i]);
                s.executeUpdate();
            }
            return null;
        });
    }

    @Test void examHoldsCopiesAndBankStaysSeparateOnSqlite() {
        try (Database database = new Database(tempDir.resolve("copy.db").toString())) { copiesScenario(database); }
    }

    @Test void examHoldsCopiesAndBankStaysSeparateOnPostgres() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            try (Database database = new Database(postgres.getJdbcUrl("postgres", "postgres"))) { copiesScenario(database); }
        }
    }

    static void copiesScenario(Database database) {
        Env env = seeded(database);
        long bankCount = env.questions().search(null, null, null, null).size();
        assertEquals(12, bankCount);

        long examId = env.examService().generate(new GenerationRequest(5, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
        List<Question> copies = env.exams().questions(examId);
        assertEquals(5, copies.size());

        // --- bản sao: thuộc đề, nhớ câu nguồn, giữ đủ nội dung/phương án/tag, không nằm trong ngân hàng ---
        for (Question copy : copies) {
            assertEquals(examId, copy.getExamId());
            assertNotNull(copy.getSourceQuestionId());
            Question source = env.questions().findById(copy.getSourceQuestionId()).orElseThrow();
            assertNull(source.getExamId());
            assertNotEquals(source.getId(), copy.getId());
            assertEquals(source.getContent(), copy.getContent());
            assertEquals(source.getDifficulty(), copy.getDifficulty());
            assertEquals(source.getTopicId(), copy.getTopicId());
            assertEquals(source.getTags(), copy.getTags());
            assertEquals(source.getExternalId(), copy.getExternalId());
            assertEquals(((MultipleChoiceQuestion) source).getCorrectIndex(), ((MultipleChoiceQuestion) copy).getCorrectIndex());
            assertEquals(4, ((MultipleChoiceQuestion) copy).getOptions().size());
        }
        assertEquals(bankCount, env.questions().search(null, null, null, null).size(), "ngân hàng không chứa bản sao");
        assertEquals(12, env.questions().approvedCandidates(List.of(), List.of(), "MCQ").size(), "tạo đề chỉ chọn từ ngân hàng");
        assertEquals(12, env.questions().countByStatus("APPROVED"));
        assertEquals(0, env.bank().importContent("copy.json", bankJson(env.topicName(), "v1")).imported(), "nhập lại không tạo trùng");

        // --- học viên thi: câu trả lời gắn với bản sao; sai hai câu đầu ---
        User alice = env.auth().register("alice", "secret12");
        Question q1 = copies.get(0), q2 = copies.get(1), q3 = copies.get(2);
        env.grading().start(examId, alice.getId());
        GradingService.Submission submission = env.grading().submit(examId, alice.getId(), List.of(
            new GradingService.SubmittedAnswer(q1.getId(), pick(0)),
            new GradingService.SubmittedAnswer(q2.getId(), pick(0)),
            new GradingService.SubmittedAnswer(q3.getId(), pick(1))), true);
        assertEquals(5, submission.maxScore());
        assertEquals(1.0, submission.attempt().score());
        assertEquals(5.0, env.attempts().findById(submission.attempt().id()).orElseThrow().maxScore());
        Set<Long> review = env.reviews().list(alice.getId()).stream().map(m -> (Long) m.get("id")).collect(Collectors.toSet());
        assertTrue(review.containsAll(Set.of(q1.getId(), q2.getId())), "tập làm lại trỏ vào bản sao trong đề");
        assertEquals(5 - 1, review.size());
        Map<String, Object> entry = env.reviews().list(alice.getId()).get(0);
        assertEquals(examId, entry.get("examId"));
        assertEquals(env.exams().findById(examId).orElseThrow().title(), entry.get("examTitle"));

        // --- sửa ngân hàng (đổi đáp án, về PENDING) và xóa một câu ngân hàng: đề, ôn tập và kết quả cũ không đổi ---
        QuestionService.ImportReport edited = env.bank().importContent("copy.json", bankJson(env.topicName(), "v2"));
        assertEquals(12, edited.updated(), edited.warnings().toString());
        assertEquals(12, env.questions().search(null, "PENDING", null, null).size());
        edited.ids().forEach(env.bank()::approve);
        env.bank().delete(q1.getSourceQuestionId());
        assertTrue(env.questions().findById(q1.getSourceQuestionId()).isEmpty(), "xóa câu ngân hàng không còn bị chặn");
        Question after = env.questions().findById(q1.getId()).orElseThrow();
        assertNull(after.getSourceQuestionId(), "mất liên kết nguồn nhưng bản sao còn");
        assertTrue(after.getContent().endsWith("v1"), "bản sao giữ nội dung lúc tạo đề");
        assertEquals(5, env.exams().questions(examId).size());
        assertEquals(copies.stream().map(Question::getContent).toList(), env.exams().questions(examId).stream().map(Question::getContent).toList());
        GradingService.Submission run = env.reviews().submitRun(alice.getId(), List.of(new GradingService.SubmittedAnswer(q1.getId(), pick(1))));
        assertEquals(1.0, run.attempt().score(), "làm lại chấm theo bản sao dù câu ngân hàng đã bị xóa");
        assertEquals(5, env.grading().review(submission.attempt().id(), alice.getId(), false).results().size());

        // --- kết quả cũ dựng từ câu trả lời: câu bị gỡ khỏi đề vẫn hiện, điểm tối đa giữ nguyên ---
        run(database, "DELETE FROM exam_questions WHERE exam_id=? AND question_id=?", examId, q2.getId());
        assertEquals(4, env.exams().questions(examId).size());
        GradingService.Submission old = env.grading().review(submission.attempt().id(), alice.getId(), false);
        assertEquals(5, old.results().size());
        assertEquals(5.0, old.maxScore());
        assertEquals(1.0, old.attempt().score());

        // --- tạo lại đề chưa có lượt nộp: bản sao cũ bị xóa, bản sao mới thay thế ---
        long second = env.examService().generate(new GenerationRequest(3, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
        Set<Long> oldCopyIds = env.exams().questions(second).stream().map(Question::getId).collect(Collectors.toSet());
        env.examService().regenerate(second, new GenerationRequest(4, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
        List<Question> replaced = env.exams().questions(second);
        assertEquals(4, replaced.size());
        assertTrue(replaced.stream().noneMatch(q -> oldCopyIds.contains(q.getId())));
        assertEquals(0, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id=" + second + " AND id NOT IN (SELECT question_id FROM exam_questions WHERE exam_id=" + second + ")"),
            "không để lại bản sao mồ côi");

        // --- xóa hàng loạt toàn bộ câu ngân hàng (kể cả câu đã nằm trong đề): không lỗi, đề giữ nguyên bản sao ---
        long copiesBefore = count(database, "SELECT COUNT(*) FROM questions WHERE exam_id IS NOT NULL");
        List<Long> bankIds = env.questions().search(null, null, null, null).stream().map(Question::getId).toList();
        assertTrue(bankIds.size() >= 11);
        assertEquals(0, env.bank().deleteAll(List.of(q3.getId())), "bản sao của đề không bị xóa qua API ngân hàng");
        assertEquals(bankIds.size(), env.bank().deleteAll(bankIds));
        assertEquals(0, env.questions().search(null, null, null, null).size());
        assertEquals(copiesBefore, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id IS NOT NULL"));
        assertEquals(4, env.exams().questions(examId).size());
        assertEquals(5, env.grading().review(submission.attempt().id(), alice.getId(), false).results().size());
        assertThrows(IllegalArgumentException.class, () -> env.bank().deleteAll(List.of()));
    }

    @Test void legacyDataIsMigratedOnSqlite() {
        try (Database database = new Database(tempDir.resolve("legacy-data.db").toString())) { legacyScenario(database); }
    }

    @Test void legacyDataIsMigratedOnPostgres() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            try (Database database = new Database(postgres.getJdbcUrl("postgres", "postgres"))) { legacyScenario(database); }
        }
    }

    /** Dựng dữ liệu theo mô hình mới rồi "lùi" về mô hình cũ (trỏ thẳng vào ngân hàng) để kiểm tra bước chuyển đổi. */
    static void legacyScenario(Database database) {
        Env env = seeded(database);
        long examA = env.examService().generate(new GenerationRequest(6, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
        long examB = env.examService().generate(new GenerationRequest(6, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
        User alice = env.auth().register("alice", "secret12");
        User bob = env.auth().register("bob", "secret12");

        List<Question> a = env.exams().questions(examA);
        env.grading().start(examA, alice.getId());
        env.grading().submit(examA, alice.getId(), a.stream().map(q -> new GradingService.SubmittedAnswer(q.getId(), pick(0))).toList(), true);
        List<Question> b = env.exams().questions(examB);
        env.grading().start(examB, alice.getId());
        GradingService.Submission aliceB = env.grading().submit(examB, alice.getId(), b.stream().map(q -> new GradingService.SubmittedAnswer(q.getId(), pick(1))).toList(), true);
        env.reviews().setFlag(bob.getId(), b.get(0).getId(), true);        // bob chỉ đánh dấu ở đề B (chưa làm lượt nào)
        long aliceStates = count(database, "SELECT COUNT(*) FROM user_question_state WHERE user_id=" + alice.getId());
        Set<Long> aliceSources = a.stream().map(Question::getSourceQuestionId).collect(Collectors.toSet());
        assertTrue(aliceStates > 0);

        // --- lùi về dạng cũ ---
        run(database, "UPDATE exam_questions SET question_id=(SELECT source_question_id FROM questions WHERE id=exam_questions.question_id)");
        run(database, "UPDATE answers SET question_id=(SELECT source_question_id FROM questions WHERE id=answers.question_id)");
        run(database, "UPDATE user_question_state SET question_id=(SELECT source_question_id FROM questions WHERE id=user_question_state.question_id)");
        run(database, "DELETE FROM questions WHERE exam_id IS NOT NULL");
        run(database, "UPDATE attempts SET max_score=0");
        assertEquals(0, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id IS NOT NULL"));

        // --- chuyển đổi ---
        ExamCopyMigration.Result result = ExamCopyMigration.run(database);
        assertEquals(12, result.copies());
        assertEquals(12, result.answersMoved());
        assertEquals(2, result.attemptsFilled());
        assertEquals(0, result.stateDropped());
        assertTrue(result.stateMoved() >= 1);
        assertEquals(0, count(database, "SELECT COUNT(*) FROM exam_questions eq JOIN questions q ON q.id=eq.question_id WHERE q.exam_id IS NULL"));
        assertEquals(0, count(database, "SELECT COUNT(*) FROM answers a JOIN questions q ON q.id=a.question_id WHERE q.exam_id IS NULL"));
        assertEquals(0, count(database, "SELECT COUNT(*) FROM user_question_state s JOIN questions q ON q.id=s.question_id WHERE q.exam_id IS NULL"));
        assertEquals(6, env.exams().questions(examA).size());
        assertTrue(env.exams().questions(examA).stream().allMatch(q -> q.getExamId() == examA && aliceSources.contains(q.getSourceQuestionId())));
        assertEquals(6, count(database, "SELECT max_score FROM attempts WHERE id=" + aliceB.attempt().id()));
        assertEquals(12, env.questions().search(null, null, null, null).size(), "ngân hàng còn nguyên");

        // câu alice làm sai ở cả hai đề được gán cho đề làm gần nhất (B); bản sao của câu trong đề B trỏ về đúng đề B
        assertEquals(0, count(database, "SELECT COUNT(*) FROM user_question_state s JOIN questions q ON q.id=s.question_id WHERE s.user_id=" + alice.getId()
            + " AND q.exam_id=" + examA + " AND q.source_question_id IN (SELECT q2.source_question_id FROM questions q2 WHERE q2.exam_id=" + examB + ")"));
        // bob chưa làm đề nào: mục đánh dấu gán cho bản sao ở đề mới nhất chứa câu đó
        List<Map<String, Object>> bobSet = env.reviews().list(bob.getId());
        assertEquals(1, bobSet.size());
        assertEquals(examB, bobSet.get(0).get("examId"));

        // kết quả cũ xem được và điểm tối đa đúng
        GradingService.Submission review = env.grading().review(aliceB.attempt().id(), alice.getId(), false);
        assertEquals(6, review.results().size());
        assertEquals(6.0, review.maxScore());

        // chạy lại không đổi gì
        assertFalse(ExamCopyMigration.run(database).changed());
        assertEquals(12, count(database, "SELECT COUNT(*) FROM questions WHERE exam_id IS NOT NULL"));
    }

    @Test void sqliteWithoutNewColumnsIsUpgraded() throws Exception {
        Path file = tempDir.resolve("old-schema.db");
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + file); Statement s = c.createStatement()) {
            String schema = new String(ExamCopyTest.class.getResourceAsStream("/schema.sql").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String sql : schema.split(";")) if (!sql.isBlank()) s.execute(sql);
            s.execute("PRAGMA user_version = 4");
        }
        try (Database database = new Database(file.toString())) {
            Env env = seeded(database);
            long examId = env.examService().generate(new GenerationRequest(3, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
            assertTrue(env.exams().questions(examId).stream().allMatch(Question::isExamCopy));
        }
        try (Database again = new Database(file.toString())) { // mở lại DB đã nâng cấp: không lỗi, không nhân đôi bản sao
            assertEquals(3, count(again, "SELECT COUNT(*) FROM questions WHERE exam_id IS NOT NULL"));
        }
    }

    @Test void postgresWithoutNewColumnsIsUpgraded() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            try (Connection c = postgres.getPostgresDatabase().getConnection(); Statement s = c.createStatement()) {
                String schema = new String(ExamCopyTest.class.getResourceAsStream("/schema-postgres.sql").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                for (String sql : schema.split(";")) if (!sql.isBlank()) s.execute(sql);
            }
            try (Database database = new Database(postgres.getJdbcUrl("postgres", "postgres"))) {
                Env env = seeded(database);
                long examId = env.examService().generate(new GenerationRequest(3, List.of(), List.of(), "MIXED", "RANDOM", 600), env.adminId());
                assertTrue(env.exams().questions(examId).stream().allMatch(Question::isExamCopy));
            }
        }
    }

    @Test void attemptKeepsLegacyConstructorAndMaxScore() {
        Attempt old = new Attempt(1, 2, 3, 4.5, "a", "b");
        assertEquals(0, old.maxScore());
        assertEquals(4.5, old.score());
    }
}
