package com.smartexam.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.exception.ExamAccessDeniedException;
import com.smartexam.model.User;
import com.smartexam.service.ExamService;
import com.smartexam.service.GenerationRequest;
import com.smartexam.service.GradingService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ExamHandler {
    private final ExamService exams;
    private final GradingService grading;
    private final SessionStore sessions;

    public ExamHandler(ExamService exams, GradingService grading, SessionStore sessions) {
        this.exams = exams;
        this.grading = grading;
        this.sessions = sessions;
    }

    /** Danh sách đề người dùng được thấy (lọc theo đối tượng nhận đề). */
    public void list(HttpExchange e, Map<String, String> p) throws IOException {
        User user = sessions.requireUser(e);
        HttpUtil.sendJson(e, 200, exams.list(user));
    }

    public void generate(HttpExchange e, Map<String, String> p) throws IOException {
        User user = requireManager(e);
        HttpUtil.sendJson(e, 201, Map.of("examId", exams.generate(request(HttpUtil.json(e)), user.getId())));
    }

    public void regenerate(HttpExchange e, Map<String, String> p) throws IOException {
        User user = requireManager(e);
        exams.regenerate(HttpUtil.pathId(p, "id"), request(HttpUtil.json(e)), user.getId());
        HttpUtil.sendEmpty(e, 204);
    }

    public void get(HttpExchange e, Map<String, String> p) throws IOException {
        User user = sessions.requireUser(e);
        HttpUtil.sendJson(e, 200, exams.get(HttpUtil.pathId(p, "id"), user));
    }

    /** POST /api/exams/:id/start — bắt đầu hoặc tiếp tục làm đề; trả hạn chót do server tính. */
    public void start(HttpExchange e, Map<String, String> p) throws IOException {
        User user = sessions.requireUser(e);
        HttpUtil.sendJson(e, 200, grading.start(HttpUtil.pathId(p, "id"), user));
    }

    public void submit(HttpExchange e, Map<String, String> p) throws IOException {
        User user = sessions.requireUser(e);
        if (!user.canTakeExams()) {
            throw new ExamAccessDeniedException("Admin chỉ quản lý đề, không thực hiện bài thi", "userId=" + user.getId());
        }
        JsonObject body = HttpUtil.json(e);
        long examId = HttpUtil.requireLong(body, "examId");
        List<GradingService.SubmittedAnswer> answers = new ArrayList<>();
        for (JsonElement element : array(body, "answers")) {
            if (!element.isJsonObject()) throw new WebException(400, "Mỗi câu trả lời phải là một object");
            JsonObject answer = element.getAsJsonObject();
            answers.add(new GradingService.SubmittedAnswer(HttpUtil.requireLong(answer, "questionId"), answer.get("selected")));
        }
        HttpUtil.sendJson(e, 201, grading.submit(examId, user, answers));
    }

    public void review(HttpExchange e, Map<String, String> p) throws IOException {
        User user = sessions.requireUser(e);
        HttpUtil.sendJson(e, 200, grading.review(HttpUtil.pathId(p, "id"), user));
    }

    private User requireManager(HttpExchange e) {
        User user = sessions.requireUser(e);
        if (!user.canManageExams()) {
            throw new ExamAccessDeniedException("Chỉ người quản lý đề được thực hiện thao tác này", "userId=" + user.getId());
        }
        return user;
    }

    /** Mảng không bắt buộc: thiếu/null → rỗng; có nhưng không phải mảng → 400. */
    private JsonArray array(JsonObject o, String key) {
        JsonElement value = o.get(key);
        if (value == null || value.isJsonNull()) return new JsonArray();
        if (!value.isJsonArray()) throw new WebException(400, "Trường " + key + " phải là mảng");
        return value.getAsJsonArray();
    }

    private List<Long> longs(JsonObject o, String key) {
        List<Long> values = new ArrayList<>();
        for (JsonElement e : array(o, key)) {
            try {
                values.add(e.getAsLong());
            } catch (RuntimeException exception) {
                throw new WebException(400, "Trường " + key + " chỉ chứa số nguyên");
            }
        }
        return values;
    }

    private List<String> strings(JsonObject o, String key) {
        List<String> values = new ArrayList<>();
        for (JsonElement e : array(o, key)) {
            if (!e.isJsonPrimitive()) throw new WebException(400, "Trường " + key + " chỉ chứa chuỗi");
            values.add(e.getAsString());
        }
        return values;
    }

    private int number(JsonObject o, String key, int fallback) {
        return HttpUtil.optionalString(o, key) == null ? fallback : HttpUtil.requireInt(o, key);
    }

    private String text(JsonObject o, String key, String fallback) {
        String value = HttpUtil.optionalString(o, key);
        return value == null ? fallback : value;
    }

    private Long optionalLong(JsonObject o, String key) {
        String value = HttpUtil.optionalString(o, key);
        return value == null || value.isBlank() ? null : HttpUtil.requireLong(o, key);
    }

    private GenerationRequest request(JsonObject b) {
        return new GenerationRequest(number(b, "count", 20), optionalLong(b, "courseId"), longs(b, "topicIds"),
                strings(b, "tags"), text(b, "examType", "MIXED"), text(b, "strategy", "RANDOM"),
                number(b, "timeLimitSec", 0), optionalLong(b, "targetStudentId"));
    }
}
