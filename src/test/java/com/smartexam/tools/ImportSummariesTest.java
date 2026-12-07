package com.smartexam.tools;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.TopicDao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Công cụ nạp tóm tắt: ghép file với chủ đề theo tên, kiểm tra trước không ghi, báo lỗi tên lạ và file quá dài. */
class ImportSummariesTest {
    @TempDir Path tempDir;

    private int run(ByteArrayOutputStream log, String... args) throws Exception {
        return ImportSummaries.run(args, new PrintStream(log, true, StandardCharsets.UTF_8));
    }

    private String summaryOf(String db, String topicName) {
        try (Database database = new Database(db)) {
            TopicDao topics = new TopicDao(database);
            long course = new CourseDao(database).findByCode("IT3100").orElseThrow().id();
            long id = topics.findByCourseAndName(course, topicName).orElseThrow().id();
            return topics.summary(id).orElse("");
        }
    }

    @Test void importsByTopicNameAndChecksWithoutWriting() throws Exception {
        String db = tempDir.resolve("s.db").toString();
        Path dir = Files.createDirectory(tempDir.resolve("md"));
        Files.writeString(dir.resolve("OOP-08-DaHinh.md"), "## Đa hình\n\n**`static`** không đa hình.", StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("ghi-chu.txt"), "bỏ qua vì không phải .md", StandardCharsets.UTF_8);

        ByteArrayOutputStream log = new ByteArrayOutputStream();
        assertEquals(0, run(log, "--db", db, "--check", dir.toString()));
        assertEquals("", summaryOf(db, "OOP-08-DaHinh"));

        assertEquals(0, run(log, "--db", db, dir.toString()));
        assertTrue(summaryOf(db, "OOP-08-DaHinh").startsWith("## Đa hình"));
    }

    @Test void reportsUnknownTopicAndOversizedFile() throws Exception {
        String db = tempDir.resolve("e.db").toString();
        Path unknown = tempDir.resolve("OOP-99-KhongCo.md");
        Files.writeString(unknown, "x", StandardCharsets.UTF_8);
        Path huge = tempDir.resolve("OOP-01-TongQuan.md");
        Files.writeString(huge, "a".repeat(TopicDao.MAX_SUMMARY_CHARS + 1), StandardCharsets.UTF_8);

        ByteArrayOutputStream log = new ByteArrayOutputStream();
        assertEquals(1, run(log, "--db", db, unknown.toString(), huge.toString()));
        String text = log.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("không có chủ đề tên OOP-99-KhongCo"), text);
        assertTrue(text.contains("tối đa"), text);
        assertEquals("", summaryOf(db, "OOP-01-TongQuan"));
    }
}
