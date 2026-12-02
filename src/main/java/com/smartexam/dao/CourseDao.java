package com.smartexam.dao;

import com.smartexam.model.Course;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class CourseDao implements GenericDao<Course> {
    private final Database database;
    public CourseDao(Database database) { this.database = database; }

    @Override public Optional<Course> findById(long id) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT * FROM courses WHERE id=?")) {
                s.setLong(1, id);
                try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    @Override public List<Course> findAll() {
        return database.use(c -> {
            List<Course> values = new ArrayList<>();
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT * FROM courses ORDER BY id")) {
                while (r.next()) values.add(map(r));
            }
            return values;
        });
    }

    @Override public long create(Course value) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("INSERT INTO courses(name, code) VALUES(?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                s.setString(1, value.name()); s.setString(2, value.code()); s.executeUpdate();
                try (ResultSet r = s.getGeneratedKeys()) { r.next(); return r.getLong(1); }
            }
        });
    }

    public void update(long id,String code,String name){database.use(c->{try(PreparedStatement s=c.prepareStatement("UPDATE courses SET name=?,code=? WHERE id=?")){s.setString(1,name);s.setString(2,code);s.setLong(3,id);if(s.executeUpdate()==0)throw new IllegalArgumentException("Không tìm thấy môn học");return null;}});}

    /** Tìm theo mã môn, không phân biệt hoa thường. */
    public Optional<Course> findByCode(String code) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT * FROM courses WHERE lower(code)=lower(?) ORDER BY id")) {
                s.setString(1, code);
                try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    /** Tìm theo tên đầy đủ, không phân biệt hoa thường. */
    public Optional<Course> findByName(String name) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement("SELECT * FROM courses WHERE lower(name)=lower(?) ORDER BY id")) {
                s.setString(1, name);
                try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
            }
        });
    }

    /** Số câu hỏi của môn đang nằm trong đề; khác 0 thì không xoá được môn. */
    public int countExamQuestions(long courseId) {
        return database.use(c -> {
            try (PreparedStatement s = c.prepareStatement(
                "SELECT COUNT(*) FROM exam_questions eq JOIN questions q ON q.id=eq.question_id "
                    + "JOIN topics t ON t.id=q.topic_id WHERE t.course_id=?")) {
                s.setLong(1, courseId);
                try (ResultSet r = s.executeQuery()) { return r.getInt(1); }
            }
        });
    }

    @Override public void delete(long id) {
        database.use(c -> { try (PreparedStatement s = c.prepareStatement("DELETE FROM courses WHERE id=?")) { s.setLong(1, id); s.executeUpdate(); return null; } });
    }

    private Course map(ResultSet r) throws java.sql.SQLException { return new Course(r.getLong("id"), r.getString("code"), r.getString("name")); }
}
