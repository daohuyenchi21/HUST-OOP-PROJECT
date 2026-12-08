package com.smartexam.dao;

import com.smartexam.util.Password;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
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

    private final boolean postgres;
    private final Connection connection;
    private final HikariDataSource pool;
    private final ThreadLocal<Connection> active = new ThreadLocal<>();

    public static boolean isPostgres(String target) {
        return target.startsWith("postgres://") || target.startsWith("postgresql://") || target.startsWith("jdbc:postgresql:");
    }

    /** Neon/Render cấp chuỗi dạng postgresql://user:pass@host/db?sslmode=require; JDBC cần tách user/pass ra riêng. */
    static HikariConfig hikariConfig(String target) {
        HikariConfig config = new HikariConfig();
        if (target.startsWith("jdbc:postgresql:")) {
            config.setJdbcUrl(target);
        } else {
            URI uri = URI.create(target);
            if (uri.getHost() == null) throw new IllegalArgumentException("DATABASE_URL không hợp lệ");
            String info = uri.getRawUserInfo();
            if (info != null) {
                String[] pair = info.split(":", 2);
                config.setUsername(URLDecoder.decode(pair[0], StandardCharsets.UTF_8));
                if (pair.length == 2) config.setPassword(URLDecoder.decode(pair[1], StandardCharsets.UTF_8));
            }
            StringBuilder query = new StringBuilder();
            if (uri.getRawQuery() != null) {
                for (String part : uri.getRawQuery().split("&")) {
                    if (part.isEmpty() || part.startsWith("channel_binding=")) continue; // pgjdbc không nhận tham số này
                    query.append(query.length() == 0 ? '?' : '&').append(part);
                }
            }
            config.setJdbcUrl("jdbc:postgresql://" + uri.getHost() + ":" + (uri.getPort() < 0 ? 5432 : uri.getPort())
                + (uri.getRawPath() == null ? "" : uri.getRawPath()) + query);
        }
        config.setMaximumPoolSize(Integer.parseInt(System.getenv().getOrDefault("SMARTEXAM_DB_POOL", "5")));
        config.setConnectionTimeout(30_000);      // Neon thức dậy từ scale-to-zero mất vài giây
        config.setInitializationFailTimeout(60_000);
        config.setMaxLifetime(300_000);
        config.setPoolName("smartexam");
        return config;
    }

    public Database(String target) {
        postgres = isPostgres(target);
        try {
            if (postgres) {
                pool = new HikariDataSource(hikariConfig(target));
                connection = null;
            } else {
                pool = null;
                connection = DriverManager.getConnection("jdbc:sqlite:" + target);
                try (Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA foreign_keys = ON");
                    statement.execute("PRAGMA busy_timeout = 5000");
                }
            }
            initialize();
            if (postgres) { widenDifficultyCheckPostgres(); addExamCopyColumnsPostgres(); } else migrate();
            ExamCopyMigration.run(this);
            ExamCourseBackfill.run(this);
            seed();
        } catch (SQLException | IOException exception) {
            throw new IllegalStateException("Không thể khởi tạo cơ sở dữ liệu", exception);
        }
    }

    public boolean isPostgres() { return postgres; }

    /** Trả về thông báo lỗi nếu chạy Postgres (production) mà mật khẩu admin seed còn yếu/mặc định; null nếu ổn. */
    public static String weakAdminPasswordProblem(String target) {
        if (!isPostgres(target)) return null;
        String admin = System.getenv("SMARTEXAM_ADMIN_PASSWORD");
        if (admin == null || admin.length() < 8 || admin.equals("admin123")) return "Khi dùng Postgres phải đặt SMARTEXAM_ADMIN_PASSWORD (>= 8 ký tự, khác admin123).";
        return null;
    }

    public <T> T use(SqlWork<T> work) {
        if (!postgres) {
            synchronized (this) { return run(work, connection); }
        }
        Connection current = active.get();
        if (current != null) return run(work, current);
        try (Connection c = pool.getConnection()) {
            return run(work, c);
        } catch (SQLException exception) {
            throw new IllegalStateException("Lỗi truy cập cơ sở dữ liệu", exception);
        }
    }

    public <T> T transaction(SqlWork<T> work) {
        if (!postgres) {
            synchronized (this) { return transactionOn(work, connection, false); }
        }
        Connection current = active.get();
        if (current != null) return run(work, current);
        try (Connection c = pool.getConnection()) {
            active.set(c);
            try { return transactionOn(work, c, true); } finally { active.remove(); }
        } catch (SQLException exception) {
            throw new IllegalStateException("Lỗi truy cập cơ sở dữ liệu", exception);
        }
    }

    private static <T> T run(SqlWork<T> work, Connection c) {
        try {
            return work.run(c);
        } catch (SQLException exception) {
            throw new IllegalStateException("Lỗi truy cập cơ sở dữ liệu", exception);
        }
    }

    private static <T> T transactionOn(SqlWork<T> work, Connection c, boolean restoreAutoCommit) {
        try {
            boolean autoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                c.rollback();
                throw exception;
            } finally {
                c.setAutoCommit(autoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Giao dịch cơ sở dữ liệu thất bại", exception);
        }
    }

    private void initialize() throws IOException, SQLException {
        try (InputStream stream = Database.class.getResourceAsStream(postgres ? "/schema-postgres.sql" : "/schema.sql")) {
            if (stream == null) throw new IOException("Thiếu file schema");
            String schema = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            executeScript(schema);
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
        if (!hasColumn("attempts", "status")) execute("ALTER TABLE attempts ADD COLUMN status TEXT NOT NULL DEFAULT 'SUBMITTED'");
        if (!hasColumn("attempts", "expires_at")) execute("ALTER TABLE attempts ADD COLUMN expires_at TEXT");
        widenDifficultyCheckSqlite();
        addExamCopyColumnsSqlite();
        execute("PRAGMA user_version = 6");
    }

    /** Mô hình bản sao: câu hỏi thuộc đề (exam_id), nhớ câu nguồn (source_question_id) và điểm tối đa của từng lượt thi. */
    private void addExamCopyColumnsSqlite() throws SQLException {
        if (!hasColumn("questions", "exam_id")) execute("ALTER TABLE questions ADD COLUMN exam_id INTEGER REFERENCES exams(id) ON DELETE CASCADE");
        if (!hasColumn("questions", "source_question_id")) execute("ALTER TABLE questions ADD COLUMN source_question_id INTEGER REFERENCES questions(id) ON DELETE SET NULL");
        if (!hasColumn("attempts", "max_score")) execute("ALTER TABLE attempts ADD COLUMN max_score REAL NOT NULL DEFAULT 0");
        if (!hasColumn("attempts", "kind")) execute("ALTER TABLE attempts ADD COLUMN kind TEXT NOT NULL DEFAULT 'EXAM'");
        if (!hasColumn("topics", "summary")) execute("ALTER TABLE topics ADD COLUMN summary TEXT");
        if (!hasColumn("exams", "course_id")) execute("ALTER TABLE exams ADD COLUMN course_id INTEGER REFERENCES courses(id) ON DELETE SET NULL");
        createCopyIndexes();
    }

    private void addExamCopyColumnsPostgres() throws SQLException {
        use(c -> {
            try (Statement statement = c.createStatement()) {
                statement.execute("ALTER TABLE questions ADD COLUMN IF NOT EXISTS exam_id BIGINT REFERENCES exams(id) ON DELETE CASCADE");
                statement.execute("ALTER TABLE questions ADD COLUMN IF NOT EXISTS source_question_id BIGINT REFERENCES questions(id) ON DELETE SET NULL");
                statement.execute("ALTER TABLE attempts ADD COLUMN IF NOT EXISTS max_score DOUBLE PRECISION NOT NULL DEFAULT 0");
                statement.execute("ALTER TABLE attempts ADD COLUMN IF NOT EXISTS kind TEXT NOT NULL DEFAULT 'EXAM'");
                statement.execute("ALTER TABLE topics ADD COLUMN IF NOT EXISTS summary TEXT");
                statement.execute("ALTER TABLE exams ADD COLUMN IF NOT EXISTS course_id BIGINT REFERENCES courses(id) ON DELETE SET NULL");
            }
            return null;
        });
        createCopyIndexes();
    }

    private void createCopyIndexes() throws SQLException {
        for (String sql : new String[]{
            "CREATE INDEX IF NOT EXISTS idx_questions_exam ON questions(exam_id)",
            "CREATE INDEX IF NOT EXISTS idx_questions_source ON questions(source_question_id)",
            "CREATE INDEX IF NOT EXISTS idx_exam_questions_question ON exam_questions(question_id)",
            "CREATE INDEX IF NOT EXISTS idx_answers_question ON answers(question_id)",
            "CREATE INDEX IF NOT EXISTS idx_attempts_exam ON attempts(exam_id)",
            "CREATE INDEX IF NOT EXISTS idx_state_question ON user_question_state(question_id)",
            "CREATE INDEX IF NOT EXISTS idx_exams_course ON exams(course_id)"}) {
            if (postgres) use(c -> { try (Statement statement = c.createStatement()) { statement.execute(sql); } return null; });
            else execute(sql);
        }
    }

    /** DB cũ có CHECK(difficulty BETWEEN 1 AND 3); nới thành 1..10 (chỉ đổi ràng buộc CHECK, không đổi dữ liệu). */
    private void widenDifficultyCheckSqlite() throws SQLException {
        String sql = null;
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name='questions'")) {
            if (result.next()) sql = result.getString(1);
        }
        if (sql == null || !sql.contains("difficulty BETWEEN 1 AND 3")) return;
        int version;
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery("PRAGMA schema_version")) {
            result.next();
            version = result.getInt(1);
        }
        execute("PRAGMA writable_schema = ON");
        try (PreparedStatement update = connection.prepareStatement("UPDATE sqlite_master SET sql=? WHERE type='table' AND name='questions'")) {
            update.setString(1, sql.replace("difficulty BETWEEN 1 AND 3", "difficulty BETWEEN 1 AND 10"));
            update.executeUpdate();
        }
        execute("PRAGMA schema_version = " + (version + 1));
        execute("PRAGMA writable_schema = OFF");
    }

    /** Neon/Postgres: ràng buộc cũ difficulty <= 3 được thay bằng 1..10 (chạy lại an toàn). */
    private void widenDifficultyCheckPostgres() throws SQLException {
        use(c -> {
            java.util.List<String> stale = new java.util.ArrayList<>();
            try (Statement statement = c.createStatement();
                 ResultSet result = statement.executeQuery("SELECT conname, pg_get_constraintdef(oid) AS def FROM pg_constraint WHERE conrelid='questions'::regclass AND contype='c'")) {
                while (result.next()) {
                    String definition = result.getString("def");
                    if (definition.contains("difficulty") && definition.contains("<= 3")) stale.add(result.getString("conname"));
                }
            }
            if (stale.isEmpty()) return null;
            try (Statement statement = c.createStatement()) {
                for (String name : stale) statement.execute("ALTER TABLE questions DROP CONSTRAINT \"" + name + "\"");
                statement.execute("ALTER TABLE questions ADD CONSTRAINT questions_difficulty_check CHECK(difficulty BETWEEN 1 AND 10)");
            }
            return null;
        });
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

    private void executeScript(String script) throws SQLException {
        for (String sql : script.split(";")) {
            if (sql.isBlank()) continue;
            if (postgres) use(c -> { try (Statement statement = c.createStatement()) { statement.execute(sql); } return null; });
            else execute(sql);
        }
    }

    private void seed() { use(c -> { seed(c); return null; }); }

    private void seed(Connection connection) throws SQLException {
        if (count(connection, "users") == 0) {
            String password = System.getenv().getOrDefault("SMARTEXAM_ADMIN_PASSWORD", "admin123");
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users(username, password_hash, role) VALUES(?, ?, 'ADMIN')")) {
                statement.setString(1, "admin");
                statement.setString(2, Password.hash(password));
                statement.executeUpdate();
            }
        }
        if (count(connection, "courses") == 0) {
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
        if (count(connection, "tags") == 0) {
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

    private long count(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            result.next();
            return result.getLong(1);
        }
    }

    @Override
    public synchronized void close() {
        if (pool != null) { pool.close(); return; }
        try { connection.close(); } catch (SQLException ignored) { }
    }
}
