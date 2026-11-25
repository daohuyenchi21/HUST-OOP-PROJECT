package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smartexam.service.ExtractionResult.ImportError;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Bộ test "vàng" cho giao thức nhập, theo mẫu validator_tests.json của Polygon: mỗi file trong
 * src/test/resources/bank/ có kết quả mong đợi trong bank_tests.json (số câu hợp lệ + danh sách mã lỗi
 * kèm số dòng, dạng CODE hoặc CODE@dòng). Thêm một ca mới = thêm một file và một dòng trong manifest.
 */
class BankFormatGoldenTest {
    @TestFactory
    Stream<DynamicTest> everyGoldenFileMatchesItsExpectation() throws IOException {
        JsonArray tests = JsonParser.parseString(read("bank/bank_tests.json")).getAsJsonObject().getAsJsonArray("tests");
        List<DynamicTest> cases = new ArrayList<>();
        for (JsonElement element : tests) {
            JsonObject test = element.getAsJsonObject();
            String file = test.get("file").getAsString();
            cases.add(DynamicTest.dynamicTest(file, () -> check(file, test)));
        }
        return cases.stream();
    }

    private void check(String file, JsonObject test) throws IOException {
        String content = read("bank/" + file);
        DocumentExtractor extractor = file.endsWith(".json") ? new JsonExtractor() : new TxtExtractor();
        ExtractionResult result = extractor.extract(content);
        assertEquals(test.get("questions").getAsInt(), result.questions().size(), "số câu hợp lệ của " + file + " | lỗi: " + describe(result.errors()));
        assertEquals(strings(test.getAsJsonArray("errors")), describe(result.errors()), "lỗi của " + file);
        if (test.has("warnings")) assertEquals(strings(test.getAsJsonArray("warnings")), describe(result.warnings()), "cảnh báo của " + file);
        if (test.has("firstContains")) {
            assertTrue(result.questions().get(0).content().contains(test.get("firstContains").getAsString()),
                "nội dung câu đầu phải chứa: " + test.get("firstContains").getAsString());
        }
    }

    private static List<String> describe(List<ImportError> issues) {
        return issues.stream().map(issue -> issue.code() + (issue.line() > 0 ? "@" + issue.line() : "")).sorted().toList();
    }

    private static List<String> strings(JsonArray array) {
        List<String> values = new ArrayList<>();
        array.forEach(item -> values.add(item.getAsString()));
        return values.stream().sorted().toList();
    }

    private static String read(String resource) throws IOException {
        try (InputStream stream = BankFormatGoldenTest.class.getClassLoader().getResourceAsStream(resource)) {
            if (stream == null) throw new IOException("Thiếu resource " + resource);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
