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
            try (PreparedStatement s = c.prepareStatement("INSERT INTO courses(name) VALUES(?)", Statement.RETURN_GENERATED_KEYS)) {
                s.setString(1, value.name()); s.executeUpdate();
                try (ResultSet r = s.getGeneratedKeys()) { r.next(); return r.getLong(1); }
            }
        });
    }

    public void update(long id,String name){database.use(c->{try(PreparedStatement s=c.prepareStatement("UPDATE courses SET name=? WHERE id=?")){s.setString(1,name);s.setLong(2,id);if(s.executeUpdate()==0)throw new IllegalArgumentException("Không tìm thấy môn học");return null;}});}

    @Override public void delete(long id) {
        database.use(c -> { try (PreparedStatement s = c.prepareStatement("DELETE FROM courses WHERE id=?")) { s.setLong(1, id); s.executeUpdate(); return null; } });
    }

    private Course map(ResultSet r) throws java.sql.SQLException { return new Course(r.getLong("id"), r.getString("name")); }
}
