package com.smartexam.dao;

import com.smartexam.model.Topic;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class TopicDao implements GenericDao<Topic> {
    /** Không đọc nội dung tóm tắt khi liệt kê: chỉ cần biết có hay không. */
    private static final String COLUMNS = "id, course_id, name, order_index, (summary IS NOT NULL AND summary <> '') AS has_summary";
    public static final int MAX_SUMMARY_CHARS = 200_000;
    private final Database database;
    public TopicDao(Database database) { this.database = database; }

    /** Nội dung markdown tóm tắt lý thuyết của chủ đề, hoặc rỗng nếu chưa có. */
    public Optional<String> summary(long topicId) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT summary FROM topics WHERE id=?")) {
                s.setLong(1, topicId);
                try (ResultSet r = s.executeQuery()) {
                    if (!r.next()) throw new IllegalArgumentException("Không tìm thấy chủ đề");
                    String text = r.getString(1);
                    return text == null || text.isBlank() ? Optional.<String>empty() : Optional.of(text);
                }
            }
        });
    }

    /** Đặt (hoặc xóa khi {@code markdown} rỗng) nội dung tóm tắt của chủ đề. */
    public void setSummary(long topicId, String markdown) {
        database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("UPDATE topics SET summary=? WHERE id=?")) {
                if (markdown == null || markdown.isBlank()) s.setNull(1, java.sql.Types.VARCHAR); else s.setString(1, markdown);
                s.setLong(2, topicId);
                if (s.executeUpdate() == 0) throw new IllegalArgumentException("Không tìm thấy chủ đề");
                return null;
            }
        });
    }

    @Override public Optional<Topic> findById(long id) { return find("id", id); }
    /** Mã topic chỉ duy nhất trong một môn, nên luôn tra theo cặp (môn, tên). */
    public Optional<Topic> findByCourseAndName(long courseId, String name) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT " + COLUMNS + " FROM topics WHERE course_id=? AND name=?")) {
                s.setLong(1, courseId); s.setString(2, name); try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    private Optional<Topic> find(String column, long value) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT " + COLUMNS + " FROM topics WHERE " + column + "=?")) {
                s.setLong(1, value); try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    @Override public List<Topic> findAll() { return findByCourse(null); }
    public List<Topic> findByCourse(Long courseId) {
        return database.use(c -> {
            List<Topic> values = new ArrayList<>();
            String sql = "SELECT " + COLUMNS + " FROM topics" + (courseId == null ? "" : " WHERE course_id=?") + " ORDER BY order_index";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                if (courseId != null) s.setLong(1, courseId);
                try (ResultSet r = s.executeQuery()) { while (r.next()) values.add(map(r)); }
            }
            return values;
        });
    }

    @Override public long create(Topic value) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO topics(course_id,name,order_index) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                s.setLong(1, value.courseId()); s.setString(2, value.name()); s.setInt(3, value.orderIndex()); s.executeUpdate();
                try (ResultSet r = s.getGeneratedKeys()) { r.next(); return r.getLong(1); }
            }
        });
    }

    public void update(long id,String name,int order){database.use(c->{try(PreparedStatement s=c.prepareStatement("UPDATE topics SET name=?,order_index=? WHERE id=?")){s.setString(1,name);s.setInt(2,order);s.setLong(3,id);if(s.executeUpdate()==0)throw new IllegalArgumentException("Không tìm thấy topic");return null;}});}

    @Override public void delete(long id) { database.use(c -> { try (PreparedStatement s = c.prepareStatement("DELETE FROM topics WHERE id=?")) { s.setLong(1,id); s.executeUpdate(); return null; } }); }
    private Topic map(ResultSet r) throws java.sql.SQLException { return new Topic(r.getLong("id"), r.getLong("course_id"), r.getString("name"), r.getInt("order_index"), r.getBoolean("has_summary")); }
}
