package com.smartexam.dao;

import com.smartexam.model.Exam;
import com.smartexam.model.Question;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ExamDao {
    public record ExamSummary(Exam exam, int questionCount, Long attemptId, Double score, Double maxScore) {}
    /** Thứ sẽ mất khi xóa đề: lượt làm, số học viên đã làm, mục "cần làm lại" trỏ vào bản sao của đề. */
    public record Impact(int attempts, int students, int reviewEntries) {}
    /** Một bản sao của câu ngân hàng nằm trong một đề; {@code answered} nghĩa là đã có học viên nộp bài với bản sao này. */
    public record CopyUsage(long examId, String examTitle, long copyId, boolean answered) {}

    private final Database database;
    private final QuestionDao questionDao;
    public ExamDao(Database database, QuestionDao questionDao) { this.database=database; this.questionDao=questionDao; }

    public long create(String title, String type, int timeLimitSec, long createdBy, List<Question> questions) {
        return database.transaction(c -> {
            long id;
            try(PreparedStatement s=c.prepareStatement("INSERT INTO exams(title,exam_type,time_limit_sec,created_by,created_at) VALUES(?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)){
                s.setString(1,title);s.setString(2,type);s.setInt(3,timeLimitSec);s.setLong(4,createdBy);s.setString(5, Instant.now().toString());s.executeUpdate();
                try(ResultSet r=s.getGeneratedKeys()){r.next();id=r.getLong(1);}
            }
            linkCopies(c,id,questions);
            setCourse(c,id,questions);
            return id;
        });
    }

    /** Môn của đề là môn của câu đầu tiên (đề chỉ lấy câu của một môn). */
    private static void setCourse(Connection c, long examId, List<Question> questions) throws SQLException {
        if (questions.isEmpty()) return;
        try (PreparedStatement s = c.prepareStatement("UPDATE exams SET course_id=(SELECT course_id FROM topics WHERE id=?) WHERE id=?")) {
            s.setLong(1, questions.get(0).getTopicId()); s.setLong(2, examId); s.executeUpdate();
        }
    }

    public void replace(long examId, String title, String type, int timeLimitSec, List<Question> questions) {
        database.transaction(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT COUNT(*) FROM attempts WHERE exam_id=?")) {
                s.setLong(1, examId);
                try (ResultSet r = s.executeQuery()) {
                    if (r.next() && r.getLong(1) > 0) throw new IllegalArgumentException("Không thể tạo lại đề đã có lượt nộp");
                }
            }
            if (scalar(c, "SELECT COUNT(*) FROM answers a JOIN questions q ON q.id=a.question_id WHERE q.exam_id=?", examId) > 0)
                throw new IllegalArgumentException("Không thể tạo lại đề đã có học viên làm lại các câu của đề");
            try (PreparedStatement s = c.prepareStatement("UPDATE exams SET title=?,exam_type=?,time_limit_sec=? WHERE id=?")) {
                s.setString(1, title);s.setString(2, type);s.setInt(3, timeLimitSec);s.setLong(4, examId);
                if (s.executeUpdate() == 0) throw new IllegalArgumentException("Không tìm thấy đề");
            }
            try (PreparedStatement s = c.prepareStatement("DELETE FROM exam_questions WHERE exam_id=?")) {
                s.setLong(1, examId);s.executeUpdate();
            }
            try (PreparedStatement s = c.prepareStatement("DELETE FROM questions WHERE exam_id=?")) {
                s.setLong(1, examId);s.executeUpdate();
            }
            linkCopies(c, examId, questions);
            setCourse(c, examId, questions);
            return null;
        });
    }

    /** Chép từng câu ngân hàng thành bản sao của đề rồi nối vào đề theo thứ tự. Bản sao do đề sở hữu, nên sửa hay xóa câu ngân hàng không ảnh hưởng đề. */
    private static void linkCopies(java.sql.Connection c, long examId, List<Question> bankQuestions) throws java.sql.SQLException {
        try (PreparedStatement s = c.prepareStatement("INSERT INTO exam_questions(exam_id,question_id,q_order) VALUES(?,?,?)")) {
            for (int i = 0; i < bankQuestions.size(); i++) {
                long copyId = QuestionDao.cloneForExam(c, bankQuestions.get(i).getId(), examId);
                s.setLong(1, examId); s.setLong(2, copyId); s.setInt(3, i + 1); s.addBatch();
            }
            s.executeBatch();
        }
    }

    private static boolean answered(java.sql.Connection c, long copyId) throws java.sql.SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT 1 FROM answers WHERE question_id=? LIMIT 1")) {
            s.setLong(1, copyId);
            try (ResultSet r = s.executeQuery()) { return r.next(); }
        }
    }

    private static void requireInExam(java.sql.Connection c, long examId, long copyId) throws java.sql.SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT 1 FROM exam_questions WHERE exam_id=? AND question_id=?")) {
            s.setLong(1, examId); s.setLong(2, copyId);
            try (ResultSet r = s.executeQuery()) { if (!r.next()) throw new IllegalArgumentException("Câu hỏi không thuộc đề này"); }
        }
    }

    private static long scalar(java.sql.Connection c, String sql, long... params) throws java.sql.SQLException {
        try (PreparedStatement s = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) s.setLong(i + 1, params[i]);
            try (ResultSet r = s.executeQuery()) { r.next(); return r.getLong(1); }
        }
    }

    /**
     * Thay nội dung một bản sao trong đề. Nếu đã có lượt thi dùng bản sao này, bản cũ được giữ lại thành một hàng lịch sử
     * (không còn nằm trong đề) và các câu trả lời cũ chuyển sang đó, nên kết quả đã nộp giữ nguyên. Id của bản sao hiện hành
     * không đổi để bài đang làm dở và tập "cần làm lại" vẫn trỏ đúng. Trả về id hàng lịch sử, hoặc 0 nếu không cần giữ.
     */
    public long updateCopy(long examId, long copyId, Question content) {
        return database.transaction(c -> {
            requireInExam(c, examId, copyId);
            long history = 0;
            if (answered(c, copyId)) {
                Long source = null;
                try (PreparedStatement s = c.prepareStatement("SELECT source_question_id FROM questions WHERE id=?")) {
                    s.setLong(1, copyId);
                    try (ResultSet r = s.executeQuery()) { if (r.next() && r.getObject(1) != null) source = r.getLong(1); }
                }
                history = QuestionDao.cloneRow(c, copyId, examId, source);
                try (PreparedStatement s = c.prepareStatement("UPDATE answers SET question_id=? WHERE question_id=?")) {
                    s.setLong(1, history); s.setLong(2, copyId); s.executeUpdate();
                }
            }
            questionDao.replace(c, copyId, content);
            try (PreparedStatement s = c.prepareStatement("UPDATE questions SET status='APPROVED' WHERE id=?")) { s.setLong(1, copyId); s.executeUpdate(); }
            return history;
        });
    }

    /** Gỡ một bản sao khỏi đề (đề phải còn ít nhất một câu). Mục "cần làm lại" trỏ vào nó bị xóa; bản sao đã có người làm được giữ lại cho kết quả cũ. */
    public void removeQuestion(long examId, long copyId) {
        database.transaction(c -> {
            requireInExam(c, examId, copyId);
            if (scalar(c, "SELECT COUNT(*) FROM exam_questions WHERE exam_id=?", examId) <= 1) throw new IllegalArgumentException("Đề phải còn ít nhất một câu");
            try (PreparedStatement s = c.prepareStatement("DELETE FROM user_question_state WHERE question_id=?")) { s.setLong(1, copyId); s.executeUpdate(); }
            try (PreparedStatement s = c.prepareStatement("DELETE FROM exam_questions WHERE exam_id=? AND question_id=?")) { s.setLong(1, examId); s.setLong(2, copyId); s.executeUpdate(); }
            if (!answered(c, copyId)) {
                try (PreparedStatement s = c.prepareStatement("DELETE FROM questions WHERE id=?")) { s.setLong(1, copyId); s.executeUpdate(); }
            }
            return null;
        });
    }

    /** Thêm một câu đã duyệt của ngân hàng vào cuối đề (chép thành bản sao). Trả về id bản sao. */
    public long addQuestion(long examId, long bankQuestionId) {
        return database.transaction(c -> {
            if (scalar(c, "SELECT COUNT(*) FROM exams WHERE id=?", examId) == 0) throw new IllegalArgumentException("Không tìm thấy đề");
            if (scalar(c, "SELECT COUNT(*) FROM questions WHERE id=? AND exam_id IS NULL AND status='APPROVED'", bankQuestionId) == 0)
                throw new IllegalArgumentException("Chỉ thêm được câu đã duyệt của ngân hàng");
            if (scalar(c, "SELECT COUNT(*) FROM questions q JOIN exam_questions eq ON eq.question_id=q.id WHERE eq.exam_id=? AND q.source_question_id=?", examId, bankQuestionId) > 0)
                throw new IllegalArgumentException("Đề đã có câu này");
            if (scalar(c, "SELECT COUNT(*) FROM exams e JOIN questions q ON q.id=? JOIN topics t ON t.id=q.topic_id WHERE e.id=? AND e.course_id IS NOT NULL AND e.course_id<>t.course_id", bankQuestionId, examId) > 0)
                throw new IllegalArgumentException("Câu này thuộc môn khác với đề");
            long copyId = QuestionDao.cloneForExam(c, bankQuestionId, examId);
            long order = scalar(c, "SELECT COALESCE(MAX(q_order),0)+1 FROM exam_questions WHERE exam_id=?", examId);
            try (PreparedStatement s = c.prepareStatement("INSERT INTO exam_questions(exam_id,question_id,q_order) VALUES(?,?,?)")) {
                s.setLong(1, examId); s.setLong(2, copyId); s.setLong(3, order); s.executeUpdate();
            }
            return copyId;
        });
    }

    public Impact impact(long examId) {
        return database.use(c -> new Impact(
            (int) scalar(c, "SELECT COUNT(*) FROM attempts WHERE exam_id=?", examId),
            (int) scalar(c, "SELECT COUNT(DISTINCT student_id) FROM attempts WHERE exam_id=?", examId),
            (int) scalar(c, "SELECT COUNT(*) FROM user_question_state s JOIN questions q ON q.id=s.question_id WHERE q.exam_id=?", examId)));
    }

    /** Xóa hẳn một đề cùng bản sao, lượt làm, câu trả lời và mục "cần làm lại" liên quan (một transaction). */
    public void deleteExam(long examId) {
        database.transaction(c -> {
            try (PreparedStatement s = c.prepareStatement("DELETE FROM attempts WHERE exam_id=?")) { s.setLong(1, examId); s.executeUpdate(); }
            // Các lần làm lại tập có thể đã trả lời bản sao của đề này: bỏ các câu trả lời đó, rồi bỏ lượt làm lại nào không còn câu trả lời.
            try (PreparedStatement s = c.prepareStatement("DELETE FROM answers WHERE question_id IN (SELECT id FROM questions WHERE exam_id=?)")) { s.setLong(1, examId); s.executeUpdate(); }
            try (PreparedStatement s = c.prepareStatement("DELETE FROM attempts WHERE kind='REVIEW' AND NOT EXISTS (SELECT 1 FROM answers a WHERE a.attempt_id=attempts.id)")) { s.executeUpdate(); }
            try (PreparedStatement s = c.prepareStatement("DELETE FROM exams WHERE id=?")) {
                s.setLong(1, examId);
                if (s.executeUpdate() == 0) throw new IllegalArgumentException("Không tìm thấy đề");
            }
            return null;
        });
    }

    /** Các bản sao hiện hành (đang nằm trong đề) của một câu ngân hàng. */
    public List<CopyUsage> copiesOfSource(long bankQuestionId) {
        return database.use(c -> {
            List<CopyUsage> values = new ArrayList<>();
            String sql = "SELECT q.exam_id, e.title, q.id FROM questions q JOIN exams e ON e.id=q.exam_id JOIN exam_questions eq ON eq.exam_id=e.id AND eq.question_id=q.id "
                + "WHERE q.source_question_id=? ORDER BY e.id";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, bankQuestionId);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) values.add(new CopyUsage(r.getLong(1), r.getString(2), r.getLong(3), false));
                }
            }
            List<CopyUsage> result = new ArrayList<>();
            for (CopyUsage usage : values) result.add(new CopyUsage(usage.examId(), usage.examTitle(), usage.copyId(), answered(c, usage.copyId())));
            return result;
        });
    }

    public boolean hasAnswers(long copyId) { return database.use(c -> answered(c, copyId)); }

    /**
     * Đề chứa riêng của học viên để lưu các lần làm lại tập câu hỏi (khóa ngoại của lượt thi cần một đề). Do học viên tạo nên không bao giờ
     * được coi là đề đã phát hành (chỉ đề do Admin tạo mới hiện ở danh sách). Mỗi (học viên, môn) có một đề chứa, tạo khi cần;
     * các lượt làm lại cũ nằm trong đề chứa chưa có môn vẫn được tính theo môn của câu đầu tiên trong lượt.
     */
    public long reviewContainer(long userId, long courseId) {
        return database.transaction(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT id FROM exams WHERE created_by=? AND course_id=? ORDER BY id LIMIT 1")) {
                s.setLong(1, userId); s.setLong(2, courseId);
                try (ResultSet r = s.executeQuery()) { if (r.next()) return r.getLong(1); }
            }
            try (PreparedStatement s = c.prepareStatement("INSERT INTO exams(title,exam_type,time_limit_sec,created_by,created_at,course_id) VALUES(?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                s.setString(1, "Tập câu hỏi cần làm lại"); s.setString(2, "MIXED"); s.setInt(3, 0); s.setLong(4, userId); s.setString(5, Instant.now().toString()); s.setLong(6, courseId);
                s.executeUpdate();
                try (ResultSet r = s.getGeneratedKeys()) { r.next(); return r.getLong(1); }
            }
        });
    }

    public Optional<Exam> findById(long id){return database.use(c->{try(PreparedStatement s=c.prepareStatement("SELECT * FROM exams WHERE id=?")){s.setLong(1,id);try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(new Exam(r.getLong("id"),r.getString("title"),r.getString("exam_type"),r.getInt("time_limit_sec"),r.getLong("created_by"),r.getString("created_at"),r.getObject("course_id")==null?null:r.getLong("course_id"))):Optional.empty();}}});}

    public List<ExamSummary> findPublished(long userId) {
        return database.use(c -> {
            List<ExamSummary> values = new ArrayList<>();
            String sql = """
                    SELECT e.*, COUNT(eq.question_id) AS question_count,
                           (SELECT a.id FROM attempts a WHERE a.exam_id=e.id AND a.student_id=? AND a.status='SUBMITTED' ORDER BY a.submitted_at DESC, a.id DESC LIMIT 1) AS attempt_id,
                           (SELECT a.score FROM attempts a WHERE a.exam_id=e.id AND a.student_id=? AND a.status='SUBMITTED' ORDER BY a.submitted_at DESC, a.id DESC LIMIT 1) AS score,
                           (SELECT a.max_score FROM attempts a WHERE a.exam_id=e.id AND a.student_id=? AND a.status='SUBMITTED' ORDER BY a.submitted_at DESC, a.id DESC LIMIT 1) AS max_score
                    FROM exams e
                    JOIN users creator ON creator.id=e.created_by AND creator.role='ADMIN'
                    LEFT JOIN exam_questions eq ON eq.exam_id=e.id
                    GROUP BY e.id
                    ORDER BY e.created_at DESC, e.id DESC
                    """;
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, userId);s.setLong(2, userId);s.setLong(3, userId);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        Exam exam = new Exam(r.getLong("id"), r.getString("title"), r.getString("exam_type"), r.getInt("time_limit_sec"), r.getLong("created_by"), r.getString("created_at"), r.getObject("course_id") == null ? null : r.getLong("course_id"));
                        Long attemptId = r.getObject("attempt_id") == null ? null : r.getLong("attempt_id");
                        Double score = r.getObject("score") == null ? null : r.getDouble("score");
                        Double maxScore = r.getObject("max_score") == null ? null : r.getDouble("max_score");
                        values.add(new ExamSummary(exam, r.getInt("question_count"), attemptId, score, maxScore));
                    }
                }
            }
            return values;
        });
    }

    public boolean isPublished(long examId) {
        return database.use(c -> {
            String sql = "SELECT 1 FROM exams e JOIN users u ON u.id=e.created_by WHERE e.id=? AND u.role='ADMIN'";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, examId);
                try (ResultSet r = s.executeQuery()) { return r.next(); }
            }
        });
    }

    public boolean containsPublishedQuestion(long questionId) {
        return database.use(c -> {
            String sql = "SELECT 1 FROM exam_questions eq JOIN exams e ON e.id=eq.exam_id JOIN users u ON u.id=e.created_by "
                + "WHERE eq.question_id=? AND u.role='ADMIN' LIMIT 1";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, questionId);
                try (ResultSet r = s.executeQuery()) { return r.next(); }
            }
        });
    }

    /** Câu hỏi (bản sao, kể cả bản cũ đã bị thay) theo id; dùng để dựng lại kết quả của lượt thi đã nộp. */
    public List<Question> questionsByIds(List<Long> ids){ return questionDao.findByIds(ids); }

    public List<Question> questions(long examId){
        List<Long> ids=database.use(c->{List<Long> values=new ArrayList<>();try(PreparedStatement s=c.prepareStatement("SELECT question_id FROM exam_questions WHERE exam_id=? ORDER BY q_order")){s.setLong(1,examId);try(ResultSet r=s.executeQuery()){while(r.next())values.add(r.getLong(1));}}return values;});
        return questionDao.findByIds(ids);
    }
}
