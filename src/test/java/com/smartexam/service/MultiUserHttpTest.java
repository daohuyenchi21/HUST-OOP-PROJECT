package com.smartexam.service;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.Question;
import com.smartexam.web.Server;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.CookieManager;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiUserHttpTest {
    @TempDir Path tempDir;
    private static final Gson GSON = new Gson();

    private record Reply(int status, String body) {
        JsonObject json() { return JsonParser.parseString(body).getAsJsonObject(); }
        JsonArray array() { return JsonParser.parseString(body).getAsJsonArray(); }
    }

    private static final class Client {
        final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        final String base;
        Client(String base) { this.base = base; }
        Reply send(String method, String path, Object body) throws Exception {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).header("Content-Type", "application/json");
            b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(GSON.toJson(body)));
            HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            return new Reply(r.statusCode(), r.body());
        }
    }

    @Test void usersAreIsolatedOverHttp() throws Exception {
        String dbPath = tempDir.resolve("http.db").toString();
        long examId;
        List<Question> examQuestions;
        try (Database seed = new Database(dbPath)) {
            TagDao tags = new TagDao(seed);
            TopicDao topics = new TopicDao(seed);
            QuestionDao questions = new QuestionDao(seed, tags);
            ExamDao exams = new ExamDao(seed, questions);
            QuestionService qs = new QuestionService(questions, topics, new CourseDao(seed), tags, new ExtractorFactory());
            qs.importContent("sample.txt", Files.readString(Path.of("data/samples/sample_mixed.txt"))).ids().forEach(qs::approve);
            long adminId = new UserDao(seed).findByUsername("admin").orElseThrow().getId();
            examId = new ExamService(exams, topics, new RandomExamGenerator(questions), new TopicExamGenerator(questions),
                new WeaknessExamGenerator(questions, new AttemptDao(seed))).generate(new GenerationRequest(2, List.of(), List.of(), "MIXED", "RANDOM", 600), adminId);
            examQuestions = exams.questions(examId);
        }
        int port;
        try (ServerSocket socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        try (Server server = new Server(port, dbPath, Path.of("public"))) {
            server.start();
            String base = "http://127.0.0.1:" + port;
            Client anon = new Client(base), alice = new Client(base), bob = new Client(base), admin = new Client(base);

            assertEquals(401, anon.send("GET", "/api/exams", null).status());
            assertEquals(401, anon.send("GET", "/api/review-set", null).status());

            JsonObject aliceMe = alice.send("POST", "/api/register", Map.of("username", "Alice", "password", "secret12")).json();
            JsonObject bobMe = bob.send("POST", "/api/register", Map.of("username", "bob", "password", "secret12")).json();
            assertEquals("alice", aliceMe.get("username").getAsString());
            assertEquals(400, new Client(base).send("POST", "/api/register", Map.of("username", "ALICE", "password", "secret12")).status());
            assertEquals(200, admin.send("POST", "/api/login", Map.of("username", "admin", "password", "admin123")).status());
            long aliceId = aliceMe.get("id").getAsLong(), bobId = bobMe.get("id").getAsLong();

            JsonObject empty = new JsonObject();
            empty.addProperty("examId", examId);
            empty.add("answers", new JsonArray());
            assertEquals(400, alice.send("POST", "/api/attempts", empty).status());
            assertEquals(403, admin.send("POST", "/api/attempts/start", Map.of("examId", examId)).status());
            assertEquals(403, admin.send("GET", "/api/review-set", null).status());

            assertEquals(201, alice.send("POST", "/api/attempts/start", Map.of("examId", examId)).status());
            Reply submit = alice.send("POST", "/api/attempts", empty);
            assertEquals(201, submit.status());
            long attemptId = submit.json().getAsJsonObject("attempt").get("id").getAsLong();
            assertEquals(2, alice.send("GET", "/api/review-set", null).array().size());
            assertEquals(0, bob.send("GET", "/api/review-set", null).array().size());

            assertEquals(403, bob.send("GET", "/api/attempts/" + attemptId, null).status());
            assertEquals(403, bob.send("GET", "/api/stats/" + aliceId, null).status());
            assertEquals(200, alice.send("GET", "/api/stats/" + aliceId, null).status());
            assertEquals(200, bob.send("GET", "/api/stats/" + bobId, null).status());
            assertEquals(200, admin.send("GET", "/api/stats/" + aliceId, null).status());

            long q1 = examQuestions.get(0).getId();
            assertEquals(204, bob.send("PUT", "/api/review-set/" + q1, Map.of("flagged", true)).status());
            assertEquals(1, bob.send("GET", "/api/review-set", null).array().size());
            JsonObject answer = new JsonObject();
            answer.addProperty("questionId", q1);
            answer.add("selected", MultiUserFlowTest.correct(examQuestions.get(0)));
            JsonArray answers = new JsonArray();
            answers.add(answer);
            JsonObject run = new JsonObject();
            run.add("answers", answers);
            assertEquals(404, alice.send("POST", "/api/practice/check", answer).status(), "chế độ ôn tập đã bỏ");
            assertEquals(403, admin.send("POST", "/api/review/submit", run).status());
            Reply ran = alice.send("POST", "/api/review/submit", run);
            assertEquals(201, ran.status());
            assertEquals("REVIEW", ran.json().getAsJsonObject("attempt").get("kind").getAsString());
            assertEquals(1.0, ran.json().getAsJsonObject("attempt").get("score").getAsDouble());
            long runId = ran.json().getAsJsonObject("attempt").get("id").getAsLong();
            Reply again = alice.send("GET", "/api/attempts/" + runId, null);
            assertEquals(200, again.status());
            assertTrue(again.json().has("report"), "kết quả làm lại có báo cáo");
            assertEquals(403, bob.send("GET", "/api/attempts/" + runId, null).status());
            assertEquals(1, alice.send("GET", "/api/review-set", null).array().size());
            assertEquals(1, bob.send("GET", "/api/review-set", null).array().size());

            // --- tóm tắt lý thuyết (markdown) theo chương: admin tải lên, học viên chỉ xem ---
            long topicId = admin.send("GET", "/api/topics", null).array().get(0).getAsJsonObject().get("id").getAsLong();
            assertFalse(alice.send("GET", "/api/topics", null).array().get(0).getAsJsonObject().get("hasSummary").getAsBoolean());
            assertEquals("", alice.send("GET", "/api/topics/" + topicId + "/summary", null).json().get("markdown").getAsString());
            assertEquals(403, alice.send("PUT", "/api/topics/" + topicId + "/summary", Map.of("markdown", "# x")).status());
            assertEquals(400, admin.send("PUT", "/api/topics/" + topicId + "/summary", Map.of("other", "x")).status());
            assertEquals(204, admin.send("PUT", "/api/topics/" + topicId + "/summary", Map.of("markdown", "# Tóm tắt\n\n- ý 1")).status());
            assertTrue(alice.send("GET", "/api/topics", null).array().get(0).getAsJsonObject().get("hasSummary").getAsBoolean());
            assertEquals("# Tóm tắt\n\n- ý 1", alice.send("GET", "/api/topics/" + topicId + "/summary", null).json().get("markdown").getAsString());
            assertEquals(400, admin.send("PUT", "/api/topics/" + topicId + "/summary", Map.of("markdown", "x".repeat(200_001))).status());
            assertEquals(403, alice.send("DELETE", "/api/topics/" + topicId + "/summary", null).status());
            assertEquals(204, admin.send("DELETE", "/api/topics/" + topicId + "/summary", null).status());
            assertFalse(alice.send("GET", "/api/topics", null).array().get(0).getAsJsonObject().get("hasSummary").getAsBoolean());

            assertEquals(201, bob.send("POST", "/api/attempts/start", Map.of("examId", examId)).status());
            try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
                 PreparedStatement s = c.prepareStatement("UPDATE attempts SET expires_at=? WHERE status='IN_PROGRESS'")) {
                s.setString(1, Instant.now().minusSeconds(300).toString());
                s.executeUpdate();
            }
            assertEquals(409, bob.send("POST", "/api/attempts", empty).status());
            assertEquals(400, bob.send("POST", "/api/attempts", empty).status());
        }
    }
}
