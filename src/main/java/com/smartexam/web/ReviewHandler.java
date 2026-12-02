package com.smartexam.web;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.model.User;
import com.smartexam.service.ReviewService;

import java.io.IOException;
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
        HttpUtil.sendJson(e, 200, reviews.list(student(e).getId()));
    }

    public void flag(HttpExchange e, Map<String, String> p) throws IOException {
        User user = student(e);
        JsonObject body = HttpUtil.json(e);
        if (!body.has("flagged")) throw new IllegalArgumentException("Thiếu trường flagged");
        reviews.setFlag(user.getId(), Long.parseLong(p.get("questionId")), body.get("flagged").getAsBoolean());
        HttpUtil.sendEmpty(e, 204);
    }

    public void check(HttpExchange e, Map<String, String> p) throws IOException {
        User user = student(e);
        JsonObject body = HttpUtil.json(e);
        if (!body.has("questionId")) throw new IllegalArgumentException("Thiếu questionId");
        HttpUtil.sendJson(e, 200, reviews.check(user.getId(), body.get("questionId").getAsLong(), body.get("selected")));
    }
}
