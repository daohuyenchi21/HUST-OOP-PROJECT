package com.smartexam.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.model.User;
import com.smartexam.service.GradingService;
import com.smartexam.service.ReviewService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ReviewHandler {
    private final ReviewService reviews;
    private final SessionStore sessions;

    public ReviewHandler(ReviewService reviews, SessionStore sessions) { this.reviews = reviews; this.sessions = sessions; }

    private User student(HttpExchange e) {
        User user = sessions.requireUser(e);
        if (user.isAdmin()) throw new WebException(403, "Admin không có tập câu hỏi cần làm lại");
        return user;
    }

    public void list(HttpExchange e, Map<String, String> p) throws IOException {
        String course = HttpUtil.query(e).get("courseId");
        HttpUtil.sendJson(e, 200, reviews.list(student(e).getId(), course == null || course.isBlank() ? null : Long.valueOf(course)));
    }

    public void flag(HttpExchange e, Map<String, String> p) throws IOException {
        User user = student(e);
        JsonObject body = HttpUtil.json(e);
        if (!body.has("flagged")) throw new IllegalArgumentException("Thiếu trường flagged");
        reviews.setFlag(user.getId(), Long.parseLong(p.get("questionId")), body.get("flagged").getAsBoolean());
        HttpUtil.sendEmpty(e, 204);
    }

    /** Nộp một lần làm lại tập: body {"answers":[{"questionId":N,"selected":...}]}. */
    public void submit(HttpExchange e, Map<String, String> p) throws IOException {
        User user = student(e);
        JsonObject body = HttpUtil.json(e);
        if (!body.has("answers") || !body.get("answers").isJsonArray()) throw new IllegalArgumentException("Thiếu danh sách answers");
        List<GradingService.SubmittedAnswer> answers = new ArrayList<>();
        for (JsonElement element : body.getAsJsonArray("answers")) {
            JsonObject answer = element.getAsJsonObject();
            answers.add(new GradingService.SubmittedAnswer(answer.get("questionId").getAsLong(), answer.has("selected") ? answer.get("selected") : null));
        }
        Long courseId = body.has("courseId") && !body.get("courseId").isJsonNull() ? Long.valueOf(body.get("courseId").getAsLong()) : null;
        HttpUtil.sendJson(e, 201, reviews.submitRun(user.getId(), courseId, answers));
    }
}
