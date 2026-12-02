package com.smartexam.service;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.Course;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Quy trình nhập đầu-cuối: ID/upsert, chống trùng, nhiều môn, dry-run, nâng cấp DB cũ. */
class BankImportTest {
    @TempDir Path tempDir;
    private Database database;
    private QuestionService service;
    private QuestionDao questions;
    private CourseDao courses;
    private TopicDao topics;

    private static final String TOPIC = "#SCHEMA: 2\n#TOPIC: OOP-01-TongQuan\n#TAGS: midterm\n";

    private static String mcq(String header, String stem, String solution) {
        return header + "\nQ: " + stem + "\nA. a\nB. b\nC. c\nD. d\nANS: B\nSOLUTION: " + solution + "\n---\n";
    }

    @BeforeEach void open() {
        database = new Database(tempDir.resolve("bank.db").toString());
        TagDao tags = new TagDao(database);
        topics = new TopicDao(database);
        courses = new CourseDao(database);
        questions = new QuestionDao(database, tags);
        service = new QuestionService(questions, topics, courses, tags, new ExtractorFactory());
    }

    @AfterEach void close() { database.close(); }

    private List<String> codes(List<ExtractionResult.ImportError> issues) {
        return issues.stream().map(ExtractionResult.ImportError::code).toList();
    }

    @Test void importingTheSameFileTwiceChangesNothing() throws Exception {
        String sample = Files.readString(Path.of("data/samples/sample_mixed.txt"));
        var first = service.importContent("a.txt", sample);
        assertEquals(2, first.imported());
        var second = service.importContent("a.txt", sample);
        assertEquals(0, second.imported());
        assertEquals(0, second.updated());
        assertEquals(2, second.skipped());
        assertEquals(2, questions.findAll().size());
    }

    @Test void questionWithIdIsUpdatedInPlaceAndReturnsToPending() {
        long id = service.importContent("a.txt", TOPIC + mcq("[MCQ|ID:q-1]", "Đề gốc", "Lời giải 1")).ids().get(0);
        service.approve(id);

        var report = service.importContent("a.txt", TOPIC + mcq("[MCQ|ID:q-1]", "Đề gốc", "Lời giải đã sửa"));
        assertEquals(0, report.imported());
        assertEquals(1, report.updated());
        assertEquals(List.of(id), report.ids());
        assertTrue(codes(report.warnings()).contains("REAPPROVAL"));
        Question stored = questions.findById(id).orElseThrow();
        assertEquals("Lời giải đã sửa", stored.getSolution());
        assertEquals("PENDING", stored.getStatus());
        assertEquals("q-1", stored.getExternalId());
        assertEquals(1, questions.findAll().size());
    }

    @Test void sameContentWithoutIdIsSkippedAsDuplicate() {
        String text = TOPIC + mcq("[MCQ]", "Câu trùng", "s");
        assertEquals(1, service.importContent("a.txt", text).imported());
        var again = service.importContent("b.txt", text);
        assertEquals(0, again.imported());
        assertEquals(1, again.skipped());
        assertTrue(codes(again.warnings()).contains("DUPLICATE_CONTENT"));
        var inFile = service.importContent("c.txt", TOPIC + mcq("[MCQ]", "Mới", "s") + mcq("[MCQ]", "Mới", "s"));
        assertEquals(1, inFile.imported());
        assertEquals(1, inFile.skipped());
    }

    @Test void repeatedIdInOneFileIsRejected() {
        var report = service.importContent("a.txt", TOPIC + mcq("[MCQ|ID:x]", "Một", "s") + mcq("[MCQ|ID:x]", "Hai", "s"));
        assertEquals(1, report.imported());
        assertEquals(List.of("DUPLICATE_ID"), codes(report.errors()));
    }

    @Test void dryRunReportsTheSameCountsButWritesNothing() {
        String text = TOPIC + mcq("[MCQ|ID:q-1]", "Một", "s") + mcq("[MCQ]", "Hai", "s");
        var preview = service.preview("a.txt", text);
        assertTrue(preview.dryRun());
        assertEquals(2, preview.imported());
        assertTrue(preview.ids().isEmpty());
        assertEquals(0, questions.findAll().size());
        var real = service.importContent("a.txt", text);
        assertEquals(preview.imported(), real.imported());
        assertEquals(2, questions.findAll().size());
    }

