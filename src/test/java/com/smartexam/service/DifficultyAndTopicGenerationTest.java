package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Thang độ khó 1..10, lọc theo khoảng độ khó, tạo đề "Theo chương" chia đều và chiến lược "Cân bằng". */
class DifficultyAndTopicGenerationTest {
    @TempDir Path tempDir;

    /** Mỗi chủ đề: 10 MCQ độ khó 1..10 và 3 TF độ khó 3, 6, 9. */
    private static String bank(List<String> topicNames) {
        JsonArray questions = new JsonArray();
        for (int t = 0; t < topicNames.size(); t++) {
            for (int d = 1; d <= 10; d++) {
                JsonObject q = base("g-" + t + "-m" + d, "MCQ", topicNames.get(t), d);
                JsonArray options = new JsonArray();
                for (String o : new String[]{"một", "hai", "ba", "bốn"}) options.add(o);
                q.add("options", options);
                q.addProperty("answer", 1);
                questions.add(q);
            }
            for (int d : new int[]{3, 6, 9}) {
                JsonObject q = base("g-" + t + "-t" + d, "TF", topicNames.get(t), d);
                JsonArray statements = new JsonArray();
                for (int s = 0; s < 4; s++) {
                    JsonObject statement = new JsonObject();
                    statement.addProperty("text", "Mệnh đề " + s);
                    statement.addProperty("answer", s % 2 == 0);
                    statement.addProperty("explanation", "Vì " + s);
                    statements.add(statement);
                }
                q.add("statements", statements);
                questions.add(q);
            }
        }
        JsonObject root = new JsonObject();
        root.addProperty("schema", 2);
        root.addProperty("course", "IT3100");
        root.add("questions", questions);
        return root.toString();
    }

    private static JsonObject base(String id, String type, String topic, int difficulty) {
        JsonObject q = new JsonObject();
        q.addProperty("id", id);
        q.addProperty("type", type);
        q.addProperty("topic", topic);
        q.addProperty("difficulty", difficulty);
        q.addProperty("content", "Câu " + id);
        q.addProperty("solution", "Lời giải " + id);
        return q;
    }

    private record Env(ExamService service, ExamDao exams, QuestionService importer, List<Topic> topics, long adminId) {}

    private static Env env(Database database) {
        TagDao tags = new TagDao(database);
        TopicDao topics = new TopicDao(database);
        QuestionDao questions = new QuestionDao(database, tags);
        ExamDao exams = new ExamDao(database, questions);
        ExamService service = new ExamService(exams, topics, new RandomExamGenerator(questions), new TopicExamGenerator(questions),
            new WeaknessExamGenerator(questions, new AttemptDao(database)), new BalancedExamGenerator(questions));
        QuestionService importer = new QuestionService(questions, topics, new CourseDao(database), tags, new ExtractorFactory());
        long adminId = new UserDao(database).findByUsername("admin").orElseThrow().getId();
        return new Env(service, exams, importer, topics.findAll(), adminId);
    }

    private static Env seeded(Database database) {
        Env env = env(database);
        List<String> names = env.topics().stream().limit(4).map(Topic::name).toList();
        QuestionService.ImportReport report = env.importer().importContent("g.json", bank(names));
        assertEquals(0, report.errors().size(), report.errors().toString());
        assertEquals(4 * 13, report.imported());
        report.ids().forEach(env.importer()::approve);
        return env;
    }

    private static Map<Long, Long> perTopic(List<Question> questions) {
        return questions.stream().collect(Collectors.groupingBy(Question::getTopicId, TreeMap::new, Collectors.counting()));
    }

    @Test void topicStrategySpreadsEvenlyAcrossSelectedTopics() {
        try (Database database = new Database(tempDir.resolve("topic.db").toString())) {
            Env env = seeded(database);
            List<Long> three = env.topics().stream().limit(3).map(Topic::id).toList();

            long examId = env.service().generate(new GenerationRequest(9, three, List.of(), "MIXED", "TOPIC", 600), env.adminId());
            Map<Long, Long> counts = perTopic(env.exams().questions(examId));
            assertEquals(Set.copyOf(three), counts.keySet());
            counts.values().forEach(n -> assertEquals(3L, n));

            long uneven = env.service().generate(new GenerationRequest(10, three, List.of(), "MIXED", "TOPIC", 600), env.adminId());
            List<Long> sorted = perTopic(env.exams().questions(uneven)).values().stream().sorted().toList();
            assertEquals(List.of(3L, 3L, 4L), sorted);

            long single = env.service().generate(new GenerationRequest(5, List.of(three.get(1)), List.of(), "MIXED", "TOPIC", 600), env.adminId());
            assertEquals(Set.of(three.get(1)), perTopic(env.exams().questions(single)).keySet());
        }
    }

