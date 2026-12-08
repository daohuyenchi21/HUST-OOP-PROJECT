package com.smartexam.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tập "câu hỏi cần làm lại" của từng học viên: một câu vào tập khi làm sai trong một lần THI (wrong_pending) hoặc khi tự đánh dấu lúc thi (flagged),
 * và chỉ rời tập khi làm đúng trong một lần LÀM LẠI tập (hoặc bỏ đánh dấu khi không còn sai).
 */
public final class ReviewDao {
    public record Entry(long questionId, boolean flagged, boolean wrongPending) {}

    private final Database database;

    public ReviewDao(Database database) { this.database = database; }

    /**
     * Sau một lượt THI: câu làm sai vào tập (wrong_pending). Câu làm đúng không đổi gì: chỉ lần làm lại tập mới đưa câu ra khỏi tập.
     */
    static void applyResults(Connection c, long userId, List<AttemptDao.ScoredAnswer> answers) throws SQLException {
        String now = Instant.now().toString();
        for (AttemptDao.ScoredAnswer answer : answers) {
            if (answer.score() >= 1.0) continue;
            try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO user_question_state(user_id,question_id,flagged,wrong_pending,updated_at) VALUES(?,?,0,1,?) "
                    + "ON CONFLICT(user_id,question_id) DO UPDATE SET wrong_pending=1, updated_at=excluded.updated_at")) {
                s.setLong(1, userId); s.setLong(2, answer.questionId()); s.setString(3, now);
                s.executeUpdate();
            }
        }
    }

    /**
     * Sau một lần LÀM LẠI tập: s1 bắt đầu bằng s0; câu đúng bị loại khỏi s1, câu sai giữ nguyên; rồi s0 = s1.
     * Câu được thêm vào tập trong lúc đang làm (không có trong lượt) không bị đụng tới.
     */
    static void applyReviewRun(Connection c, long userId, List<AttemptDao.ScoredAnswer> answers) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("DELETE FROM user_question_state WHERE user_id=? AND question_id=?")) {
            for (AttemptDao.ScoredAnswer answer : answers) {
                if (answer.score() < 1.0) continue;
                s.setLong(1, userId); s.setLong(2, answer.questionId());
                s.addBatch();
            }
            s.executeBatch();
        }
    }

    private static void deleteIfClear(Connection c, long userId, long questionId) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
            "DELETE FROM user_question_state WHERE user_id=? AND question_id=? AND flagged=0 AND wrong_pending=0")) {
            s.setLong(1, userId); s.setLong(2, questionId);
            s.executeUpdate();
        }
    }

    /** Số câu hiện có trong tập của học viên. */
    public int count(long userId) { return count(userId, null); }

    /** Số câu trong tập của học viên; {@code courseId} khác null thì chỉ tính câu của môn đó. */
    public int count(long userId, Long courseId) {
        return database.use(c -> {
            String sql = "SELECT COUNT(*) FROM user_question_state st JOIN questions q ON q.id=st.question_id AND q.exam_id IS NOT NULL "
                + (courseId == null ? "" : "JOIN topics t ON t.id=q.topic_id AND t.course_id=? ") + "WHERE st.user_id=?";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                int i = 1;
                if (courseId != null) s.setLong(i++, courseId);
                s.setLong(i, userId);
                try (ResultSet r = s.executeQuery()) { r.next(); return r.getInt(1); }
            }
        });
    }

    public void setFlag(long userId, long questionId, boolean flagged) {
        database.transaction(c -> {
            String now = Instant.now().toString();
            if (flagged) {
                try (PreparedStatement s = c.prepareStatement(
                    "INSERT INTO user_question_state(user_id,question_id,flagged,wrong_pending,updated_at) VALUES(?,?,1,0,?) "
                        + "ON CONFLICT(user_id,question_id) DO UPDATE SET flagged=1, updated_at=excluded.updated_at")) {
                    s.setLong(1, userId); s.setLong(2, questionId); s.setString(3, now);
                    s.executeUpdate();
                }
            } else {
                try (PreparedStatement s = c.prepareStatement(
                    "UPDATE user_question_state SET flagged=0, updated_at=? WHERE user_id=? AND question_id=?")) {
                    s.setString(1, now); s.setLong(2, userId); s.setLong(3, questionId);
                    s.executeUpdate();
                }
                deleteIfClear(c, userId, questionId);
            }
            return null;
        });
    }

    public Optional<Entry> find(long userId, long questionId) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement(
                "SELECT question_id,flagged,wrong_pending FROM user_question_state WHERE user_id=? AND question_id=?")) {
                s.setLong(1, userId); s.setLong(2, questionId);
                try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.<Entry>empty(); }
            }
        });
    }

    public List<Entry> list(long userId) { return list(userId, null); }

    /** Các câu trong tập của học viên; {@code courseId} khác null thì chỉ lấy câu của môn đó. */
    public List<Entry> list(long userId, Long courseId) {
        return database.use(c -> {
            List<Entry> values = new ArrayList<>();
            String sql = "SELECT st.question_id,st.flagged,st.wrong_pending FROM user_question_state st "
                + "JOIN questions q ON q.id=st.question_id AND q.exam_id IS NOT NULL "
                + (courseId == null ? "" : "JOIN topics t ON t.id=q.topic_id AND t.course_id=? ")
                + "WHERE st.user_id=? ORDER BY st.updated_at DESC, st.question_id";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                int i = 1;
                if (courseId != null) s.setLong(i++, courseId);
                s.setLong(i, userId);
                try (ResultSet r = s.executeQuery()) { while (r.next()) values.add(map(r)); }
            }
            return values;
        });
    }

    private static Entry map(ResultSet r) throws SQLException {
        return new Entry(r.getLong("question_id"), r.getInt("flagged") == 1, r.getInt("wrong_pending") == 1);
    }
}
