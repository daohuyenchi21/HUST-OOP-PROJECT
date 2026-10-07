package com.smartexam.dao;

import com.smartexam.util.Password;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database implements AutoCloseable {
    @FunctionalInterface
    public interface SqlWork<T> { T run(Connection connection) throws SQLException; }

    private final Connection connection;

    public Database(String path) {
        try {
            connection = DriverManager.getConnection("jdbc:sqlite:" + path);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA busy_timeout = 5000");
            }
            initialize();
            seed();
        } catch (SQLException | IOException exception) {
            throw new IllegalStateException("Không thể khởi tạo SQLite", exception);
        }
    }

    public synchronized <T> T use(SqlWork<T> work) {
        try {
            return work.run(connection);
        } catch (SQLException exception) {
            throw new IllegalStateException("Lỗi truy cập cơ sở dữ liệu", exception);
        }
    }

    public synchronized <T> T transaction(SqlWork<T> work) {
        try {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Giao dịch SQLite thất bại", exception);
        }
    }

    private void initialize() throws IOException, SQLException {
        try (InputStream stream = Database.class.getResourceAsStream("/schema.sql")) {
            if (stream == null) throw new IOException("Thiếu schema.sql");
            String schema = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            try (Statement statement = connection.createStatement()) {
                for (String sql : schema.split(";")) {
                    if (!sql.isBlank()) statement.execute(sql);
                }
            }
        }
    }

    private void seed() throws SQLException {
        if (count("users") == 0) {
            String password = System.getenv().getOrDefault("SMARTEXAM_ADMIN_PASSWORD", "admin123");
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users(username, password_hash, role) VALUES(?, ?, 'ADMIN')")) {
                statement.setString(1, "admin");
                statement.setString(2, Password.hash(password));
                statement.executeUpdate();
            }
        }
        if (count("courses") == 0) {
            long courseId;
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO courses(name) VALUES(?)", Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, "IT3100 – OOP (HUST)");
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) { keys.next(); courseId = keys.getLong(1); }
            }
            String[] topics = {
                "OOP-01-TongQuan", "OOP-02-JavaUML", "OOP-03-TruuTuongDongGoi",
                "OOP-04-KhoiTaoDT", "OOP-05-XayDungLop", "OOP-06-KetTapKeThua",
                "OOP-07-KyThuatKeThua", "OOP-08-DaHinh", "OOP-09-Generic",
                "OOP-10-Exception", "OOP-11-JavaFX", "OOP-12-ClassDiagram"
            };
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO topics(course_id, name, order_index) VALUES(?, ?, ?)")) {
                for (int i = 0; i < topics.length; i++) {
                    statement.setLong(1, courseId);
                    statement.setString(2, topics[i]);
                    statement.setInt(3, i + 1);
                    statement.addBatch();
                }
                statement.executeBatch();
            }
        }
        if (count("tags") == 0) {
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO tags(name, type) VALUES(?, ?)")) {
                String[][] tags = {{"midterm", "EXAM"}, {"final", "EXAM"},
                    {"ly-thuyet", "SKILL"}, {"code-tracing", "SKILL"}, {"code-writing", "SKILL"}};
                for (String[] tag : tags) {
                    statement.setString(1, tag[0]);
                    statement.setString(2, tag[1]);
                    statement.addBatch();
                }
                statement.executeBatch();
            }
        }
    }

    private long count(String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return result.getLong(1);
        }
    }

    @Override
    public synchronized void close() {
        try { connection.close(); } catch (SQLException ignored) { }
    }
}
