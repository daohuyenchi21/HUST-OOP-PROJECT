package com.smartexam.dao;

import com.smartexam.model.Admin;
import com.smartexam.model.Student;
import com.smartexam.model.User;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Optional;

public final class UserDao {
    private final Database database;

    public UserDao(Database database) { this.database = database; }

    public Optional<User> findByUsername(String username) {
        return database.use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM users WHERE lower(username) = lower(?)")) {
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

    public User createStudent(String username, String passwordHash) {
        long id;
        try { id = insertStudent(username, passwordHash); }
        catch (IllegalStateException exception) {
            if (isUniqueViolation(exception)) throw new IllegalArgumentException("Tên đăng nhập đã tồn tại");
            throw exception;
        }
        return new Student(id, username, passwordHash);
    }

    private static boolean isUniqueViolation(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof java.sql.SQLException sql
                && ("23505".equals(sql.getSQLState()) || (sql.getMessage() != null && sql.getMessage().contains("UNIQUE constraint failed")))) return true;
        }
        return false;
    }

    private long insertStudent(String username, String passwordHash) {
        return database.use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users(username, password_hash, role) VALUES(?, ?, 'STUDENT')",
                Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, username);
                statement.setString(2, passwordHash);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) { keys.next(); return keys.getLong(1); }
            }
        });
    }

    private User map(ResultSet result) throws java.sql.SQLException {
        long id = result.getLong("id");
        String username = result.getString("username");
        String password = result.getString("password_hash");
        return "ADMIN".equals(result.getString("role"))
            ? new Admin(id, username, password) : new Student(id, username, password);
    }
}