    @Test void topicStrategyKeepsMcqAndTrueFalseMix() {
        try (Database database = new Database(tempDir.resolve("mix.db").toString())) {
            Env env = seeded(database);
            List<Long> four = env.topics().stream().limit(4).map(Topic::id).toList();
            long examId = env.service().generate(new GenerationRequest(20, four, List.of(), "MIXED", "TOPIC", 600), env.adminId());
            List<Question> questions = env.exams().questions(examId);
            assertEquals(20, questions.size());
            assertEquals(13, questions.stream().filter(q -> q.getQtype().equals("MCQ")).count());
            assertEquals(20, questions.stream().map(Question::getId).collect(Collectors.toSet()).size());
        }
    }

    @Test void difficultyRangeFiltersEveryStrategy() {
        try (Database database = new Database(tempDir.resolve("range.db").toString())) {
            Env env = seeded(database);
            List<Long> all = env.topics().stream().limit(4).map(Topic::id).toList();
            for (String strategy : List.of("RANDOM", "TOPIC", "WEAKNESS", "BALANCED")) {
                long examId = env.service().generate(new GenerationRequest(12, all, List.of(), "MIXED", strategy, 600, 7, 9), env.adminId());
                List<Question> questions = env.exams().questions(examId);
                assertEquals(12, questions.size(), strategy);
                assertTrue(questions.stream().allMatch(q -> q.getDifficulty() >= 7 && q.getDifficulty() <= 9), strategy);
            }
        }
    }

    @Test void balancedStrategyReturnsDistinctQuestionsAndMixesBands() {
        try (Database database = new Database(tempDir.resolve("balanced.db").toString())) {
            Env env = seeded(database);
            List<Long> all = env.topics().stream().limit(4).map(Topic::id).toList();
            long examId = env.service().generate(new GenerationRequest(20, all, List.of(), "MIXED", "BALANCED", 600), env.adminId());
            List<Question> questions = env.exams().questions(examId);
            assertEquals(20, new HashSet<>(questions.stream().map(Question::getId).toList()).size());
            long[] bands = new long[3];
            questions.forEach(q -> bands[BlueprintExamSelector.band(q.getDifficulty())]++);
            assertTrue(bands[0] > 0 && bands[1] > 0 && bands[2] > 0, "đề cân bằng phải có cả câu dễ, vừa, khó: " + List.of(bands[0], bands[1], bands[2]));
            assertEquals(4, perTopic(questions).size());
        }
    }

    @Test void rejectsBadDifficultyRangeAndTooFewQuestions() {
        try (Database database = new Database(tempDir.resolve("bad.db").toString())) {
            Env env = seeded(database);
            List<Long> all = env.topics().stream().limit(4).map(Topic::id).toList();
            assertThrows(IllegalArgumentException.class, () -> env.service().generate(new GenerationRequest(5, all, List.of(), "MIXED", "RANDOM", 600, 6, 3), env.adminId()));
            assertThrows(IllegalArgumentException.class, () -> env.service().generate(new GenerationRequest(5, all, List.of(), "MIXED", "RANDOM", 600, 1, 11), env.adminId()));
            IllegalArgumentException few = assertThrows(IllegalArgumentException.class,
                () -> env.service().generate(new GenerationRequest(30, all, List.of(), "MIXED", "TOPIC", 600, 10, 10), env.adminId()));
            assertTrue(few.getMessage().contains("Ngân hàng chỉ có"), few.getMessage());
        }
    }

    @Test void customExamTitleIsTrimmedAndBlankFallsBackToAutomaticName() {
        try (Database database = new Database(tempDir.resolve("title.db").toString())) {
            Env env = seeded(database);
            List<Long> all = env.topics().stream().limit(4).map(Topic::id).toList();
            long named = env.service().generate(new GenerationRequest(5, all, List.of(), "MIXED", "RANDOM", 600, 1, 10, "  Kiểm tra tuần 3  "), env.adminId());
            assertEquals("Kiểm tra tuần 3", env.exams().findById(named).orElseThrow().title());
            long blank = env.service().generate(new GenerationRequest(5, all, List.of(), "MIXED", "RANDOM", 600, 1, 10, "   "), env.adminId());
            assertEquals("Ôn tập · 5 câu", env.exams().findById(blank).orElseThrow().title());
            long none = env.service().generate(new GenerationRequest(5, all, List.of(), "FINAL", "RANDOM", 600), env.adminId());
            assertEquals("Cuối kỳ · 5 câu", env.exams().findById(none).orElseThrow().title());
            assertThrows(IllegalArgumentException.class, () -> env.service().generate(
                new GenerationRequest(5, all, List.of(), "MIXED", "RANDOM", 600, 1, 10, "x".repeat(ExamService.MAX_TITLE + 1)), env.adminId()));
        }
    }

