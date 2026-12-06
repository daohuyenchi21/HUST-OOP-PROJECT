package com.smartexam.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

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

    /** Một câu SQL theo tập hợp trả về số dòng bị tác động (ít lượt gọi mạng nên chạy nhanh cả trên Neon). */
    private static int update(Connection c, String sql) throws SQLException {
        try (Statement statement = c.createStatement()) { return statement.executeUpdate(sql); }
    }

    static Result run(Connection c) throws SQLException {
        String bankRef = "(SELECT id FROM questions WHERE exam_id IS NULL)";

        // 1. Mỗi (đề, câu ngân hàng) còn nằm trong exam_questions được chép thành một bản sao của đề.
        int copies = update(c,
            "INSERT INTO questions(topic_id,qtype,content,difficulty,status,analysis,hint,reasoning,solution,external_id,source,content_hash,exam_id,source_question_id) "
                + "SELECT q.topic_id,q.qtype,q.content,q.difficulty,q.status,q.analysis,q.hint,q.reasoning,q.solution,q.external_id,q.source,q.content_hash,eq.exam_id,q.id "
                + "FROM exam_questions eq JOIN questions q ON q.id=eq.question_id WHERE q.exam_id IS NULL");
        if (copies > 0) {
            // Bản sao vừa tạo là những bản sao chưa có phương án; chép phương án và tag từ câu nguồn.
            update(c, "INSERT INTO options(question_id,idx,text,is_correct,explanation) "
                + "SELECT n.id,o.idx,o.text,o.is_correct,o.explanation FROM questions n JOIN options o ON o.question_id=n.source_question_id "
                + "WHERE n.exam_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM options x WHERE x.question_id=n.id)");
            update(c, "INSERT INTO question_tags(question_id,tag_id) "
                + "SELECT n.id,t.tag_id FROM questions n JOIN question_tags t ON t.question_id=n.source_question_id "
                + "WHERE n.exam_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM question_tags x WHERE x.question_id=n.id)");
        }

        // 2. Đổi liên kết của đề và của các câu trả lời sang bản sao của đúng đề đó (câu trả lời không khớp được thì giữ nguyên).
        update(c, "UPDATE exam_questions SET question_id=(SELECT n.id FROM questions n WHERE n.exam_id=exam_questions.exam_id AND n.source_question_id=exam_questions.question_id) "
            + "WHERE question_id IN " + bankRef
            + " AND EXISTS (SELECT 1 FROM questions n WHERE n.exam_id=exam_questions.exam_id AND n.source_question_id=exam_questions.question_id)");
        int answersMoved = update(c, "UPDATE answers SET question_id=(SELECT n.id FROM questions n JOIN attempts t ON t.exam_id=n.exam_id "
            + "WHERE t.id=answers.attempt_id AND n.source_question_id=answers.question_id) "
            + "WHERE question_id IN " + bankRef
            + " AND EXISTS (SELECT 1 FROM questions n JOIN attempts t ON t.exam_id=n.exam_id WHERE t.id=answers.attempt_id AND n.source_question_id=answers.question_id)");

        // 3. Mục "cần làm lại": gán cho bản sao ở đề học viên làm gần nhất, nếu chưa làm đề nào thì ở đề mới nhất chứa câu đó; không còn đề nào thì bỏ.
        int stateDropped = update(c, "DELETE FROM user_question_state WHERE question_id IN " + bankRef
            + " AND NOT EXISTS (SELECT 1 FROM questions q JOIN exam_questions eq ON eq.question_id=q.id WHERE q.source_question_id=user_question_state.question_id)");
        int stateMoved = update(c, "UPDATE user_question_state SET question_id=COALESCE("
            + "(SELECT a.question_id FROM answers a JOIN attempts t ON t.id=a.attempt_id JOIN questions q ON q.id=a.question_id "
            + "WHERE t.student_id=user_question_state.user_id AND q.source_question_id=user_question_state.question_id ORDER BY t.id DESC, a.id DESC LIMIT 1),"
            + "(SELECT q.id FROM questions q JOIN exam_questions eq ON eq.question_id=q.id WHERE q.source_question_id=user_question_state.question_id ORDER BY q.exam_id DESC LIMIT 1)) "
            + "WHERE question_id IN " + bankRef);

        // 4. Điểm tối đa của các lượt đã nộp.
        int filled = update(c, "UPDATE attempts SET max_score=(SELECT COUNT(*) FROM answers a WHERE a.attempt_id=attempts.id) "
            + "WHERE status='SUBMITTED' AND max_score=0 AND EXISTS (SELECT 1 FROM answers a WHERE a.attempt_id=attempts.id)");
        return new Result(copies, answersMoved, stateMoved, stateDropped, filled);
    }
}
