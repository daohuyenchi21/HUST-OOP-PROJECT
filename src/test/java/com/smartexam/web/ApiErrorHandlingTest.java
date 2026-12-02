package com.smartexam.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Bước 1 của idea.md (A2, A9) và mã lỗi của Bước 2–3 qua HTTP thật:
 * dữ liệu gửi lên sai phải nhận 400 kèm thông báo dễ hiểu, không bao giờ 500.
 */
class ApiErrorHandlingTest {
    @TempDir Path tempDir;
    private Server server;
    private final HttpClient http = HttpClient.newHttpClient();
    /** Cookie phiên của admin (CookieManager của Java không lưu cookie cho "localhost"). */
    private String admin;
    private String base;

    @BeforeEach void start() throws Exception {
        Path publicRoot = Files.createDirectories(tempDir.resolve("public"));
        server = new Server(0, tempDir.resolve("api.db").toString(), publicRoot);
        server.start();
        base = "http://localhost:" + server.port();
        admin = login("/api/login", "{\"username\":\"admin\",\"password\":\"admin123\"}", 200);
    }

    @AfterEach void stop() { server.close(); }

    // ---------------------------------------------------------------- A2

    @Test void missingFieldsAreReportedAs400WithTheFieldName() throws Exception {
        String anonymous = null;
        assertError(call(anonymous, "POST", "/api/login", "{\"username\":\"admin\"}"), 400, "Thiếu trường bắt buộc: password");
        assertError(call(anonymous, "POST", "/api/register", "{\"password\":\"secret12\"}"), 400, "Thiếu trường bắt buộc: username");
        assertError(call(admin, "POST", "/api/courses", "{\"code\":\"X1\"}"), 400, "Thiếu trường bắt buộc: name");
        assertError(call(admin, "POST", "/api/topics", "{\"courseId\":1,\"name\":\"T\"}"), 400, "Thiếu trường bắt buộc: orderIndex");
        assertError(call(admin, "POST", "/api/topics", "{\"courseId\":\"abc\",\"name\":\"T\",\"orderIndex\":1}"), 400, "Trường courseId phải là số nguyên");
        assertError(call(admin, "POST", "/api/tags", "{\"name\":\"x\"}"), 400, "Thiếu trường bắt buộc: type");
        assertError(call(admin, "POST", "/api/questions/import", "{\"filename\":\"a.txt\"}"), 400, "Thiếu trường bắt buộc: content");
        assertError(call(admin, "POST", "/api/exams/generate", "{\"topicIds\":\"1\"}"), 400, "Trường topicIds phải là mảng");
        assertError(call(admin, "POST", "/api/exams/generate", "{\"count\":\"many\"}"), 400, "Trường count phải là số nguyên");
    }

    @Test void studentSubmissionPayloadIsValidated() throws Exception {
        String student = login("/api/register", "{\"username\":\"sv1\",\"password\":\"secret12\"}", 201);
        assertError(call(student, "POST", "/api/attempts", "{}"), 400, "Thiếu trường bắt buộc: examId");
        assertError(call(student, "POST", "/api/attempts", "{\"examId\":1,\"answers\":5}"), 400, "Trường answers phải là mảng");
        assertError(call(student, "POST", "/api/attempts", "{\"examId\":1,\"answers\":[1]}"), 400, "Mỗi câu trả lời phải là một object");
        assertError(call(student, "POST", "/api/attempts", "{\"examId\":1,\"answers\":[{\"selected\":0}]}"), 400, "Thiếu trường bắt buộc: questionId");
    }

    // ---------------------------------------------------------------- A9

    @Test void invalidIdsDoNotLeakJavaMessages() throws Exception {
        assertError(call(admin, "GET", "/api/exams/abc", null), 400, "ID không hợp lệ");
        assertError(call(admin, "GET", "/api/attempts/1x", null), 400, "ID không hợp lệ");
        assertError(call(admin, "DELETE", "/api/questions/abc", null), 400, "ID không hợp lệ");
        assertError(call(admin, "POST", "/api/exams/abc/start", null), 400, "ID không hợp lệ");
        assertError(call(admin, "GET", "/api/stats/abc", null), 400, "ID không hợp lệ");
        assertError(call(admin, "GET", "/api/topics?courseId=abc", null), 400, "Tham số courseId phải là số");
        assertError(call(admin, "GET", "/api/questions?topicId=abc", null), 400, "Tham số topicId phải là số");
    }

    // ---------------------------------------------------------------- A1, A3 qua HTTP

    @Test void businessConflictsReachTheClientAs409And400() throws Exception {
        String bank = "#SCHEMA: 2\\n#COURSE: IT3100\\n#TOPIC: OOP-06-KetTapKeThua\\n"
                + "[MCQ|ID:q1]\\nQ: Câu một?\\nA. đúng\\nB. sai một\\nC. sai hai\\nD. sai ba\\nANS: A\\nSOLUTION: A.\\n---\\n";
        HttpResponse<String> imported = call(admin, "POST", "/api/questions/import", "{\"filename\":\"b.txt\",\"content\":\"" + bank + "\"}");
        assertEquals(201, imported.statusCode(), imported.body());
        long questionId = JsonParser.parseString(imported.body()).getAsJsonObject().getAsJsonArray("ids").get(0).getAsLong();
        assertEquals(204, call(admin, "PUT", "/api/questions/" + questionId, "{\"status\":\"APPROVED\"}").statusCode());
        HttpResponse<String> exam = call(admin, "POST", "/api/exams/generate", "{\"count\":1,\"examType\":\"MIXED\"}");
        assertEquals(201, exam.statusCode(), exam.body());

        assertError(call(admin, "DELETE", "/api/questions/" + questionId, null), 409, "Câu hỏi đang nằm trong 1 đề, không thể xoá");

        // Thêm môn thứ hai có topic: tạo đề không chọn môn thì phải báo chọn môn.
        HttpResponse<String> course = call(admin, "POST", "/api/courses", "{\"code\":\"NET101\",\"name\":\"Mạng\"}");
        assertEquals(201, course.statusCode(), course.body());
        long netId = JsonParser.parseString(course.body()).getAsJsonObject().get("id").getAsLong();
        assertEquals(201, call(admin, "POST", "/api/topics", "{\"courseId\":" + netId + ",\"name\":\"NET-01\",\"orderIndex\":1}").statusCode());
        assertError(call(admin, "POST", "/api/exams/generate", "{\"count\":1,\"examType\":\"MIXED\"}"), 400, "Chọn môn học cho đề");
    }

    // ---------------------------------------------------------------- helpers

    /** Đăng nhập/đăng ký và trả về cookie phiên {@code SESSION=...}. */
    private String login(String path, String body, int expected) throws Exception {
        HttpResponse<String> response = call(null, "POST", path, body);
        assertEquals(expected, response.statusCode(), response.body());
        return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
    }

    private HttpResponse<String> call(String session, String method, String path, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (session != null) request.header("Cookie", session);
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertError(HttpResponse<String> response, int status, String message) {
        assertEquals(status, response.statusCode(), response.request().uri() + " → " + response.body());
        JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
        assertEquals(message, body.get("error").getAsString());
        assertTrue(!body.get("error").getAsString().contains("For input string"));
    }
}
