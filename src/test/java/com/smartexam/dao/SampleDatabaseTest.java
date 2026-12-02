package com.smartexam.dao;

import com.smartexam.model.Question;
import com.smartexam.model.User;
import com.smartexam.service.ExamService;
import com.smartexam.service.GenerationRequest;
import com.smartexam.service.RandomExamGenerator;
import com.smartexam.service.TopicExamGenerator;
import com.smartexam.service.WeaknessExamGenerator;
import com.smartexam.tools.BuildSampleDb;
import com.smartexam.util.Password;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tiêu chí "Xong khi" của Phần B trong idea.md: CSDL mẫu sạch, ở schema mới nhất,
 * máy mới có sẵn tài khoản demo, và ngân hàng câu OOP đủ cho mọi chương.
 * Test chạy tại thư mục dự án (Maven mặc định như vậy).
 */
class SampleDatabaseTest {
    private static final Path SAMPLE = BuildSampleDb.DEFAULT_DB;

    @TempDir Path tempDir;

    // ---------------------------------------------------------------- B1

    @Test void brandNewDatabaseHasBothDemoAccounts() {
        try (Database database = new Database(tempDir.resolve("moi.db").toString())) {
            UserDao users = new UserDao(database);
            User admin = users.findByUsername("admin").orElseThrow();
            User student = users.findByUsername("student").orElseThrow();
            assertTrue(admin.canManageExams());
            assertTrue(student.canTakeExams());
            assertTrue(Password.verify("student123", student.getPasswordHash()));
        }
        // Mở lại DB đã có người dùng: không tạo trùng tài khoản.
        try (Database database = new Database(tempDir.resolve("moi.db").toString())) {
            assertEquals(1, new UserDao(database).findStudents().size());
        }
    }

    // ---------------------------------------------------------------- B2

    @Test void runningDatabaseIsCopiedFromSampleOnlyWhenMissing() throws Exception {
        Path sample = Files.writeString(tempDir.resolve("sample.db"), "mau");
        Path running = tempDir.resolve("sub/smartexam.db");

        assertTrue(Database.copySampleIfMissing(running, sample));
        assertEquals("mau", Files.readString(running));

        Files.writeString(running, "du-lieu-cua-toi");
        assertFalse(Database.copySampleIfMissing(running, sample), "Không được ghi đè CSDL đang chạy");
        assertEquals("du-lieu-cua-toi", Files.readString(running));

        assertFalse(Database.copySampleIfMissing(tempDir.resolve("khac.db"), tempDir.resolve("khong-co.db")));
        assertFalse(Files.exists(tempDir.resolve("khac.db")));
    }

    // ---------------------------------------------------------------- B3, B4, B5, B6 trên file mẫu trong repo

    @Test void committedSampleDatabaseIsClean() throws Exception {
        assertTrue(Files.isRegularFile(SAMPLE), "Thiếu " + SAMPLE);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:file:" + SAMPLE.toAbsolutePath() + "?mode=ro")) {
            assertEquals(3, number(connection, "PRAGMA user_version"), "B3: CSDL mẫu phải ở schema phiên bản 3");
            assertEquals(1, number(connection, "SELECT COUNT(*) FROM pragma_table_info('exams') WHERE name = 'target_student_id'"));
            assertEquals(0, number(connection,
                "SELECT COUNT(*) FROM exams e JOIN users u ON u.id = e.created_by WHERE u.role <> 'ADMIN'"), "B5: còn đề rác");
            assertEquals(2, number(connection, "SELECT COUNT(*) FROM users WHERE username IN ('admin', 'student')"));
            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery("SELECT file_path FROM materials")) {
                while (rows.next()) {
                    String path = rows.getString(1);
                    assertTrue(Files.isRegularFile(Path.of(path)), "B4: học liệu trỏ tới file không có: " + path);
                }
            }
            String oopTopics = "SELECT t.id FROM topics t JOIN courses c ON c.id = t.course_id WHERE c.code = 'IT3100'";
            assertEquals(0, number(connection,
                "SELECT COUNT(*) FROM questions WHERE external_id IS NULL AND topic_id IN (" + oopTopics + ")"), "B6: câu OOP thiếu mã");
            assertEquals(0, number(connection,
                "SELECT COUNT(*) FROM (SELECT t.id FROM topics t JOIN courses c ON c.id = t.course_id "
                    + "LEFT JOIN questions q ON q.topic_id = t.id AND q.status = 'APPROVED' "
                    + "WHERE c.code = 'IT3100' GROUP BY t.id HAVING COUNT(q.id) < 8)"), "B6: có chương OOP dưới 8 câu đã duyệt");
        }
    }

    @Test void rebuildingTheSampleIsIdempotentAndFinalExamSpansManyChapters() throws Exception {
        Path copy = Files.copy(SAMPLE, tempDir.resolve("sample-copy.db"));
        BuildSampleDb.Summary again = BuildSampleDb.build(copy, BuildSampleDb.CLEANUP_SQL, BuildSampleDb.LINK_FILES, BuildSampleDb.BANK_DIR);
        assertTrue(again.problems().isEmpty(), again.problems().toString());
        assertEquals(0, again.linked());
        assertEquals(0, again.imported());
        assertEquals(0, again.updated());

        try (Database database = new Database(copy.toString())) {
            TagDao tags = new TagDao(database);
            QuestionDao questions = new QuestionDao(database, tags);
            AttemptDao attempts = new AttemptDao(database);
            ExamDao exams = new ExamDao(database, questions);
            UserDao users = new UserDao(database);
            CourseDao courses = new CourseDao(database);
            ExamService service = new ExamService(exams, new TopicDao(database), users, new RandomExamGenerator(questions),
                new TopicExamGenerator(questions), new WeaknessExamGenerator(questions, attempts));
            long oop = courses.findByCode("IT3100").orElseThrow().id();
            long admin = users.findByUsername("admin").orElseThrow().getId();
            for (int i = 0; i < 5; i++) {
                long examId = service.generate(new GenerationRequest(20, oop, List.of(), List.of(), "FINAL", "RANDOM", 2700, null), admin);
                List<Question> picked = exams.questions(examId);
                assertEquals(20, picked.size());
                Set<Long> chapters = picked.stream().map(Question::getTopicId).collect(Collectors.toSet());
                assertTrue(chapters.size() >= 4, "B6: đề Cuối kỳ chỉ có câu của " + chapters.size() + " chương");
            }
        }
    }

    private static long number(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            return rows.getLong(1);
        }
    }
}
