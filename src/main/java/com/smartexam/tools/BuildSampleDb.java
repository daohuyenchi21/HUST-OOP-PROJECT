package com.smartexam.tools;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.service.ExtractorFactory;
import com.smartexam.service.QuestionService;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Dựng lại CSDL mẫu {@code data/demo/smartexam.sample.db} theo Phần B của idea.md. Chạy lại nhiều lần vẫn an toàn.
 *
 * <ol>
 *   <li>Mở CSDL bằng {@link Database}: tự nâng schema lên phiên bản mới nhất (B3).</li>
 *   <li>Chạy {@code data/demo/cleanup.sql}: xoá đề rác, sửa đường dẫn học liệu (B4, B5).</li>
 *   <li>Gắn {@code external_id} cho câu OOP cũ theo trường {@code id} trong các file nguồn (B6).</li>
 *   <li>Nhập các file trong {@code data/banks/IT3100} và duyệt luôn (B6).</li>
 *   <li>{@code VACUUM} để thu nhỏ file.</li>
 * </ol>
 *
 * <pre>
 * BuildSampleDb [đường-dẫn-db]      (mặc định data/demo/smartexam.sample.db, chạy tại thư mục dự án)
 * </pre>
 */
public final class BuildSampleDb {
    public static final Path DEFAULT_DB = Path.of("data/demo/smartexam.sample.db");
    public static final Path CLEANUP_SQL = Path.of("data/demo/cleanup.sql");
    public static final List<Path> LINK_FILES = List.of(
        Path.of("data/samples/oop_midterm_20.json"), Path.of("data/samples/oop_source_bank_60.json"));
    public static final Path BANK_DIR = Path.of("data/banks/IT3100");
    private static final String OOP_TOPICS =
        "SELECT t.id FROM topics t JOIN courses c ON c.id = t.course_id WHERE c.code = 'IT3100'";

    /** Kết quả một lần dựng: số câu được gắn mã, số câu mới nhập, và số câu đã duyệt theo từng chương OOP. */
    public record Summary(int linked, int imported, int updated, Map<String, Integer> approvedByTopic,
                          int oopWithoutExternalId, List<String> problems) {}

    private BuildSampleDb() {}

    public static void main(String[] args) throws IOException {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        Path db = args.length > 0 ? Path.of(args[0]) : DEFAULT_DB;
        if (!Files.isRegularFile(db)) {
            out.println("Không tìm thấy " + db + ". Chạy tại thư mục dự án, hoặc truyền đường dẫn DB.");
            System.exit(2);
        }
        Summary summary = build(db, CLEANUP_SQL, LINK_FILES, BANK_DIR);
        out.println("Gắn external_id: " + summary.linked() + " câu");
        out.println("Nhập từ " + BANK_DIR + ": " + summary.imported() + " câu mới, " + summary.updated() + " câu cập nhật");
        out.println("Số câu đã duyệt theo chương OOP:");
        summary.approvedByTopic().forEach((topic, count) -> out.println("  " + topic + ": " + count));
        out.println("Câu OOP chưa có external_id: " + summary.oopWithoutExternalId());
        summary.problems().forEach(problem -> out.println("LỖI: " + problem));
        System.exit(summary.problems().isEmpty() ? 0 : 1);
    }

    public static Summary build(Path dbPath, Path cleanupSql, List<Path> linkFiles, Path bankDir) throws IOException {
        List<String> problems = new ArrayList<>();
        int imported = 0;
        int updated = 0;
        int linked;
        try (Database database = new Database(dbPath.toString())) {
            runScript(database, Files.readString(cleanupSql, StandardCharsets.UTF_8));
            linked = linkExternalIds(database, linkFiles, problems);

            TagDao tags = new TagDao(database);
            QuestionService questions = new QuestionService(new QuestionDao(database, tags), new TopicDao(database),
                new CourseDao(database), tags, new ExtractorFactory());
            for (Path file : bankFiles(bankDir)) {
                QuestionService.ImportReport report = questions.importContent(
                    file.getFileName().toString(), Files.readString(file, StandardCharsets.UTF_8));
                report.errors().forEach(error -> problems.add(file + " block " + error.block() + ": " + error.reason()));
                if (report.errors().isEmpty()) {
                    report.ids().forEach(questions::approve);
                    imported += report.imported();
                    updated += report.updated();
                }
            }
            database.use(connection -> {
                try (Statement statement = connection.createStatement()) { statement.execute("VACUUM"); }
                return null;
            });
            return new Summary(linked, imported, updated, approvedByTopic(database), countMissingIds(database), problems);
        }
    }

    /** Chạy file SQL: bỏ dòng chú thích {@code --}, tách câu lệnh theo dấu chấm phẩy, chạy trong một giao dịch. */
    static void runScript(Database database, String script) {
        StringBuilder sql = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.strip().startsWith("--")) sql.append(line).append('\n');
        }
        database.transaction(connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String command : sql.toString().split(";")) {
                    if (!command.isBlank()) statement.execute(command);
                }
            }
            return null;
        });
    }

    /** Câu OOP cũ chưa có mã: tìm theo đúng nội dung trong file nguồn rồi gắn mã {@code id} của file. */
    private static int linkExternalIds(Database database, List<Path> files, List<String> problems) throws IOException {
        int linked = 0;
        for (Path file : files) {
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement element : root.getAsJsonArray("questions")) {
                JsonObject question = element.getAsJsonObject();
                if (!question.has("id")) continue;
                String id = question.get("id").getAsString();
                String content = question.get("content").getAsString();
                int[] result = database.transaction(connection -> {
                    int already;
                    try (PreparedStatement check = connection.prepareStatement(
                        "SELECT COUNT(*) FROM questions WHERE external_id = ? AND topic_id IN (" + OOP_TOPICS + ")")) {
                        check.setString(1, id);
                        try (ResultSet rows = check.executeQuery()) { already = rows.getInt(1); }
                    }
                    if (already > 0) return new int[] {0, already};
                    try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE questions SET external_id = ? WHERE id = (SELECT id FROM questions "
                            + "WHERE external_id IS NULL AND content = ? AND topic_id IN (" + OOP_TOPICS + ") ORDER BY id LIMIT 1)")) {
                        update.setString(1, id);
                        update.setString(2, content);
                        return new int[] {update.executeUpdate(), 0};
                    }
                });
                if (result[0] == 0 && result[1] == 0) problems.add(file + ": không tìm thấy câu có nội dung khớp với ID " + id);
                linked += result[0];
            }
        }
        return linked;
    }

    private static List<Path> bankFiles(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(file -> {
                String name = file.getFileName().toString().toLowerCase();
                return name.endsWith(".json") || name.endsWith(".txt");
            }).sorted().toList();
        }
    }

    private static Map<String, Integer> approvedByTopic(Database database) {
        return database.use(connection -> {
            Map<String, Integer> counts = new LinkedHashMap<>();
            String sql = "SELECT t.name, COUNT(q.id) FROM topics t JOIN courses c ON c.id = t.course_id "
                + "LEFT JOIN questions q ON q.topic_id = t.id AND q.status = 'APPROVED' "
                + "WHERE c.code = 'IT3100' GROUP BY t.id ORDER BY t.order_index";
            try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
                while (rows.next()) counts.put(rows.getString(1), rows.getInt(2));
            }
            return counts;
        });
    }

    private static int countMissingIds(Database database) {
        return database.use(connection -> {
            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                     "SELECT COUNT(*) FROM questions WHERE external_id IS NULL AND topic_id IN (" + OOP_TOPICS + ")")) {
                return rows.getInt(1);
            }
        });
    }
}