    @Test void unknownTopicSuggestsTheClosestName() {
        var report = service.importContent("a.txt", "#TOPIC: OOP-03-TruuTuongDongGoy\n" + mcq("[MCQ]", "Gõ nhầm topic", "s"));
        assertEquals(0, report.imported());
        assertEquals(List.of("UNKNOWN_TOPIC"), codes(report.errors()));
        assertTrue(report.errors().get(0).reason().contains("OOP-03-TruuTuongDongGoi"), report.errors().get(0).reason());
        assertEquals(1, report.errors().get(0).block());
        assertEquals(2, report.errors().get(0).line());
    }

    @Test void errorBlockNumbersFollowTheFileNotTheValidSubset() {
        String text = TOPIC + mcq("[MCQ]", "Tốt", "s") + "[MCQ]\nQ: Lỗi\nANS: A\n---\n"
            + "#TOPIC: Sai-Topic\n" + mcq("[MCQ]", "Topic sai", "s");
        var report = service.importContent("a.txt", text);
        assertEquals(1, report.imported());
        List<Integer> blocks = report.errors().stream().map(ExtractionResult.ImportError::block).sorted().distinct().toList();
        assertEquals(List.of(2, 3), blocks);
    }

    @Test void newTagsAreAnnouncedOnce() {
        var report = service.importContent("a.txt", "#TOPIC: OOP-01-TongQuan\n#TAGS: etiket-moi\n"
            + mcq("[MCQ]", "Một", "s") + mcq("[MCQ]", "Hai", "s"));
        assertEquals(1, codes(report.warnings()).stream().filter("NEW_TAG"::equals).count());
    }

    @Test void severalCoursesRequireAnExplicitCourseAndMayReuseTopicNames() {
        long math = courses.create(new Course(0, "MAT101", "Giải tích"));
        topics.create(new Topic(0, math, "OOP-01-TongQuan", 1));   // trùng tên topic với môn OOP: được phép
        topics.create(new Topic(0, math, "Chuong-1", 2));

        var ambiguous = service.importContent("a.txt", TOPIC + mcq("[MCQ]", "Thiếu COURSE", "s"));
        assertEquals(List.of("AMBIGUOUS_COURSE"), codes(ambiguous.errors()));

        String text = "#COURSE: IT3100\n#TOPIC: OOP-01-TongQuan\n" + mcq("[MCQ]", "Câu OOP", "s")
            + "#COURSE: mat101\n#TOPIC: OOP-01-TongQuan\n" + mcq("[MCQ]", "Câu OOP", "s")
            + "#TOPIC: Chuong-1\n" + mcq("[MCQ]", "Câu giải tích", "s");
        var report = service.importContent("a.txt", text);
        assertEquals(List.of(), report.errors());
        assertEquals(3, report.imported(), "cùng nội dung ở hai môn khác nhau không bị coi là trùng");

        var unknown = service.importContent("b.txt", "#COURSE: XYZ\n#TOPIC: A\n" + mcq("[MCQ]", "x", "s"));
        assertEquals(List.of("UNKNOWN_COURSE"), codes(unknown.errors()));
        assertTrue(unknown.errors().get(0).reason().contains("MAT101"));
    }

    @Test void courseSwitchForgetsThePreviousTopic() {
        courses.create(new Course(0, "MAT101", "Giải tích"));
        var report = service.importContent("a.txt", "#COURSE: IT3100\n#TOPIC: OOP-01-TongQuan\n" + mcq("[MCQ]", "Một", "s")
            + "#COURSE: MAT101\n" + mcq("[MCQ]", "Hai", "s"));
        assertEquals(1, report.imported());
        assertEquals(List.of("MISSING_TOPIC"), codes(report.errors()));
    }

    @Test void codeBlocksSurviveTheDatabaseWithTheirLineBreaks() throws Exception {
        String sample = Files.readString(Path.of("data/samples/sample_code.txt"));
        long id = service.importContent("code.txt", sample).ids().get(0);
        String content = questions.findById(id).orElseThrow().getContent();
        assertTrue(content.contains("```java\nclass Counter {\n    static int count = 0;"), content);
        assertTrue(content.contains("System.out.println(Counter.count);"));
    }

