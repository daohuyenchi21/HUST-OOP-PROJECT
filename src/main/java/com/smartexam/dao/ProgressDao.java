package com.smartexam.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Truy vấn dành cho trang Tổng quan: câu đã làm gần nhất của học viên, tag, số câu ngân hàng, lượt nộp theo môn. */
public final class ProgressDao {
    /** Lần trả lời gần nhất của một câu (các bản sao của cùng một câu nguồn tính là một câu). */
    public record Latest(long key, long questionId, long topicId, long courseId, double score, long attemptId, String submittedAt) {}
    public record TagCount(long topicId, String name, String type, long count) {}
    public record AttemptRow(long id, String submittedAt, double score, double maxScore, String kind, Long courseId) {}

    private final Database database;
    public ProgressDao(Database database) { this.database = database; }

    /**
     * Mỗi câu (theo câu nguồn, hoặc chính nó khi không có nguồn) giữ lần trả lời của lượt nộp mới nhất,
     * tính cả lượt thi lẫn lượt làm lại.
     */
    public List<Latest> latestAnswers(long studentId) {
        return database.use(c -> {
            Map<Long, Latest> latest = new LinkedHashMap<>();
            String sql = "SELECT COALESCE(q.source_question_id,q.id) AS k, q.id, q.topic_id, tp.course_id, a.score, t.id AS attempt_id, t.submitted_at "
                + "FROM answers a JOIN attempts t ON t.id=a.attempt_id AND t.student_id=? AND t.submitted_at IS NOT NULL "
                + "JOIN questions q ON q.id=a.question_id JOIN topics tp ON tp.id=q.topic_id ORDER BY t.id, a.id";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, studentId);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) latest.put(r.getLong("k"), new Latest(r.getLong("k"), r.getLong("id"), r.getLong("topic_id"),
                        r.getLong("course_id"), r.getDouble("score"), r.getLong("attempt_id"), r.getString("submitted_at")));
                }
            }
            return new ArrayList<>(latest.values());
        });
    }

    /** Tag của các câu mà học viên đã trả lời: câu hỏi → danh sách {tên, loại}. */
    public Map<Long, List<String[]>> tagsOfAnswered(long studentId) {
        return database.use(c -> {
            Map<Long, List<String[]>> tags = new HashMap<>();
            String sql = "SELECT qt.question_id, g.name, g.type FROM question_tags qt JOIN tags g ON g.id=qt.tag_id "
                + "WHERE qt.question_id IN (SELECT a.question_id FROM answers a JOIN attempts t ON t.id=a.attempt_id WHERE t.student_id=?)";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, studentId);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) tags.computeIfAbsent(r.getLong(1), k -> new ArrayList<>()).add(new String[]{r.getString(2), r.getString(3)});
                }
            }
            return tags;
        });
    }

    /** Số câu đã duyệt của ngân hàng theo chủ đề của một môn. */
    public Map<Long, Long> approvedByTopic(long courseId) {
        return database.use(c -> {
            Map<Long, Long> counts = new HashMap<>();
            String sql = "SELECT q.topic_id, COUNT(*) FROM questions q JOIN topics t ON t.id=q.topic_id "
                + "WHERE q.exam_id IS NULL AND q.status='APPROVED' AND t.course_id=? GROUP BY q.topic_id";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, courseId);
                try (ResultSet r = s.executeQuery()) { while (r.next()) counts.put(r.getLong(1), r.getLong(2)); }
            }
            return counts;
        });
    }

    /** Số câu đã duyệt của ngân hàng theo (chủ đề, tag) của một môn. */
    public List<TagCount> approvedByTopicAndTag(long courseId) {
        return database.use(c -> {
            List<TagCount> values = new ArrayList<>();
            String sql = "SELECT q.topic_id, g.name, g.type, COUNT(*) FROM questions q JOIN topics t ON t.id=q.topic_id "
                + "JOIN question_tags qt ON qt.question_id=q.id JOIN tags g ON g.id=qt.tag_id "
                + "WHERE q.exam_id IS NULL AND q.status='APPROVED' AND t.course_id=? GROUP BY q.topic_id, g.name, g.type";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, courseId);
                try (ResultSet r = s.executeQuery()) { while (r.next()) values.add(new TagCount(r.getLong(1), r.getString(2), r.getString(3), r.getLong(4))); }
            }
            return values;
        });
    }

    /**
     * Các lượt đã nộp của học viên (mới nhất trước) kèm môn. Môn của lượt thi lấy từ đề; lượt làm lại nằm trong đề ẩn
     * nên lấy theo môn của câu đầu tiên trong lượt.
     */
    public List<AttemptRow> attempts(long studentId) {
        return database.use(c -> {
            List<AttemptRow> values = new ArrayList<>();
            String sql = "SELECT t.id, t.submitted_at, t.score, t.max_score, t.kind, COALESCE(e.course_id, "
                + "(SELECT tp.course_id FROM answers a JOIN questions q ON q.id=a.question_id JOIN topics tp ON tp.id=q.topic_id "
                + "WHERE a.attempt_id=t.id ORDER BY a.id LIMIT 1)) AS course_id "
                + "FROM attempts t JOIN exams e ON e.id=t.exam_id WHERE t.student_id=? AND t.submitted_at IS NOT NULL ORDER BY t.id DESC";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, studentId);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) values.add(new AttemptRow(r.getLong(1), r.getString(2), r.getDouble(3), r.getDouble(4), r.getString(5),
                        r.getObject(6) == null ? null : r.getLong(6)));
                }
            }
            return values;
        });
    }

    /** Số mục trong tập "cần làm lại" của học viên thuộc một môn. */
    public long reviewCount(long studentId, long courseId) {
        return database.use(c -> {
            String sql = "SELECT COUNT(*) FROM user_question_state s JOIN questions q ON q.id=s.question_id JOIN topics t ON t.id=q.topic_id "
                + "WHERE s.user_id=? AND t.course_id=?";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setLong(1, studentId); s.setLong(2, courseId);
                try (ResultSet r = s.executeQuery()) { r.next(); return r.getLong(1); }
            }
        });
    }
}
