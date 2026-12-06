package com.smartexam.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Tập "câu hỏi cần làm lại" của từng người dùng: thuộc tập khi flagged (tự đánh dấu) hoặc wrong_pending (làm sai gần nhất). */
public final class ReviewDao {
    public record Entry(long questionId, boolean flagged, boolean wrongPending) {}

    private final Database database;

    public ReviewDao(Database database) { this.database = database; }

    static void applyResults(Connection c, long userId, List<AttemptDao.ScoredAnswer> answers) throws SQLException {
        String now = Instant.now().toString();
        for (AttemptDao.ScoredAnswer answer : answers) applyResult(c, userId, answer.questionId(), answer.score() >= 1.0, now);
    }

    static void applyResult(Connection c, long userId, long questionId, boolean correct, String now) throws SQLException {
        if (!correct) {
            try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO user_question_state(user_id,question_id,flagged,wrong_pending,updated_at) VALUES(?,?,0,1,?) "
                    + "ON CONFLICT(user_id,question_id) DO UPDATE SET wrong_pending=1, updated_at=excluded.updated_at")) {
                s.setLong(1, userId); s.setLong(2, questionId); s.setString(3, now);
                s.executeUpdate();
            }
            return;
        }
        try (PreparedStatement s = c.prepareStatement(
            "UPDATE user_question_state SET wrong_pending=0, updated_at=? WHERE user_id=? AND question_id=?")) {
            s.setString(1, now); s.setLong(2, userId); s.setLong(3, questionId);
            s.executeUpdate();
        }
        deleteIfClear(c, userId, questionId);
    }

    private static void deleteIfClear(Connection c, long userId, long questionId) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
            "DELETE FROM user_question_state WHERE user_id=? AND question_id=? AND flagged=0 AND wrong_pending=0")) {
            s.setLong(1, userId); s.setLong(2, questionId);
            s.executeUpdate();
        }
    }

    public void recordCheck(long userId, long questionId, boolean correct) {
        database.transaction(c -> { applyResult(c, userId, questionId, correct, Instant.now().toString()); return null; });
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

    public List<Entry> list(long userId) {
        return database.use(c -> {
            List<Entry> values = new ArrayList<>();
            try (PreparedStatement s = c.prepareStatement(
                "SELECT st.question_id,st.flagged,st.wrong_pending FROM user_question_state st "
                    + "JOIN questions q ON q.id=st.question_id AND q.exam_id IS NOT NULL "
                    + "WHERE st.user_id=? ORDER BY st.updated_at DESC, st.question_id")) {
                s.setLong(1, userId);
                try (ResultSet r = s.executeQuery()) { while (r.next()) values.add(map(r)); }
            }
            return values;
        });
    }

    private static Entry map(ResultSet r) throws SQLException {
        return new Entry(r.getLong("question_id"), r.getInt("flagged") == 1, r.getInt("wrong_pending") == 1);
    }
}
