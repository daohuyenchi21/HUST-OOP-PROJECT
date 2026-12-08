package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.smartexam.dao.AttemptDao;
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
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tạo đề theo môn: chọn môn trước, chủ đề trống là lấy hết chủ đề của môn, tag là các tag câu phải có đủ. */
class ExamCourseFilterTest {
    @TempDir Path tempDir;

    private record Env(ExamService exams, ExamDao examDao, QuestionService questions, long oopCourse, long netCourse,
                       List<Topic> oopTopics, List<Topic> netTopics, long adminId) {}

    private static JsonObject question(String id, String topic, String course, int difficulty, String type, String... tags) {
        JsonObject q = new JsonObject();
        q.addProperty("id", id); q.addProperty("type", type); q.addProperty("course", course); q.addProperty("topic", topic);
        q.addProperty("difficulty", difficulty); q.addProperty("content", "Câu " + id); q.addProperty("solution", "Giải " + id);
        JsonArray tagArray = new JsonArray();
        for (String tag : tags) tagArray.add(tag);
        q.add("tags", tagArray);
        if (type.equals("MCQ")) {
            JsonArray options = new JsonArray();
            for (String text : List.of("a " + id, "b " + id, "c " + id, "d " + id)) options.add(text);
            q.add("options", options);
            q.addProperty("answer", 1);
        } else {
            JsonArray statements = new JsonArray();
            for (int i = 0; i < 4; i++) {
                JsonObject s = new JsonObject();
                s.addProperty("text", "mệnh đề " + i + " " + id); s.addProperty("answer", i % 2 == 0);
                statements.add(s);
            }
            q.add("statements", statements);
        }
        return q;
    }

    private Env env(Database database) {
        TagDao tags = new TagDao(database);
        TopicDao topics = new TopicDao(database);
        CourseDao courses = new CourseDao(database);
        QuestionDao questions = new QuestionDao(database, tags);
        ExamDao exams = new ExamDao(database, questions);
        long oop = courses.findByCode("IT3100").orElseThrow().id();
        long net = courses.create(new Course(0, "IT3080", "Mạng máy tính"));
        topics.create(new Topic(0, net, "NET-01-A", 1));
        topics.create(new Topic(0, net, "NET-02-B", 2));
        List<Topic> oopTopics = topics.findByCourse(oop), netTopics = topics.findByCourse(net);
        QuestionService service = new QuestionService(questions, topics, courses, tags, new ExtractorFactory());
        String oop1 = oopTopics.get(0).name(), oop2 = oopTopics.get(1).name();
        JsonArray all = new JsonArray();
        // OOP: 6 câu. NET: 7 câu, tag chồng nhau.
        for (int i = 0; i < 3; i++) all.add(question("oop-a" + i, oop1, "IT3100", 2, "MCQ", "midterm"));
        for (int i = 0; i < 3; i++) all.add(question("oop-b" + i, oop2, "IT3100", 5, "TF", "final"));
        for (int i = 0; i < 2; i++) all.add(question("net-a" + i, "NET-01-A", "IT3080", 2, "MCQ", "theory", "final"));
        for (int i = 0; i < 2; i++) all.add(question("net-b" + i, "NET-01-A", "IT3080", 3, "MCQ", "theory"));
        for (int i = 0; i < 3; i++) all.add(question("net-c" + i, "NET-02-B", "IT3080", 7, "TF", "theory", "final", "calc"));
        JsonObject root = new JsonObject();
        root.addProperty("schema", 2);
        root.add("questions", all);
        QuestionService.ImportReport report = service.importContent("m.json", root.toString());
        assertEquals(0, report.errors().size(), report.errors().toString());
        report.ids().forEach(service::approve);
        ExamService examService = new ExamService(exams, topics, new RandomExamGenerator(questions), new TopicExamGenerator(questions),
            new WeaknessExamGenerator(questions, new AttemptDao(database)), new BalancedExamGenerator(questions));
        long adminId = new UserDao(database).findByUsername("admin").orElseThrow().getId();
        return new Env(examService, exams, service, oop, net, oopTopics, netTopics, adminId);
    }

    private static GenerationRequest request(int count, Long courseId, List<Long> topicIds, List<String> tags) {
        return new GenerationRequest(count, topicIds, tags, "MIXED", "RANDOM", 600, 1, 10, null, courseId);
    }

    private Set<String> contentsOf(Env env, long examId) {
        return env.exams().get(examId, env.adminId(), true).questions().stream().map(q -> (String) q.get("content")).collect(Collectors.toSet());
    }

