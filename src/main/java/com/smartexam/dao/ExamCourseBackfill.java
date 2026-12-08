package com.smartexam.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Điền {@code exams.course_id} cho đề cũ từ môn của câu hỏi đầu tiên trong đề (một đề chỉ thuộc một môn).
 * Một câu SQL theo tập hợp, chạy lại an toàn: chỉ đụng tới đề còn thiếu môn và có câu hỏi.
 * Đề chứa tập "cần làm lại" ẩn của từng học viên không có câu nên giữ nguyên {@code NULL}.
 */
public final class ExamCourseBackfill {
    private ExamCourseBackfill() {}

    /** Số đề được điền môn trong lần chạy này. */
    public static int run(Database database) {
        return database.transaction(ExamCourseBackfill::run);
    }

    static int run(Connection c) throws SQLException {
        try (Statement statement = c.createStatement()) {
            return statement.executeUpdate(
                "UPDATE exams SET course_id=(SELECT t.course_id FROM exam_questions eq JOIN questions q ON q.id=eq.question_id "
                    + "JOIN topics t ON t.id=q.topic_id WHERE eq.exam_id=exams.id ORDER BY eq.q_order LIMIT 1) "
                    + "WHERE course_id IS NULL AND EXISTS (SELECT 1 FROM exam_questions e2 WHERE e2.exam_id=exams.id)");
        }
    }
}
