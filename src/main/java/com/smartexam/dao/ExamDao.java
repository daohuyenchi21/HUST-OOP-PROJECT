package com.smartexam.dao;

import com.smartexam.model.Attempt;
import com.smartexam.model.Exam;
import com.smartexam.model.ExamAudience;
import com.smartexam.model.PrivateAudience;
import com.smartexam.model.PublicAudience;
import com.smartexam.model.Question;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ExamDao {
    public record ExamSummary(Exam exam, int questionCount, Long attemptId, Double score) {}

    /** Cột chung khi đọc đề: thêm tên sinh viên đích để dựng lại {@link PrivateAudience}. */
    private static final String EXAM_COLUMNS = "e.*, target.username AS target_username";
    private static final String TARGET_JOIN = "LEFT JOIN users target ON target.id = e.target_student_id";

    private final Database database;
    private final QuestionDao questionDao;
    public ExamDao(Database database, QuestionDao questionDao) { this.database=database; this.questionDao=questionDao; }

    public long create(String title, String type, int timeLimitSec, long createdBy, ExamAudience audience,
                       List<Question> questions) {
        return database.transaction(c -> {
            long id;
            String sql = "INSERT INTO exams(title,exam_type,time_limit_sec,created_by,created_at,target_student_id) VALUES(?,?,?,?,?,?)";
            try (PreparedStatement s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                s.setString(1, title);
                s.setString(2, type);
                s.setInt(3, timeLimitSec);
                s.setLong(4, createdBy);
                s.setString(5, Instant.now().toString());
                Long target = audience.targetStudentId();
                if (target == null) s.setNull(6, Types.INTEGER); else s.setLong(6, target);
                s.executeUpdate();
                try (ResultSet r = s.getGeneratedKeys()) { r.next(); id = r.getLong(1); }
            }
            insertQuestions(c, id, questions);
            return id;
        });
    }

    /** Thay câu hỏi của đề chưa có lượt nộp. Đối tượng nhận đề (target_student_id) không đổi. */
    public void replace(long examId, String title, String type, int timeLimitSec, List<Question> questions) {
        database.transaction(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT COUNT(*) FROM attempts WHERE exam_id=?")) {
                s.setLong(1, examId);
                try (ResultSet r = s.executeQuery()) {
                    if (r.next() && r.getLong(1) > 0) throw new IllegalArgumentException("Không thể tạo lại đề đã có lượt nộp");
                }
            }
            try (PreparedStatement s = c.prepareStatement("UPDATE exams SET title=?,exam_type=?,time_limit_sec=? WHERE id=?")) {
                s.setString(1, title);s.setString(2, type);s.setInt(3, timeLimitSec);s.setLong(4, examId);
                if (s.executeUpdate() == 0) throw new IllegalArgumentException("Không tìm thấy đề");
            }
            try (PreparedStatement s = c.prepareStatement("DELETE FROM exam_questions WHERE exam_id=?")) {
                s.setLong(1, examId);s.executeUpdate();
            }
            insertQuestions(c, examId, questions);
            return null;
        });
    }

    public Optional<Exam> findById(long id) {
        return database.use(c -> {
            String sql = "SELECT " + EXAM_COLUMNS + " FROM exams e " + TARGET_JOIN + " WHERE e.id=?";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, id);
                try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    /**
     * Đề đã phát hành mà người dùng được thấy, kèm lượt làm gần nhất của chính họ.
     * Người quản lý thấy mọi đề; người khác chỉ thấy đề chung và đề riêng của mình.
     * Điều kiện lọc phải khớp với {@code ExamAudience.canAccess(...)}.
     */
    public List<ExamSummary> findVisible(long userId, boolean manager) {
        return database.use(c -> {
            List<ExamSummary> values = new ArrayList<>();
            String sql = """
                    SELECT %s, COUNT(eq.question_id) AS question_count,
                           (SELECT a.id FROM attempts a WHERE a.exam_id=e.id AND a.student_id=? AND a.submitted_at IS NOT NULL ORDER BY a.submitted_at DESC, a.id DESC LIMIT 1) AS attempt_id,
                           (SELECT a.score FROM attempts a WHERE a.exam_id=e.id AND a.student_id=? AND a.submitted_at IS NOT NULL ORDER BY a.submitted_at DESC, a.id DESC LIMIT 1) AS score
                    FROM exams e
                    JOIN users creator ON creator.id=e.created_by AND creator.role='ADMIN'
                    %s
                    LEFT JOIN exam_questions eq ON eq.exam_id=e.id
                    WHERE (? = 1 OR e.target_student_id IS NULL OR e.target_student_id = ?)
                    GROUP BY e.id
                    ORDER BY e.created_at DESC, e.id DESC
                    """.formatted(EXAM_COLUMNS, TARGET_JOIN);
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, userId);
                s.setLong(2, userId);
                s.setInt(3, manager ? 1 : 0);
                s.setLong(4, userId);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        Long attemptId = r.getObject("attempt_id") == null ? null : r.getLong("attempt_id");
                        Double score = r.getObject("score") == null ? null : r.getDouble("score");
                        values.add(new ExamSummary(map(r), r.getInt("question_count"), attemptId, score));
                    }
                }
            }
            return values;
        });
    }

    /** Đề do một Admin tạo mới được coi là đã phát hành (đề cũ do tài khoản khác tạo bị ẩn). */
    public boolean isPublished(long examId) {
        return database.use(c -> {
            String sql = "SELECT 1 FROM exams e JOIN users u ON u.id=e.created_by WHERE e.id=? AND u.role='ADMIN'";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, examId);
                try (ResultSet r = s.executeQuery()) { return r.next(); }
            }
        });
    }

    /** Các lượt đã nộp của sinh viên với đề này, cũ trước (để luật làm bài chọn điểm hiển thị). */
    public List<Attempt> submittedAttempts(long examId, long studentId) {
        return database.use(c -> {
            List<Attempt> values = new ArrayList<>();
            String sql = "SELECT * FROM attempts WHERE exam_id=? AND student_id=? AND submitted_at IS NOT NULL ORDER BY id";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, examId);
                s.setLong(2, studentId);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        values.add(new Attempt(r.getLong("id"), r.getLong("exam_id"), r.getLong("student_id"),
                                r.getDouble("score"), r.getString("started_at"), r.getString("submitted_at")));
                    }
                }
            }
            return values;
        });
    }

    public List<Question> questions(long examId){
        List<Long> ids=database.use(c->{List<Long> values=new ArrayList<>();try(PreparedStatement s=c.prepareStatement("SELECT question_id FROM exam_questions WHERE exam_id=? ORDER BY q_order")){s.setLong(1,examId);try(ResultSet r=s.executeQuery()){while(r.next())values.add(r.getLong(1));}}return values;});
        return questionDao.findByIds(ids);
    }

    private void insertQuestions(java.sql.Connection c, long examId, List<Question> questions) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("INSERT INTO exam_questions(exam_id,question_id,q_order) VALUES(?,?,?)")) {
            for (int i = 0; i < questions.size(); i++) {
                s.setLong(1, examId);s.setLong(2, questions.get(i).getId());s.setInt(3, i + 1);s.addBatch();
            }
            s.executeBatch();
        }
    }

    /** Dựng lại {@link Exam} và đúng lớp con của {@link ExamAudience} từ một dòng kết quả. */
    private Exam map(ResultSet r) throws SQLException {
        ExamAudience audience = r.getObject("target_student_id") == null
                ? new PublicAudience()
                : new PrivateAudience(r.getLong("target_student_id"), r.getString("target_username"));
        return new Exam(r.getLong("id"), r.getString("title"), r.getString("exam_type"), r.getInt("time_limit_sec"),
                r.getLong("created_by"), r.getString("created_at"), audience);
    }
}
