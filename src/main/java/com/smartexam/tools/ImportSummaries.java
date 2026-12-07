package com.smartexam.tools;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.Course;
import com.smartexam.model.Topic;
import com.smartexam.service.CourseService;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Nạp file markdown tóm tắt lý thuyết vào các chương của một môn. Tên file (bỏ đuôi .md) phải trùng tên chủ đề,
 * ví dụ {@code OOP-08-DaHinh.md} nạp vào chủ đề {@code OOP-08-DaHinh}. Ghi đè tóm tắt cũ của chương đó.
 *
 * <pre>
 * import_summaries [--db đường-dẫn|DATABASE_URL] [--course IT3100] [--check] đường-dẫn...
 * </pre>
 *
 * Đường dẫn là file .md hoặc thư mục chứa các file .md. {@code --check} chỉ kiểm tra, không ghi DB.
 */
public final class ImportSummaries {
    private ImportSummaries() {}

    public static void main(String[] args) throws Exception {
        System.exit(run(args, new PrintStream(System.out, true, StandardCharsets.UTF_8)));
    }

    static int run(String[] args, PrintStream out) throws Exception {
        String db = System.getenv("DATABASE_URL") != null ? System.getenv("DATABASE_URL") : System.getenv().getOrDefault("SMARTEXAM_DB", "smartexam.db");
        String courseCode = "IT3100";
        boolean check = false;
        List<Path> inputs = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--db" -> db = args[++i];
                case "--course" -> courseCode = args[++i];
                case "--check" -> check = true;
                default -> inputs.add(Path.of(args[i]));
            }
        }
        if (inputs.isEmpty()) { out.println("Thiếu đường dẫn file hoặc thư mục .md"); return 2; }
        List<Path> files = new ArrayList<>();
        for (Path input : inputs) {
            if (Files.isDirectory(input)) {
                try (Stream<Path> list = Files.list(input)) { list.filter(p -> p.toString().endsWith(".md")).sorted().forEach(files::add); }
            } else files.add(input);
        }
        String problem = Database.weakAdminPasswordProblem(db);
        if (problem != null) { out.println(problem); return 2; }
        try (Database database = new Database(db)) {
            TopicDao topics = new TopicDao(database);
            CourseService service = new CourseService(new CourseDao(database), topics);
            final String code = courseCode;
            Course course = new CourseDao(database).findByCode(code).orElseThrow(() -> new IllegalArgumentException("Không có môn " + code));
            List<Topic> courseTopics = topics.findByCourse(course.id());
            int bad = 0, done = 0;
            for (Path file : files) {
                String fileName = file.getFileName().toString();
                if (!fileName.endsWith(".md")) { out.println("  lỗi " + fileName + ": chỉ nhận file .md"); bad++; continue; }
                String name = fileName.substring(0, fileName.length() - ".md".length());
                Topic topic = courseTopics.stream().filter(t -> t.name().equals(name)).findFirst().orElse(null);
                if (topic == null) { out.println("  lỗi " + file.getFileName() + ": môn " + code + " không có chủ đề tên " + name); bad++; continue; }
                String markdown = Files.readString(file, StandardCharsets.UTF_8);
                try {
                    if (!check) service.setSummary(topic.id(), markdown);
                    out.printf("  %s %s (%d ký tự)%s%n", check ? "ok " : "đã nạp", name, markdown.length(), topic.hasSummary() && !check ? ", ghi đè bản cũ" : "");
                    done++;
                } catch (IllegalArgumentException e) { out.println("  lỗi " + file.getFileName() + ": " + e.getMessage()); bad++; }
            }
            out.printf("%s: %d file hợp lệ, %d lỗi%n", check ? "Kiểm tra" : "Nạp xong", done, bad);
            return bad == 0 ? 0 : 1;
        }
    }
}
