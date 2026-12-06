package com.smartexam.dao;

import com.smartexam.model.Exam;
import com.smartexam.model.Question;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ExamDao {
    public record ExamSummary(Exam exam, int questionCount, Long attemptId, Double score, Double maxScore) {}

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
            return id;
        });
    }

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
            try (PreparedStatement s = c.prepareStatement("DELETE FROM questions WHERE exam_id=?")) {
                s.setLong(1, examId);s.executeUpdate();
            }
            linkCopies(c, examId, questions);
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

    public Optional<Exam> findById(long id){return database.use(c->{try(PreparedStatement s=c.prepareStatement("SELECT * FROM exams WHERE id=?")){s.setLong(1,id);try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(new Exam(r.getLong("id"),r.getString("title"),r.getString("exam_type"),r.getInt("time_limit_sec"),r.getLong("created_by"),r.getString("created_at"))):Optional.empty();}}});}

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
                        Exam exam = new Exam(r.getLong("id"), r.getString("title"), r.getString("exam_type"), r.getInt("time_limit_sec"), r.getLong("created_by"), r.getString("created_at"));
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
