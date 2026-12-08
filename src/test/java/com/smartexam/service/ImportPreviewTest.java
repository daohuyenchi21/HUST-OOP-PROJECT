package com.smartexam.service;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.service.QuestionService.ImportReport;
import com.smartexam.service.QuestionService.PreviewItem;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Kiểm tra trước trả về từng câu của file (mới, cập nhật, bỏ qua, lỗi) để xem trước khi nhập. */
class ImportPreviewTest {
    @TempDir Path tempDir;
    private Database database;
    private QuestionService service;
    private QuestionDao questions;

    @BeforeEach void open() {
        database = new Database(tempDir.resolve("preview.db").toString());
        TagDao tags = new TagDao(database);
        questions = new QuestionDao(database, tags);
        service = new QuestionService(questions, new TopicDao(database), new CourseDao(database), tags, new ExtractorFactory());
    }

    @AfterEach void close() { database.close(); }

    private static String mcq(String id, String content, int difficulty) {
        return "{\"id\":\"" + id + "\",\"type\":\"MCQ\",\"difficulty\":" + difficulty + ",\"content\":\"" + content
            + "\",\"options\":[\"a\",\"b\",\"c\",\"d\"],\"answer\":1,\"solution\":\"giai\"}";
    }

    private static PreviewItem item(ImportReport report, int block) {
        return report.preview().stream().filter(value -> value.block() == block).findFirst().orElseThrow();
    }

    @Test void previewListsEveryBlockWithStatusAndDoesNotWrite() {
        String file = "{\"course\":\"IT3100\",\"topic\":\"OOP-01-TongQuan\",\"questions\":["
            + mcq("p1", "Cau moi so mot", 2) + ","                                                   // 1: mới
            + mcq("p2", "Cau co topic sai", 3).replace("\"type\"", "\"topic\":\"OOP-99-Khong\",\"type\"") + "," // 2: lỗi topic (đọc được)
            + "{\"id\":\"p3\",\"type\":\"MCQ\",\"content\":\"Cau thieu dap an\",\"options\":[\"a\",\"b\",\"c\",\"d\"],\"answer\":9,\"solution\":\"x\"}," // 3: lỗi, không đọc được
            + mcq("p1", "Cau moi so mot", 2) + "]}";                                                  // 4: trùng id trong file
        ImportReport report = service.preview("x.json", file);

        assertTrue(report.dryRun());
        assertEquals(4, report.previewTotal());
        assertEquals(4, report.preview().size());
        assertTrue(report.ids().isEmpty());
        assertEquals(0, questions.search(null, null, null, null).size());

        PreviewItem fresh = item(report, 1);
        assertEquals("NEW", fresh.status());
        assertEquals("Cau moi so mot", fresh.question().getContent());
        assertEquals("OOP-01-TongQuan", fresh.topicName());
        assertNull(fresh.existing());

        PreviewItem badTopic = item(report, 2);
        assertEquals("ERROR", badTopic.status());
        assertNotNull(badTopic.question());                       // vẫn xem được nội dung câu bị lỗi
        assertEquals("UNKNOWN_TOPIC", badTopic.errors().get(0).code());

        PreviewItem unreadable = item(report, 3);
        assertEquals("ERROR", unreadable.status());
        assertNull(unreadable.question());
        assertTrue(unreadable.raw().contains("Cau thieu dap an"), unreadable.raw());   // có JSON gốc của block
        assertEquals("BAD_ANSWER", unreadable.errors().get(0).code());

        PreviewItem duplicate = item(report, 4);
        assertEquals("ERROR", duplicate.status());
        assertEquals("DUPLICATE_ID", duplicate.errors().get(0).code());
    }

    @Test void updateCarriesTheExistingQuestionForBeforeAfterComparison() {
        String original = "{\"course\":\"IT3100\",\"topic\":\"OOP-01-TongQuan\",\"questions\":["
            + mcq("u1", "Cau se doi", 2) + "," + mcq("u2", "Cau giu nguyen", 3) + "]}";
        ImportReport imported = service.importContent("x.json", original);
        assertEquals(2, imported.imported());
        assertTrue(imported.preview().isEmpty());                 // nhập thật không kèm bản xem trước

        String changed = "{\"course\":\"IT3100\",\"topic\":\"OOP-01-TongQuan\",\"questions\":["
            + mcq("u1", "Cau se doi", 6) + "," + mcq("u2", "Cau giu nguyen", 3) + "," + mcq("u3", "Cau khac", 1) + "]}";
        ImportReport report = service.preview("x.json", changed);

        PreviewItem update = item(report, 1);
        assertEquals("UPDATE", update.status());
        assertNotNull(update.existingId());
        assertEquals(2, update.existing().getDifficulty());      // trước
        assertEquals(6, update.question().getDifficulty());      // sau
        assertEquals("OOP-01-TongQuan", update.existingTopicName());
        assertEquals("SKIP", item(report, 2).status());
        assertEquals("NEW", item(report, 3).status());
        assertEquals(List.of("UPDATE", "SKIP", "NEW"), report.preview().stream().map(PreviewItem::status).toList());
        assertEquals(1, report.imported());
        assertEquals(1, report.updated());
        assertEquals(1, report.skipped());
    }

    @Test void previewIsCappedButTotalIsReported() {
        StringBuilder file = new StringBuilder("{\"course\":\"IT3100\",\"topic\":\"OOP-01-TongQuan\",\"questions\":[");
        for (int i = 0; i < QuestionService.PREVIEW_LIMIT + 5; i++) file.append(i == 0 ? "" : ",").append(mcq("c" + i, "Cau so " + i, 1));
        ImportReport report = service.preview("x.json", file.append("]}").toString());
        assertEquals(QuestionService.PREVIEW_LIMIT + 5, report.previewTotal());
        assertEquals(QuestionService.PREVIEW_LIMIT, report.preview().size());
    }
}
