package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.ReviewDao;
import com.smartexam.dao.SessionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.model.User;
import com.smartexam.web.SessionStore;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiUserFlowTest {
    @TempDir Path tempDir;

    @Test void twoUsersOnSqlite() throws Exception {
        runScenario(new Database(tempDir.resolve("multi.db").toString()));
    }

    @Test void twoUsersOnPostgres() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            runScenario(new Database(postgres.getJdbcUrl("postgres", "postgres")));
        }
    }

    static JsonElement correct(Question q) {
        if (q instanceof MultipleChoiceQuestion mcq) return new JsonPrimitive(mcq.getCorrectIndex());
        JsonArray a = new JsonArray();
        ((TrueFalseQuestion) q).getStatements().forEach(s -> a.add(s.answer()));
        return a;
    }

    static JsonElement wrong(Question q) {
        if (q instanceof MultipleChoiceQuestion mcq) return new JsonPrimitive((mcq.getCorrectIndex() + 1) % 4);
        JsonArray a = new JsonArray();
        ((TrueFalseQuestion) q).getStatements().forEach(s -> a.add(!s.answer()));
        return a;
    }

    static Set<Long> reviewIds(ReviewService reviews, long userId) {
        return reviews.list(userId).stream().map(m -> (Long) m.get("id")).collect(Collectors.toSet());
    }

    static void runScenario(Database db) throws Exception {
        try (Database database = db) {
            TagDao tags = new TagDao(database);
            TopicDao topics = new TopicDao(database);
            QuestionDao questions = new QuestionDao(database, tags);
            AttemptDao attempts = new AttemptDao(database);
            ExamDao exams = new ExamDao(database, questions);
            UserDao users = new UserDao(database);
            QuestionService questionService = new QuestionService(questions, topics, new CourseDao(database), tags, new ExtractorFactory());
            questionService.importContent("sample.txt", Files.readString(Path.of("data/samples/sample_mixed.txt"))).ids().forEach(questionService::approve);
            User admin = users.findByUsername("admin").orElseThrow();
            ExamService examService = new ExamService(exams, topics, new RandomExamGenerator(questions), new TopicExamGenerator(questions), new WeaknessExamGenerator(questions, attempts));
            long examId = examService.generate(new GenerationRequest(2, List.of(), List.of(), "MIXED", "RANDOM", 600), admin.getId());
            GradingService grading = new GradingService(exams, attempts);
            ReviewService reviews = new ReviewService(new ReviewDao(database), questions, exams);
            List<Question> examQuestions = exams.questions(examId);
            Question q1 = examQuestions.get(0), q2 = examQuestions.get(1);

            // --- định nghĩa user: chuẩn hóa tên, trùng khác hoa/thường bị từ chối ---
            AuthService auth = new AuthService(users);
            User alice = auth.register("Alice", "secret12");
            User bob = auth.register("bob", "secret12");
            assertEquals("alice", alice.getUsername());
            assertThrows(IllegalArgumentException.class, () -> auth.register("ALICE", "secret12"));
            assertThrows(IllegalArgumentException.class, () -> users.createStudent("aLiCe", "x"));
            assertEquals(alice.getId(), auth.login("ALICE", "secret12").getId());
            assertThrows(IllegalArgumentException.class, () -> auth.login("alice", "wrong-pass"));

            // --- phiên lưu DB: còn nguyên khi tạo lại SessionStore, tách biệt theo token ---
            SessionDao sessionDao = new SessionDao(database);
            String aliceToken = new SessionStore(users, sessionDao).create(alice);
            String bobToken = new SessionStore(users, sessionDao).create(bob);
            SessionStore restarted = new SessionStore(users, sessionDao);
            assertEquals(alice.getId(), restarted.userByToken(aliceToken).orElseThrow().getId());
            assertEquals(bob.getId(), restarted.userByToken(bobToken).orElseThrow().getId());
            assertTrue(restarted.userByToken("khong-ton-tai").isEmpty());

            // --- alice thi, trả lời sai cả hai câu -> cả hai vào tập; bob không bị ảnh hưởng ---
            assertTrue(reviewIds(reviews, alice.getId()).isEmpty());
            grading.start(examId, alice.getId());
            grading.submit(examId, alice.getId(), List.of(
                new GradingService.SubmittedAnswer(q1.getId(), wrong(q1)),
                new GradingService.SubmittedAnswer(q2.getId(), wrong(q2))), true);
            assertEquals(Set.of(q1.getId(), q2.getId()), reviewIds(reviews, alice.getId()));
            assertTrue(reviewIds(reviews, bob.getId()).isEmpty());

            // --- làm đúng ở ôn tập -> pop; đang flagged thì làm đúng vẫn giữ ---
            reviews.check(alice.getId(), q1.getId(), correct(q1));
            assertEquals(Set.of(q2.getId()), reviewIds(reviews, alice.getId()));
            reviews.setFlag(alice.getId(), q1.getId(), true);
            assertEquals(Set.of(q1.getId(), q2.getId()), reviewIds(reviews, alice.getId()));
            reviews.check(alice.getId(), q1.getId(), correct(q1));
            assertEquals(Set.of(q1.getId(), q2.getId()), reviewIds(reviews, alice.getId()), "flagged phải bám dính dù làm đúng");
            reviews.setFlag(alice.getId(), q1.getId(), false);
            assertEquals(Set.of(q2.getId()), reviewIds(reviews, alice.getId()), "bỏ flag và không còn sai -> pop");

            // --- vẫn làm sai thì giữ; làm đúng thì pop ---
            reviews.check(alice.getId(), q2.getId(), wrong(q2));
            assertEquals(Set.of(q2.getId()), reviewIds(reviews, alice.getId()));
            reviews.check(alice.getId(), q2.getId(), correct(q2));
            assertTrue(reviewIds(reviews, alice.getId()).isEmpty());

            // --- bob có tập riêng, độc lập với alice ---
            reviews.check(bob.getId(), q1.getId(), wrong(q1));
            reviews.setFlag(bob.getId(), q2.getId(), true);
            assertEquals(Set.of(q1.getId(), q2.getId()), reviewIds(reviews, bob.getId()));
            assertTrue(reviewIds(reviews, alice.getId()).isEmpty());

            // --- TF đúng 3/4 (0.5 điểm) vẫn tính là sai ---
            if (q1 instanceof TrueFalseQuestion || q2 instanceof TrueFalseQuestion) {
                Question tf = q1 instanceof TrueFalseQuestion ? q1 : q2;
                JsonArray partial = new JsonArray();
                List<TrueFalseQuestion.Statement> st = ((TrueFalseQuestion) tf).getStatements();
                for (int i = 0; i < 4; i++) partial.add(i == 0 ? !st.get(i).answer() : st.get(i).answer());
                reviews.check(alice.getId(), tf.getId(), partial);
                assertTrue(reviewIds(reviews, alice.getId()).contains(tf.getId()));
            }

            // --- câu ngoài đề đã phát hành, không nằm trong tập -> bị chặn ---
            assertThrows(IllegalArgumentException.class, () -> reviews.check(alice.getId(), 999999, new JsonPrimitive(0)));

            // --- hết giờ: nộp trễ quá 30 giây -> ExamExpiredException; lượt làm bị đánh dấu EXPIRED ---
            grading.start(examId, bob.getId());
            long openId = attempts.findInProgress(bob.getId(), examId).orElseThrow().id();
            database.use(c -> {
                try (PreparedStatement s = c.prepareStatement("UPDATE attempts SET expires_at=? WHERE id=?")) {
                    s.setString(1, Instant.now().minusSeconds(120).toString());
                    s.setLong(2, openId);
                    s.executeUpdate();
                }
                return null;
            });
            assertThrows(ExamExpiredException.class, () -> grading.submit(examId, bob.getId(), List.of(), true));
            assertTrue(attempts.findInProgress(bob.getId(), examId).isEmpty());
            assertEquals(0, attempts.history(bob.getId()).size());
            // nộp mà chưa bắt đầu thì bị từ chối
            assertThrows(IllegalArgumentException.class, () -> grading.submit(examId, bob.getId(), List.of(), true));
            // bắt đầu lại khi lượt cũ còn hạn thì tiếp tục lượt cũ (không reset đồng hồ)
            long first = ((Number) grading.start(examId, alice.getId()).get("attemptId")).longValue();
            long second = ((Number) grading.start(examId, alice.getId()).get("attemptId")).longValue();
            assertEquals(first, second);

            // --- điểm và lịch sử tách biệt theo user ---
            grading.submit(examId, alice.getId(), List.of(
                new GradingService.SubmittedAnswer(q1.getId(), correct(q1)),
                new GradingService.SubmittedAnswer(q2.getId(), correct(q2))), true);
            assertEquals(2.0, attempts.history(alice.getId()).stream().filter(a -> a.id() == first).findFirst().orElseThrow().score());
            assertFalse(attempts.history(bob.getId()).stream().anyMatch(a -> a.id() == first));
        }
    }
}
