package com.smartexam.tools;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.Course;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;
import com.smartexam.service.BlueprintExamSelector;
import com.smartexam.service.ExtractorFactory;
import com.smartexam.service.QuestionService;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Nhập ngân hàng và tạo hàng loạt đề cuối kỳ từ các câu đã duyệt của một môn.
 *
 * <pre>
 * make_exams [--db đường-dẫn|DATABASE_URL] [--course IT3100] [--import file.json]... [--approve-imported]
 *            [--exams 10] [--count 30] [--minutes 45] [--prefix "Cuối kỳ OOP · Đề"] [--seed 20261203]
 * </pre>
 *
 * Chạy lại an toàn: đề đã có cùng tiêu đề thì bỏ qua.
 */
public final class MakeExams {
    private MakeExams() {}

    public static void main(String[] args) throws Exception {
        System.exit(run(args, new PrintStream(System.out, true, StandardCharsets.UTF_8)));
    }

    static int run(String[] args, PrintStream out) throws Exception {
        String db = System.getenv("DATABASE_URL") != null ? System.getenv("DATABASE_URL") : System.getenv().getOrDefault("SMARTEXAM_DB", "smartexam.db");
        String courseCode = "IT3100", prefix = "Cuối kỳ OOP · Đề";
        int exams = 10, count = 30, minutes = 45;
        long seed = 20261203L;
        boolean approveImported = false;
        List<Path> imports = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--db" -> db = args[++i];
                case "--course" -> courseCode = args[++i];
                case "--import" -> imports.add(Path.of(args[++i]));
                case "--approve-imported" -> approveImported = true;
                case "--exams" -> exams = Integer.parseInt(args[++i]);
                case "--count" -> count = Integer.parseInt(args[++i]);
                case "--minutes" -> minutes = Integer.parseInt(args[++i]);
                case "--prefix" -> prefix = args[++i];
                case "--seed" -> seed = Long.parseLong(args[++i]);
                default -> { out.println("Tham số không hợp lệ: " + args[i]); return 2; }
            }
        }
        String problem = Database.weakAdminPasswordProblem(db);
        if (problem != null) { out.println(problem); return 2; }
        try (Database database = new Database(db)) {
            TagDao tags = new TagDao(database);
            TopicDao topics = new TopicDao(database);
            CourseDao courses = new CourseDao(database);
            QuestionDao questions = new QuestionDao(database, tags);
            ExamDao examDao = new ExamDao(database, questions);
            QuestionService service = new QuestionService(questions, topics, courses, tags, new ExtractorFactory());
            long adminId = new UserDao(database).findByUsername("admin").orElseThrow().getId();

            for (Path file : imports) {
                QuestionService.ImportReport report = service.importContent(file.getFileName().toString(), Files.readString(file));
                out.printf("Nhập %s: +%d mới, %d cập nhật, %d bỏ qua, %d lỗi%n", file, report.imported(), report.updated(), report.skipped(), report.errors().size());
                report.errors().forEach(e -> out.println("  lỗi " + e.code() + ": " + e.reason()));
                if (!report.errors().isEmpty()) return 1;
                if (approveImported) report.ids().forEach(service::approve);
            }

            final String code = courseCode;
            Course course = courses.findByCode(code).orElseThrow(() -> new IllegalArgumentException("Không có môn " + code));
            List<Topic> courseTopics = topics.findByCourse(course.id());
            List<Long> topicIds = courseTopics.stream().map(Topic::id).toList();
            Map<Long, String> topicName = courseTopics.stream().collect(Collectors.toMap(Topic::id, Topic::name));
            List<Question> pool = new ArrayList<>(questions.approvedCandidates(topicIds, List.of(), "MCQ"));
            pool.addAll(questions.approvedCandidates(topicIds, List.of(), "TF"));
            out.printf("Môn %s: %d câu đã duyệt (%d MCQ, %d TF)%n", courseCode, pool.size(),
                pool.stream().filter(q -> q.getQtype().equals("MCQ")).count(), pool.stream().filter(q -> q.getQtype().equals("TF")).count());

            Set<String> existing = examDao.findPublished(adminId).stream().map(s -> s.exam().title()).collect(Collectors.toSet());
            BlueprintExamSelector selector = new BlueprintExamSelector(seed);
            List<Set<Long>> made = new ArrayList<>();
            for (int n = 1; n <= exams; n++) {
                String title = String.format("%s %02d", prefix, n);
                List<Question> chosen = selector.next(pool, count, 0.65);
                if (existing.contains(title)) { out.println(title + ": đã có, bỏ qua"); continue; }
                long id = examDao.create(title, "FINAL", minutes * 60, adminId, chosen);
                made.add(chosen.stream().map(Question::getId).collect(Collectors.toSet()));
                Map<String, Long> byTopic = chosen.stream().collect(Collectors.groupingBy(q -> topicName.get(q.getTopicId()).replaceFirst("^OOP-", ""), TreeMap::new, Collectors.counting()));
                Map<String, Long> byDiff = new java.util.LinkedHashMap<>();
                for (int band = 0; band < 3; band++) { final int b = band; byDiff.put(BlueprintExamSelector.BAND_NAMES[band], chosen.stream().filter(q -> BlueprintExamSelector.band(q.getDifficulty()) == b).count()); }
                out.printf("%s (id %d): %d câu = %d MCQ + %d TF | độ khó %s | topic %s%n", title, id, chosen.size(),
                    chosen.stream().filter(q -> q.getQtype().equals("MCQ")).count(), chosen.stream().filter(q -> q.getQtype().equals("TF")).count(), byDiff, byTopic);
            }
            report(out, made, pool);
        }
        return 0;
    }

    private static void report(PrintStream out, List<Set<Long>> made, List<Question> pool) {
        if (made.size() < 2) return;
        int max = 0; double sum = 0; int pairs = 0;
        for (int i = 0; i < made.size(); i++) for (int j = i + 1; j < made.size(); j++) {
            Set<Long> common = new HashSet<>(made.get(i)); common.retainAll(made.get(j));
            max = Math.max(max, common.size()); sum += common.size(); pairs++;
        }
        Map<Integer, Long> uses = new TreeMap<>();
        Map<Long, Integer> perQuestion = new LinkedHashMap<>();
        made.forEach(set -> set.forEach(q -> perQuestion.merge(q, 1, Integer::sum)));
        long unused = pool.stream().filter(q -> !perQuestion.containsKey(q.getId())).count();
        perQuestion.values().forEach(v -> uses.merge(v, 1L, Long::sum));
        out.printf("Trùng giữa các đề: tối đa %d câu/cặp, trung bình %.1f. Số câu theo lần dùng: %s, chưa dùng: %d%n", max, sum / pairs, uses, unused);
    }
}