    @Test void bulkApproveOnlyChangesPendingQuestions() {
        try (Database database = new Database(tempDir.resolve("bulk.db").toString())) {
            Env env = env(database);
            List<String> names = env.topics().stream().limit(2).map(Topic::name).toList();
            List<Long> ids = env.importer().importContent("g.json", bank(names)).ids();
            assertEquals(26, ids.size());
            assertEquals(26, env.importer().pendingCount());
            env.importer().approve(ids.get(0));
            assertEquals(25, env.importer().approveAll(ids));
            assertEquals(0, env.importer().pendingCount());
            assertEquals(26, env.importer().approvedCount());
            assertEquals(0, env.importer().approveAll(ids));
            assertThrows(IllegalArgumentException.class, () -> env.importer().approveAll(List.of()));
        }
    }

    @Test void acceptsDifficultyTenAndStoresIt() {
        try (Database database = new Database(tempDir.resolve("ten.db").toString())) {
            Env env = seeded(database);
            QuestionDao questions = new QuestionDao(database, new TagDao(database));
            assertEquals(4, questions.search(null, null, null, null).stream().filter(q -> q.getDifficulty() == 10).count());
        }
    }

    @Test void sqliteDatabaseWithOldOneToThreeCheckIsMigrated() throws Exception {
        Path file = tempDir.resolve("legacy.db");
        new Database(file.toString()).close();
        String old;
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + file); Statement s = c.createStatement()) {
            String sql;
            try (ResultSet r = s.executeQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name='questions'")) { r.next(); sql = r.getString(1); }
            assertTrue(sql.contains("difficulty BETWEEN 1 AND 10"));
            int version;
            try (ResultSet r = s.executeQuery("PRAGMA schema_version")) { r.next(); version = r.getInt(1); }
            s.execute("PRAGMA writable_schema = ON");
            try (var u = c.prepareStatement("UPDATE sqlite_master SET sql=? WHERE type='table' AND name='questions'")) {
                u.setString(1, sql.replace("difficulty BETWEEN 1 AND 10", "difficulty BETWEEN 1 AND 3"));
                u.executeUpdate();
            }
            s.execute("PRAGMA schema_version = " + (version + 1));
            s.execute("PRAGMA writable_schema = OFF");
            s.execute("PRAGMA user_version = 3");
            old = sql;
        }
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + file); Statement s = c.createStatement()) {
            SQLException failure = assertThrows(SQLException.class, () ->
                s.execute("INSERT INTO questions(topic_id,qtype,content,difficulty,status) VALUES(1,'MCQ','x',10,'PENDING')"));
            assertTrue(failure.getMessage().contains("CHECK"), failure.getMessage());
        }
        try (Database database = new Database(file.toString())) {
            Env env = env(database);
            QuestionService.ImportReport report = env.importer().importContent("g.json", bank(List.of(env.topics().get(0).name())));
            assertEquals(0, report.errors().size(), report.errors().toString());
            assertEquals(13, report.imported());
        }
        assertTrue(old.length() > 0);
    }

    @Test void postgresDatabaseWithOldOneToThreeCheckIsMigrated() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            String url = postgres.getJdbcUrl("postgres", "postgres");
            new Database(url).close();
            try (Connection c = postgres.getPostgresDatabase().getConnection(); Statement s = c.createStatement()) {
                s.execute("ALTER TABLE questions DROP CONSTRAINT questions_difficulty_check");
                s.execute("ALTER TABLE questions ADD CONSTRAINT questions_difficulty_check CHECK(difficulty BETWEEN 1 AND 3)");
            }
            try (Database database = new Database(url)) {
                Env env = env(database);
                QuestionService.ImportReport report = env.importer().importContent("g.json", bank(List.of(env.topics().get(0).name())));
                assertEquals(0, report.errors().size(), report.errors().toString());
                assertEquals(13, report.imported());
                try (Database again = new Database(url)) { // chạy lại migration trên DB đã nới: không lỗi
                    assertEquals(13, new QuestionDao(again, new TagDao(again)).search(null, null, null, null).size());
                }
            }
        }
    }
}
