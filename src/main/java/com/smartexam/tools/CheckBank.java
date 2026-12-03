package com.smartexam.tools;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.Course;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;
import com.smartexam.service.BlueprintExamSelector;
import com.smartexam.service.ExtractionResult.ImportError;
import com.smartexam.service.ExtractorFactory;
import com.smartexam.service.JsonBankWriter;
import com.smartexam.service.QuestionDraft;
import com.smartexam.service.QuestionService;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Kiểm tra ngân hàng câu hỏi bằng một lệnh, chạy đúng quy trình nhập của ứng dụng nhưng trên bản sao DB
 * (hoặc DB tạm trong RAM), nên không bao giờ làm đổi dữ liệu thật.
 *
 * <pre>
 * check_bank [--db smartexam.db] [--min 5] [--strict] [--to-json out.json] &lt;file|thư mục&gt;...
 * </pre>
 *
 * Thoát với mã 1 nếu có lỗi (hoặc có cảnh báo khi dùng {@code --strict}).
 */
public final class CheckBank {
    private CheckBank() {}

    public static void main(String[] args) throws Exception {
        System.exit(run(args, new PrintStream(System.out, true, StandardCharsets.UTF_8)));
    }

    static int run(String[] args, PrintStream out) throws IOException {
        String dbPath = null;
        String jsonOut = null;
        int minimum = 5;
        boolean strict = false;
        List<Path> inputs = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--db" -> dbPath = args[++i];
                case "--min" -> minimum = Integer.parseInt(args[++i]);
                case "--to-json" -> jsonOut = args[++i];
                case "--strict" -> strict = true;
                case "-h", "--help" -> { usage(out); return 0; }
                default -> inputs.add(Path.of(args[i]));
            }
        }
        if (inputs.isEmpty()) { usage(out); return 2; }
        List<Path> files = collect(inputs);
        if (files.isEmpty()) { out.println("Không tìm thấy file .txt/.json nào."); return 2; }

        Path tempDb = null;
        String databasePath = ":memory:";
        if (dbPath != null) {
            tempDb = Files.createTempFile("check-bank-", ".db");
            Files.copy(Path.of(dbPath), tempDb, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            databasePath = tempDb.toString();
        }
        int errors = 0;
        int warnings = 0;
        int created = 0, updated = 0, skipped = 0;
        List<QuestionDraft> accepted = new ArrayList<>();
        try (Database database = new Database(databasePath)) {
            TagDao tags = new TagDao(database);
            TopicDao topics = new TopicDao(database);
            CourseDao courses = new CourseDao(database);
            QuestionDao questions = new QuestionDao(database, tags);
            ExtractorFactory extractors = new ExtractorFactory();
            QuestionService service = new QuestionService(questions, topics, courses, tags, extractors);

            for (Path file : files) {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                String name = file.getFileName().toString();
                QuestionService.ImportReport report = service.importContent(name, content);
                created += report.imported(); updated += report.updated(); skipped += report.skipped();
                out.printf("%s: +%d mới, %d cập nhật, %d bỏ qua, %d lỗi, %d cảnh báo%n",
                    file, report.imported(), report.updated(), report.skipped(), report.errors().size(), report.warnings().size());
                for (ImportError error : report.errors()) out.println("  " + format(file, "ERROR", error));
                for (ImportError warning : report.warnings()) out.println("  " + format(file, "warn ", warning));
                errors += report.errors().size();
                warnings += report.warnings().size();
                if (jsonOut != null) accepted.addAll(extractors.forFilename(name).extract(content).questions());
            }
            warnings += printCoverage(out, courses, topics, questions, minimum, dbPath != null);
        } finally {
            if (tempDb != null) Files.deleteIfExists(tempDb);
        }
        if (jsonOut != null) {
            Files.writeString(Path.of(jsonOut), JsonBankWriter.write(accepted), StandardCharsets.UTF_8);
            out.println("Đã ghi " + accepted.size() + " câu hợp lệ vào " + jsonOut);
        }
        out.printf("%nTổng: %d file, +%d mới, %d cập nhật, %d bỏ qua, %d lỗi, %d cảnh báo%n",
            files.size(), created, updated, skipped, errors, warnings);
        boolean failed = errors > 0 || (strict && warnings > 0);
        out.println(failed ? "KẾT QUẢ: KHÔNG ĐẠT" : "KẾT QUẢ: ĐẠT");
        return failed ? 1 : 0;
    }

    private static int printCoverage(PrintStream out, CourseDao courses, TopicDao topics, QuestionDao questions,
                                     int minimum, boolean includesExisting) {
        out.println();
        out.println("Độ phủ " + (includesExisting ? "(gồm cả câu đã có trong DB)" : "(chỉ các file vừa kiểm tra)")
            + " - cảnh báo nếu topic dưới " + minimum + " câu:");
        out.printf("  %-34s %5s %5s %5s %5s %5s %5s%n", "topic", "tổng", "MCQ", "TF", "dễ", "vừa", "khó");
        int warnings = 0;
        for (Course course : courses.findAll()) {
            List<Topic> courseTopics = topics.findByCourse(course.id());
            boolean header = false;
            for (Topic topic : courseTopics) {
                List<Question> list = questions.search(topic.id(), null, null, null);
                if (!header) { out.println("  [" + course.code() + "]"); header = true; }
                long mcq = list.stream().filter(q -> q.getQtype().equals("MCQ")).count();
                long[] difficulty = new long[3];
                list.forEach(q -> difficulty[BlueprintExamSelector.band(q.getDifficulty())]++);
                boolean low = list.size() < minimum;
                out.printf("  %-34s %5d %5d %5d %5d %5d %5d%s%n", topic.name(), list.size(), mcq, list.size() - mcq,
                    difficulty[0], difficulty[1], difficulty[2], low ? "   <-- LOW_COVERAGE" : "");
                if (low) warnings++;
            }
        }
        return warnings;
    }

    private static String format(Path file, String level, ImportError issue) {
        String where = issue.line() > 0 ? file + ":" + issue.line() : file.toString();
        String block = issue.block() > 0 ? " (block " + issue.block() + ")" : "";
        return where + " " + level + " [" + issue.code() + "]" + block + " " + issue.reason();
    }

    private static List<Path> collect(List<Path> inputs) throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path input : inputs) {
            if (Files.isDirectory(input)) {
                try (Stream<Path> walk = Files.walk(input)) {
                    walk.filter(Files::isRegularFile).filter(CheckBank::isBankFile).sorted().forEach(files::add);
                }
            } else if (Files.isRegularFile(input)) {
                files.add(input);
            } else {
                throw new IOException("Không tìm thấy: " + input);
            }
        }
        return files;
    }

    private static boolean isBankFile(Path path) {
        String name = path.getFileName().toString().toLowerCase();
        return name.endsWith(".txt") || name.endsWith(".json");
    }

    private static void usage(PrintStream out) {
        out.println("Dùng: check_bank [--db smartexam.db] [--min N] [--strict] [--to-json out.json] <file|thư mục>...");
        out.println("  --db        kiểm tra trên bản sao của DB thật (môn, topic, tag, câu đã có); mặc định dùng DB tạm trong RAM");
        out.println("  --min N     cảnh báo topic có ít hơn N câu (mặc định 5)");
        out.println("  --strict    coi cảnh báo là lỗi (mã thoát 1)");
        out.println("  --to-json   ghi các câu hợp lệ ra JSON v2");
    }
}
