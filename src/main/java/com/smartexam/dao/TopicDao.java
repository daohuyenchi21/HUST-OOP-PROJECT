package com.smartexam.dao;

import com.smartexam.model.Topic;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class TopicDao implements GenericDao<Topic> {
    private final Database database;
    public TopicDao(Database database) { this.database = database; }

    @Override public Optional<Topic> findById(long id) { return find("id", id); }
    /** Mã topic chỉ duy nhất trong một môn, nên luôn tra theo cặp (môn, tên). */
    public Optional<Topic> findByCourseAndName(long courseId, String name) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT * FROM topics WHERE course_id=? AND name=?")) {
                s.setLong(1, courseId); s.setString(2, name); try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    private Optional<Topic> find(String column, long value) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT * FROM topics WHERE " + column + "=?")) {
                s.setLong(1, value); try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    @Override public List<Topic> findAll() { return findByCourse(null); }
    public List<Topic> findByCourse(Long courseId) {
        return database.use(c -> {
            List<Topic> values = new ArrayList<>();
            String sql = "SELECT * FROM topics" + (courseId == null ? "" : " WHERE course_id=?") + " ORDER BY order_index";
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

    /** Số câu hỏi của topic đang nằm trong đề; khác 0 thì không xoá được topic. */
    public int countExamQuestions(long topicId) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement(
                "SELECT COUNT(*) FROM exam_questions eq JOIN questions q ON q.id=eq.question_id WHERE q.topic_id=?")) {
                s.setLong(1, topicId);
                try (ResultSet r = s.executeQuery()) { return r.getInt(1); }
            }
        });
    }

    @Override public void delete(long id) { database.use(c -> { try (PreparedStatement s = c.prepareStatement("DELETE FROM topics WHERE id=?")) { s.setLong(1,id); s.executeUpdate(); return null; } }); }
    private Topic map(ResultSet r) throws java.sql.SQLException { return new Topic(r.getLong("id"), r.getLong("course_id"), r.getString("name"), r.getInt("order_index")); }
}
