package com.smartexam.dao;

import com.smartexam.model.Attempt;
import com.smartexam.model.LearningProgress;
import com.smartexam.model.TagProgress;
import com.smartexam.model.Answer;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lượt làm bài và câu trả lời. Một lượt đi qua hai trạng thái:
 * <pre>
 *   start()  →  ĐANG LÀM (started_at = lúc bắt đầu, submitted_at = NULL)
 *   submit() →  ĐÃ NỘP   (submitted_at = lúc nộp, có điểm và câu trả lời)
 * </pre>
 * Lượt đang làm mà quá giờ được {@link #closeExpired} đóng lại với 0 điểm.
 * Mọi thống kê chỉ tính các lượt đã nộp.
 */
public final class AttemptDao {
    public record ScoredAnswer(long questionId, String selected, double score) {}

    private static final String SUBMITTED = "submitted_at IS NOT NULL";

    private final Database database;

    public AttemptDao(Database database) { this.database = database; }

    /** Bắt đầu một lượt: server ghi thời điểm bắt đầu để tự kiểm tra giờ khi nộp. */
    public Attempt start(long examId, long studentId, Instant startedAt) {
        return database.transaction(c -> {
            String now = startedAt.toString();
            try (PreparedStatement s = c.prepareStatement(
                    "INSERT INTO attempts(exam_id,student_id,score,started_at,submitted_at) VALUES(?,?,0,?,NULL)",
                    Statement.RETURN_GENERATED_KEYS)) {
                s.setLong(1, examId);
                s.setLong(2, studentId);
                s.setString(3, now);
                s.executeUpdate();
                try (ResultSet r = s.getGeneratedKeys()) {
                    r.next();
                    return new Attempt(r.getLong(1), examId, studentId, 0, now, null);
                }
            }
        });
    }

    /** Lượt đang làm dở (chưa nộp) của sinh viên với đề này, nếu có. */
    public Optional<Attempt> findInProgress(long examId, long studentId) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement(
                    "SELECT * FROM attempts WHERE exam_id=? AND student_id=? AND submitted_at IS NULL ORDER BY id DESC LIMIT 1")) {
                s.setLong(1, examId);
                s.setLong(2, studentId);
                try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    /** Mọi lượt của sinh viên với đề này (đã nộp và đang làm), cũ trước. */
    public List<Attempt> forExam(long examId, long studentId) {
        return database.use(c -> {
            List<Attempt> values = new ArrayList<>();
            try (PreparedStatement s = c.prepareStatement(
                    "SELECT * FROM attempts WHERE exam_id=? AND student_id=? ORDER BY id")) {
                s.setLong(1, examId);
                s.setLong(2, studentId);
                try (ResultSet r = s.executeQuery()) { while (r.next()) values.add(map(r)); }
            }
            return values;
        });
    }

    /**
     * Nộp lượt đang làm: lưu câu trả lời, tổng điểm và thời điểm nộp.
     * Lượt đã nộp rồi (vd bấm Nộp hai lần) thì báo lỗi, không lưu trùng.
     */
    public Attempt submit(long attemptId, List<ScoredAnswer> answers, Instant submittedAt) {
        return database.transaction(c -> {
            String now = submittedAt.toString();
            double total = answers.stream().mapToDouble(ScoredAnswer::score).sum();
            try (PreparedStatement s = c.prepareStatement(
                    "UPDATE attempts SET score=?, submitted_at=? WHERE id=? AND submitted_at IS NULL")) {
                s.setDouble(1, total);
                s.setString(2, now);
                s.setLong(3, attemptId);
                if (s.executeUpdate() == 0) throw new IllegalArgumentException("Bài làm đã được nộp trước đó");
            }
            try (PreparedStatement s = c.prepareStatement(
                    "INSERT INTO answers(attempt_id,question_id,selected,score) VALUES(?,?,?,?)")) {
                for (ScoredAnswer answer : answers) {
                    s.setLong(1, attemptId);
                    s.setLong(2, answer.questionId());
                    s.setString(3, answer.selected());
                    s.setDouble(4, answer.score());
                    s.addBatch();
                }
                s.executeBatch();
            }
            return findById(c, attemptId).orElseThrow();
        });
    }

    /** Đóng lượt đang làm đã quá giờ: tính là đã nộp với 0 điểm, không có câu trả lời. */
    public void closeExpired(long attemptId, Instant closedAt) {
        database.use(c -> {
            try (PreparedStatement s = c.prepareStatement(
                    "UPDATE attempts SET score=0, submitted_at=? WHERE id=? AND submitted_at IS NULL")) {
                s.setString(1, closedAt.toString());
                s.setLong(2, attemptId);
                s.executeUpdate();
                return null;
            }
        });
    }

    /** Lịch sử các lượt đã nộp của sinh viên, mới trước. */
    public List<Attempt> history(long studentId) {
        return database.use(c -> {
            List<Attempt> values = new ArrayList<>();
            try (PreparedStatement s = c.prepareStatement(
                    "SELECT * FROM attempts WHERE student_id=? AND " + SUBMITTED + " ORDER BY submitted_at DESC")) {
                s.setLong(1, studentId);
                try (ResultSet r = s.executeQuery()) { while (r.next()) values.add(map(r)); }
            }
            return values;
        });
    }

    public Optional<Attempt> findById(long id) {
        return database.use(c -> findById(c, id));
    }

    public List<Answer> answers(long attemptId){return database.use(c->{List<Answer> values=new ArrayList<>();try(PreparedStatement s=c.prepareStatement("SELECT * FROM answers WHERE attempt_id=? ORDER BY id")){s.setLong(1,attemptId);try(ResultSet r=s.executeQuery()){while(r.next())values.add(new Answer(r.getLong("id"),r.getLong("attempt_id"),r.getLong("question_id"),r.getString("selected"),r.getDouble("score")));}}return values;});}

    public List<LearningProgress> progress(long studentId){return database.use(c->{
        List<LearningProgress> values=new ArrayList<>();
        String sql="SELECT t.id,t.name,COALESCE(SUM(a.score),0) earned,COUNT(a.id) possible FROM topics t LEFT JOIN questions q ON q.topic_id=t.id LEFT JOIN answers a ON a.question_id=q.id AND a.attempt_id IN (SELECT id FROM attempts WHERE student_id=? AND "+SUBMITTED+") GROUP BY t.id,t.name,t.order_index ORDER BY t.order_index";
        try(PreparedStatement s=c.prepareStatement(sql)){s.setLong(1,studentId);try(ResultSet r=s.executeQuery()){while(r.next()){double earned=r.getDouble("earned"),possible=r.getDouble("possible");values.add(new LearningProgress(r.getLong("id"),r.getString("name"),earned,possible,possible==0?0:earned/possible));}}}
        return values;
    });}

    /** Điểm cao nhất sinh viên từng đạt ở mỗi câu đã làm (questionId → điểm, tối đa 1.0). */
    public Map<Long, Double> bestScores(long studentId){return database.use(c->{
        Map<Long, Double> values=new HashMap<>();
        String sql="SELECT a.question_id, MAX(a.score) AS best FROM answers a JOIN attempts t ON t.id=a.attempt_id WHERE t.student_id=? AND t."+SUBMITTED+" GROUP BY a.question_id";
        try(PreparedStatement s=c.prepareStatement(sql)){s.setLong(1,studentId);try(ResultSet r=s.executeQuery()){while(r.next())values.put(r.getLong("question_id"),r.getDouble("best"));}}
        return values;
    });}

    public List<TagProgress> tagProgress(long studentId){return database.use(c->{
        List<TagProgress> values=new ArrayList<>();String sql="SELECT t.id,t.name,t.type,COALESCE(SUM(a.score),0) earned,COUNT(a.id) possible FROM tags t LEFT JOIN question_tags qt ON qt.tag_id=t.id LEFT JOIN answers a ON a.question_id=qt.question_id AND a.attempt_id IN (SELECT id FROM attempts WHERE student_id=? AND "+SUBMITTED+") GROUP BY t.id,t.name,t.type ORDER BY t.type,t.name";
        try(PreparedStatement s=c.prepareStatement(sql)){s.setLong(1,studentId);try(ResultSet r=s.executeQuery()){while(r.next()){double earned=r.getDouble("earned"),possible=r.getDouble("possible");values.add(new TagProgress(r.getLong("id"),r.getString("name"),r.getString("type"),earned,possible,possible==0?0:earned/possible));}}}return values;
    });}

    private Optional<Attempt> findById(java.sql.Connection c, long id) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM attempts WHERE id=?")) {
            s.setLong(1, id);
            try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
        }
    }

    private Attempt map(ResultSet r) throws SQLException {
        return new Attempt(r.getLong("id"), r.getLong("exam_id"), r.getLong("student_id"), r.getDouble("score"),
                r.getString("started_at"), r.getString("submitted_at"));
    }
}