    @Test void txtAndJsonProduceTheSameDrafts() throws Exception {
        String txt = Files.readString(Path.of("data/samples/sample_code.txt")) + Files.readString(Path.of("data/samples/sample_mixed.txt"));
        List<QuestionDraft> fromTxt = new TxtExtractor().extract(txt).questions();
        assertFalse(fromTxt.isEmpty());
        ExtractionResult back = new JsonExtractor().extract(JsonBankWriter.write(fromTxt));
        assertEquals(List.of(), back.errors());
        assertEquals(withoutPositions(fromTxt), withoutPositions(back.questions()));
    }

    private static List<QuestionDraft> withoutPositions(List<QuestionDraft> drafts) {
        return drafts.stream().map(d -> new QuestionDraft(d.course(), d.topic(), d.type(), d.content(), d.difficulty(),
            d.tags(), d.analysis(), d.hint(), d.reasoning(), d.solution(), d.options(), d.externalId(), d.source(), 0, 0)).toList();
    }

    @Test void databaseFromBeforeTheProtocolUpgradeIsMigratedWithoutLosingData() throws Exception {
        Path legacy = tempDir.resolve("legacy.db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + legacy); Statement statement = connection.createStatement()) {
            String schema = new String(getClass().getResourceAsStream("/legacy_schema_v1.sql").readAllBytes(), StandardCharsets.UTF_8);
            for (String sql : schema.split(";")) if (!sql.isBlank()) statement.execute(sql);
            statement.execute("INSERT INTO courses(name) VALUES('IT3100 – OOP (HUST)')");
            statement.execute("INSERT INTO courses(name) VALUES('Giải tích 1')");
            statement.execute("INSERT INTO topics(course_id,name,order_index) VALUES(1,'OOP-01-TongQuan',1)");
            statement.execute("INSERT INTO questions(topic_id,qtype,content,difficulty,status,solution) VALUES(1,'MCQ','Câu cũ',1,'APPROVED','s')");
            for (int i = 0; i < 4; i++) {
                statement.execute("INSERT INTO options(question_id,idx,text,is_correct) VALUES(1," + i + ",'o" + i + "'," + (i == 2 ? 1 : 0) + ")");
            }
            statement.execute("INSERT INTO users(username,password_hash,role) VALUES('admin','x','ADMIN')");
            statement.execute("INSERT INTO exams(title,exam_type,time_limit_sec,created_by,created_at) VALUES('Đề cũ','MIDTERM',600,1,'2026-01-01')");
            statement.execute("INSERT INTO exam_questions(exam_id,question_id,q_order) VALUES(1,1,1)");
        }
        try (Database upgraded = new Database(legacy.toString())) {
            CourseDao upgradedCourses = new CourseDao(upgraded);
            assertEquals("IT3100", upgradedCourses.findAll().get(0).code());
            assertEquals("Giai", upgradedCourses.findAll().get(1).code());
            TopicDao upgradedTopics = new TopicDao(upgraded);
            assertEquals(1, upgradedTopics.findAll().size(), "topic và khóa ngoại phải còn nguyên");
            upgradedTopics.create(new Topic(0, 2, "OOP-01-TongQuan", 1));   // trùng tên ở môn khác: giờ được phép
            QuestionDao upgradedQuestions = new QuestionDao(upgraded, new TagDao(upgraded));
            assertEquals("Câu cũ", upgradedQuestions.findById(1).orElseThrow().getContent());
            int examQuestions = upgraded.use(c -> {
                try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM exam_questions")) { r.next(); return r.getInt(1); }
            });
            assertEquals(1, examQuestions, "đề đã phát hành không được mất câu hỏi");
            QuestionService upgradedService = new QuestionService(upgradedQuestions, upgradedTopics, upgradedCourses,
                new TagDao(upgraded), new ExtractorFactory());
            var report = upgradedService.importContent("a.txt", "#COURSE: IT3100\n#TOPIC: OOP-01-TongQuan\n"
                + "[MCQ]\nQ: Câu cũ\nA. o0\nB. o1\nC. o2\nD. o3\nANS: C\nSOLUTION: s\n---\n");
            assertEquals(1, report.skipped(), "hash của câu cũ phải được điền để phát hiện trùng");
            assertEquals(0, report.imported());
        }
        try (Database again = new Database(legacy.toString())) {
            assertEquals(2, new CourseDao(again).findAll().size(), "mở lại lần hai (migration chạy lại) vẫn an toàn");
        }
    }
}