    private void scenario(Database database) {
        Env env = env(database);
        List<Long> netTopicIds = env.netTopics().stream().map(Topic::id).toList();

        // Hai môn mà không chọn môn và không chọn chủ đề: phải báo, không tự trộn.
        IllegalArgumentException needCourse = assertThrows(IllegalArgumentException.class, () -> env.exams().generate(request(3, null, List.of(), List.of()), env.adminId()));
        assertTrue(needCourse.getMessage().contains("môn"), needCourse.getMessage());

        // Chọn môn, chủ đề trống: lấy hết chủ đề của môn đó, không lẫn môn kia.
        long netExam = env.exams().generate(request(7, env.netCourse(), List.of(), List.of()), env.adminId());
        Set<String> netContents = contentsOf(env, netExam);
        assertEquals(7, netContents.size());
        assertTrue(netContents.stream().allMatch(c -> c.startsWith("Câu net-")), netContents.toString());

        // Chủ đề của môn khác bị từ chối; chủ đề lẫn hai môn cũng vậy.
        assertThrows(IllegalArgumentException.class, () -> env.exams().generate(request(2, env.netCourse(), List.of(env.oopTopics().get(0).id()), List.of()), env.adminId()));
        assertThrows(IllegalArgumentException.class, () -> env.exams().generate(request(2, null,
            List.of(env.oopTopics().get(0).id(), netTopicIds.get(0)), List.of()), env.adminId()));
        // Không ghi môn nhưng chủ đề cùng một môn: suy ra môn.
        long inferred = env.exams().generate(request(3, null, List.of(netTopicIds.get(1)), List.of()), env.adminId());
        assertTrue(contentsOf(env, inferred).stream().allMatch(c -> c.startsWith("Câu net-c")));
        assertThrows(IllegalArgumentException.class, () -> env.exams().generate(request(1, 999_999L, List.of(), List.of()), env.adminId()));

        // Tag: câu phải có đủ mọi tag đã chọn. "theory" có 7 câu; "theory"+"final" có 5 (net-a, net-c); +"calc" có 3.
        assertEquals(7, env.exams().get(env.exams().generate(request(7, env.netCourse(), List.of(), List.of("theory")), env.adminId()), env.adminId(), true).questions().size());
        long both = env.exams().generate(request(5, env.netCourse(), List.of(), List.of("theory", "final")), env.adminId());
        assertEquals(Set.of("Câu net-a0", "Câu net-a1", "Câu net-c0", "Câu net-c1", "Câu net-c2"), contentsOf(env, both));
        assertThrows(IllegalArgumentException.class, () -> env.exams().generate(request(4, env.netCourse(), List.of(), List.of("theory", "final", "calc")), env.adminId()));
        // Tag chỉ có ở môn khác không cho ra câu nào.
        assertThrows(IllegalArgumentException.class, () -> env.exams().generate(request(1, env.netCourse(), List.of(), List.of("midterm")), env.adminId()));

        // Thống kê cho giao diện.
        Map<String, Object> all = env.questions().availability(env.netCourse(), List.of(), List.of(), 1, 10);
        assertEquals(7, all.get("total"));
        assertEquals(4L, all.get("mcq"));
        assertEquals(4L, all.get("easy"));      // net-a (2) x2, net-b (3) x2
        assertEquals(0L, all.get("medium"));
        assertEquals(3L, all.get("hard"));      // net-c (7)
        Map<String, Long> tagCounts = tagCounts(all);
        assertEquals(Map.of("theory", 7L, "final", 5L, "calc", 3L), tagCounts);

        Map<String, Object> picked = env.questions().availability(env.netCourse(), List.of(), List.of("final"), 1, 10);
        assertEquals(5, picked.get("total"));
        assertEquals(Map.of("theory", 5L, "final", 5L, "calc", 3L), tagCounts(picked));   // "theory" còn 5 nếu chọn thêm
        Map<String, Object> oneTopic = env.questions().availability(env.netCourse(), List.of(netTopicIds.get(1)), List.of(), 1, 10);
        assertEquals(3, oneTopic.get("total"));
        assertEquals(Map.of("theory", 3L, "final", 3L, "calc", 3L), tagCounts(oneTopic));
        Map<String, Object> hardOnly = env.questions().availability(env.netCourse(), List.of(), List.of(), 6, 10);
        assertEquals(3, hardOnly.get("total"));
        @SuppressWarnings("unchecked") List<Map<String, Object>> topicRows = (List<Map<String, Object>>) picked.get("topics");
        assertEquals(List.of(2L, 3L), topicRows.stream().map(row -> row.get("count")).toList());   // chủ đề theo tag "final"
        assertThrows(IllegalArgumentException.class, () -> env.questions().availability(env.netCourse(), List.of(env.oopTopics().get(0).id()), List.of(), 1, 10));
        // Môn kia không bị lẫn.
        assertEquals(6, env.questions().availability(env.oopCourse(), List.of(), List.of(), 1, 10).get("total"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Long> tagCounts(Map<String, Object> availability) {
        return ((List<Map<String, Object>>) availability.get("tags")).stream()
            .collect(Collectors.toMap(row -> (String) row.get("name"), row -> (Long) row.get("count")));
    }

    @Test void onSqlite() {
        try (Database database = new Database(tempDir.resolve("course.db").toString())) { scenario(database); }
    }

    @Test void onPostgres() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.builder().start()) {
            try (Database database = new Database(postgres.getJdbcUrl("postgres", "postgres"))) { scenario(database); }
        }
    }
}
