package com.smartexam.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Chuyển dữ liệu cũ sang mô hình "đề chứa bản sao câu hỏi".
 *
 * <p>Trước đây {@code exam_questions}, {@code answers} và {@code user_question_state} trỏ thẳng vào câu của ngân hàng.
 * Mỗi đề giờ có bản sao riêng của từng câu (hàng trong {@code questions} với {@code exam_id} khác null), nên:
 * <ol>
 *   <li>mỗi dòng {@code exam_questions} còn trỏ vào câu ngân hàng được chép thành bản sao của đề đó và đổi liên kết;</li>
 *   <li>các {@code answers} của lượt thi thuộc đề đó trỏ sang bản sao tương ứng;</li>
 *   <li>mỗi mục "cần làm lại" trỏ sang bản sao ở đề học viên làm gần nhất, nếu chưa làm đề nào thì ở đề mới nhất chứa câu đó
 *       (mục không còn đề nào chứa câu thì bị xóa);</li>
 *   <li>{@code attempts.max_score} của lượt đã nộp được điền bằng số câu trả lời của lượt đó.</li>
 * </ol>
 * Toàn bộ chạy trong một transaction và chạy lại an toàn: chỉ xử lý những dòng còn trỏ vào câu ngân hàng.
 */
public final class ExamCopyMigration {
    private ExamCopyMigration() {}

    /** Số liệu của một lần chạy (dùng cho log và test). */
    public record Result(int copies, int answersMoved, int stateMoved, int stateDropped, int attemptsFilled) {
        public boolean changed() { return copies + answersMoved + stateMoved + stateDropped + attemptsFilled > 0; }
    }

    public static Result run(Database database) {
        return database.transaction(ExamCopyMigration::run);
    }

    static Result run(Connection c) throws SQLException {
        int copies = 0, answersMoved = 0;
        List<long[]> links = new ArrayList<>();
        try (Statement statement = c.createStatement();
             ResultSet result = statement.executeQuery(
                 "SELECT eq.exam_id, eq.question_id FROM exam_questions eq JOIN questions q ON q.id=eq.question_id "
                     + "WHERE q.exam_id IS NULL ORDER BY eq.exam_id, eq.q_order")) {
            while (result.next()) links.add(new long[]{result.getLong(1), result.getLong(2)});
        }
        try (PreparedStatement relink = c.prepareStatement("UPDATE exam_questions SET question_id=? WHERE exam_id=? AND question_id=?");
             PreparedStatement moveAnswers = c.prepareStatement(
                 "UPDATE answers SET question_id=? WHERE question_id=? AND attempt_id IN (SELECT id FROM attempts WHERE exam_id=?)")) {
            for (long[] link : links) {
                long examId = link[0], bankId = link[1];
                long copyId = QuestionDao.cloneForExam(c, bankId, examId);
                relink.setLong(1, copyId); relink.setLong(2, examId); relink.setLong(3, bankId);
                relink.executeUpdate();
                moveAnswers.setLong(1, copyId); moveAnswers.setLong(2, bankId); moveAnswers.setLong(3, examId);
                answersMoved += moveAnswers.executeUpdate();
                copies++;
            }
        }

        int stateMoved = 0, stateDropped = 0;
        List<long[]> states = new ArrayList<>();
        try (Statement statement = c.createStatement();
             ResultSet result = statement.executeQuery(
                 "SELECT st.user_id, st.question_id FROM user_question_state st JOIN questions q ON q.id=st.question_id WHERE q.exam_id IS NULL")) {
            while (result.next()) states.add(new long[]{result.getLong(1), result.getLong(2)});
        }
        for (long[] state : states) {
            Long target = latestAnsweredCopy(c, state[0], state[1]);
            if (target == null) target = newestCopy(c, state[1]);
            if (target == null) {
                try (PreparedStatement delete = c.prepareStatement("DELETE FROM user_question_state WHERE user_id=? AND question_id=?")) {
                    delete.setLong(1, state[0]); delete.setLong(2, state[1]);
                    delete.executeUpdate();
                }
                stateDropped++;
            } else {
                try (PreparedStatement update = c.prepareStatement("UPDATE user_question_state SET question_id=? WHERE user_id=? AND question_id=?")) {
                    update.setLong(1, target); update.setLong(2, state[0]); update.setLong(3, state[1]);
                    update.executeUpdate();
                }
                stateMoved++;
            }
        }

        int filled;
        try (PreparedStatement statement = c.prepareStatement(
            "UPDATE attempts SET max_score=(SELECT COUNT(*) FROM answers a WHERE a.attempt_id=attempts.id) "
                + "WHERE status='SUBMITTED' AND max_score=0 AND EXISTS (SELECT 1 FROM answers a WHERE a.attempt_id=attempts.id)")) {
            filled = statement.executeUpdate();
        }
        return new Result(copies, answersMoved, stateMoved, stateDropped, filled);
    }

    private static Long latestAnsweredCopy(Connection c, long userId, long bankId) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
            "SELECT a.question_id FROM answers a JOIN attempts t ON t.id=a.attempt_id JOIN questions q ON q.id=a.question_id "
                + "WHERE t.student_id=? AND q.source_question_id=? ORDER BY t.id DESC, a.id DESC LIMIT 1")) {
            s.setLong(1, userId); s.setLong(2, bankId);
            try (ResultSet r = s.executeQuery()) { return r.next() ? r.getLong(1) : null; }
        }
    }

    private static Long newestCopy(Connection c, long bankId) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
            "SELECT q.id FROM questions q JOIN exam_questions eq ON eq.question_id=q.id WHERE q.source_question_id=? ORDER BY q.exam_id DESC LIMIT 1")) {
            s.setLong(1, bankId);
            try (ResultSet r = s.executeQuery()) { return r.next() ? r.getLong(1) : null; }
        }
    }
}
