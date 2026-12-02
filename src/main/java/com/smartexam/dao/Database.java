package com.smartexam.dao;

import com.smartexam.util.Password;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
            migrate();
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

    /** Nâng cấp DB cũ lên schema hiện tại. Mỗi bước tự kiểm tra cấu trúc nên chạy lại nhiều lần vẫn an toàn. */
    private void migrate() throws SQLException {
        if (!hasColumn("courses", "code")) {
            execute("ALTER TABLE courses ADD COLUMN code TEXT");
        }
        backfillCourseCodes();
        if (!hasColumn("questions", "external_id")) execute("ALTER TABLE questions ADD COLUMN external_id TEXT");
        if (!hasColumn("questions", "source")) execute("ALTER TABLE questions ADD COLUMN source TEXT");
        if (!hasColumn("questions", "content_hash")) execute("ALTER TABLE questions ADD COLUMN content_hash TEXT");
        backfillContentHashes();
        if (topicNameIsGloballyUnique()) rebuildTopicsWithPerCourseUniqueness();
        execute("CREATE INDEX IF NOT EXISTS idx_questions_external ON questions(external_id)");
        execute("CREATE INDEX IF NOT EXISTS idx_questions_hash ON questions(content_hash)");
        // Hướng B: đề riêng cho từng sinh viên. NULL = đề chung.
        if (!hasColumn("exams", "target_student_id")) {
            execute("ALTER TABLE exams ADD COLUMN target_student_id INTEGER REFERENCES users(id)");
        }
        execute("CREATE INDEX IF NOT EXISTS idx_exams_target ON exams(target_student_id)");
        execute("PRAGMA user_version = 3");
    }

    private void backfillCourseCodes() throws SQLException {
        java.util.Set<String> used = new java.util.HashSet<>();
        java.util.List<long[]> missing = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT id, name, code FROM courses ORDER BY id")) {
            while (result.next()) {
                String code = result.getString("code");
                if (code == null || code.isBlank()) { missing.add(new long[]{result.getLong("id")}); names.add(result.getString("name")); }
                else used.add(code.toLowerCase(java.util.Locale.ROOT));
            }
        }
        for (int i = 0; i < missing.size(); i++) {
            long id = missing.get(i)[0];
            String code = com.smartexam.util.CourseCode.derive(names.get(i));
            if (code.isEmpty()) code = "C" + id;
            if (!used.add(code.toLowerCase(java.util.Locale.ROOT))) { code = code + "-" + id; used.add(code.toLowerCase(java.util.Locale.ROOT)); }
            try (PreparedStatement update = connection.prepareStatement("UPDATE courses SET code=? WHERE id=?")) {
                update.setString(1, code);
                update.setLong(2, id);
                update.executeUpdate();
            }
        }
    }

    private void backfillContentHashes() throws SQLException {
        java.util.Map<Long, String[]> rows = new java.util.LinkedHashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT id, qtype, content FROM questions WHERE content_hash IS NULL")) {
            while (result.next()) rows.put(result.getLong(1), new String[]{result.getString(2), result.getString(3)});
        }
        if (rows.isEmpty()) return;
        try (PreparedStatement options = connection.prepareStatement("SELECT text, is_correct FROM options WHERE question_id=? ORDER BY idx");
             PreparedStatement update = connection.prepareStatement("UPDATE questions SET content_hash=? WHERE id=?")) {
            for (var row : rows.entrySet()) {
                java.util.List<String> texts = new java.util.ArrayList<>();
                java.util.List<Boolean> flags = new java.util.ArrayList<>();
                options.setLong(1, row.getKey());
                try (ResultSet result = options.executeQuery()) {
                    while (result.next()) { texts.add(result.getString(1)); flags.add(result.getInt(2) == 1); }
                }
                update.setString(1, com.smartexam.util.QuestionFingerprint.identity(row.getValue()[0], row.getValue()[1], texts, flags));
                update.setLong(2, row.getKey());
                update.executeUpdate();
            }
        }
    }

    private boolean topicNameIsGloballyUnique() throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name='topics'")) {
            return result.next() && result.getString(1).matches("(?is).*\\bname\\s+TEXT\\s+NOT\\s+NULL\\s+UNIQUE.*");
        }
    }

    /** Quy trình đổi bảng của SQLite: tạo bảng mới, chép dữ liệu, xóa bảng cũ, đổi tên. Tắt khóa ngoại để không kích hoạt ON DELETE CASCADE. */
    private void rebuildTopicsWithPerCourseUniqueness() throws SQLException {
        execute("PRAGMA foreign_keys = OFF");
        try {
            connection.setAutoCommit(false);
            try {
                execute("CREATE TABLE topics_new (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "course_id INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE, "
                    + "name TEXT NOT NULL, order_index INTEGER NOT NULL DEFAULT 0, UNIQUE(course_id, name))");
                execute("INSERT INTO topics_new(id, course_id, name, order_index) SELECT id, course_id, name, order_index FROM topics");
                execute("DROP TABLE topics");
                execute("ALTER TABLE topics_new RENAME TO topics");
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } finally {
            execute("PRAGMA foreign_keys = ON");
        }
    }

    private boolean hasColumn(String table, String column) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (result.next()) if (column.equalsIgnoreCase(result.getString("name"))) return true;
            return false;
        }
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) { statement.execute(sql); }
    }

    private void seed() throws SQLException {
        if (count("users") == 0) {
            // DB hoàn toàn mới: tạo sẵn 2 tài khoản demo mà README hướng dẫn đăng nhập.
            insertUser("admin", System.getenv().getOrDefault("SMARTEXAM_ADMIN_PASSWORD", "admin123"), "ADMIN");
            insertUser("student", System.getenv().getOrDefault("SMARTEXAM_STUDENT_PASSWORD", "student123"), "STUDENT");
        }
        if (count("courses") == 0) {
            long courseId;
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO courses(name, code) VALUES(?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, "IT3100 – OOP (HUST)");
                statement.setString(2, "IT3100");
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

    private void insertUser(String username, String password, String role) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO users(username, password_hash, role) VALUES(?, ?, ?)")) {
            statement.setString(1, username);
            statement.setString(2, Password.hash(password));
            statement.setString(3, role);
            statement.executeUpdate();
        }
    }

    /**
     * Nếu chưa có file CSDL đang chạy thì chép từ CSDL mẫu (nếu có).
     * CSDL mẫu nằm trong git và không bao giờ bị app ghi vào; mỗi người chạy trên bản chép của mình.
     *
     * @return {@code true} nếu vừa chép từ file mẫu
     */
    public static boolean copySampleIfMissing(Path database, Path sample) throws IOException {
        if (Files.exists(database) || sample == null || !Files.isRegularFile(sample)) return false;
        Path parent = database.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.copy(sample, database);
        return true;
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
