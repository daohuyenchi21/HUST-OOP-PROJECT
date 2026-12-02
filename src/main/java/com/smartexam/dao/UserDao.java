package com.smartexam.dao;

import com.smartexam.model.Admin;
import com.smartexam.model.Student;
import com.smartexam.model.User;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class UserDao {
    private final Database database;

    public UserDao(Database database) { this.database = database; }

    public Optional<User> findByUsername(String username) {
        return database.use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM users WHERE username = ?")) {
                statement.setString(1, username);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? Optional.of(map(result)) : Optional.empty();
                }
            }
        });
    }

    public Optional<User> findById(long id) {
        return database.use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM users WHERE id = ?")) {
                statement.setLong(1, id);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? Optional.of(map(result)) : Optional.empty();
                }
            }
        });
    }

    /** Tất cả tài khoản sinh viên, sắp theo tên đăng nhập. */
    public List<Student> findStudents() {
        return database.use(connection -> {
            List<Student> students = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM users WHERE role = 'STUDENT' ORDER BY username");
                 ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    students.add(new Student(result.getLong("id"), result.getString("username"),
                        result.getString("password_hash")));
                }
            }
            return students;
        });
    }

    public User createStudent(String username, String passwordHash) {
        long id = database.use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users(username, password_hash, role) VALUES(?, ?, 'STUDENT')",
                Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, username);
                statement.setString(2, passwordHash);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) { keys.next(); return keys.getLong(1); }
            }
        });
        return new Student(id, username, passwordHash);
    }

    private User map(ResultSet result) throws java.sql.SQLException {
        long id = result.getLong("id");
        String username = result.getString("username");
        String password = result.getString("password_hash");
        return "ADMIN".equals(result.getString("role"))
            ? new Admin(id, username, password) : new Student(id, username, password);
    }
}
