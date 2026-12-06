package com.smartexam.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.service.ExamAdminService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Quản lý nội dung đề đã tạo (chỉ Admin). */
public final class ExamAdminHandler {
    private final ExamAdminService service;
    private final SessionStore sessions;

    public ExamAdminHandler(ExamAdminService service, SessionStore sessions) {
        this.service = service;
        this.sessions = sessions;
    }

    private static long id(Map<String, String> p, String name) { return Long.parseLong(p.get(name)); }

    public void manage(HttpExchange e, Map<String, String> p) throws IOException {
        sessions.requireAdmin(e);
        HttpUtil.sendJson(e, 200, service.manage(id(p, "id")));
    }

    public void update(HttpExchange e, Map<String, String> p) throws IOException {
        sessions.requireAdmin(e);
        JsonObject body = HttpUtil.json(e);
        if (!body.has("question")) throw new WebException(400, "Thiếu nội dung cập nhật");
        service.update(id(p, "id"), id(p, "questionId"), body.get("question").toString());
        HttpUtil.sendEmpty(e, 204);
    }

    public void sync(HttpExchange e, Map<String, String> p) throws IOException {
        sessions.requireAdmin(e);
        service.sync(id(p, "id"), id(p, "questionId"));
        HttpUtil.sendEmpty(e, 204);
    }

    public void remove(HttpExchange e, Map<String, String> p) throws IOException {
        sessions.requireAdmin(e);
        service.remove(id(p, "id"), id(p, "questionId"));
        HttpUtil.sendEmpty(e, 204);
    }

    public void add(HttpExchange e, Map<String, String> p) throws IOException {
        sessions.requireAdmin(e);
        JsonObject body = HttpUtil.json(e);
        if (!body.has("questionId")) throw new WebException(400, "Thiếu questionId");
        HttpUtil.sendJson(e, 201, Map.of("copyId", service.add(id(p, "id"), body.get("questionId").getAsLong())));
    }

    public void delete(HttpExchange e, Map<String, String> p) throws IOException {
        sessions.requireAdmin(e);
        service.delete(id(p, "id"));
        HttpUtil.sendEmpty(e, 204);
    }

    public void copies(HttpExchange e, Map<String, String> p) throws IOException {
        sessions.requireAdmin(e);
        HttpUtil.sendJson(e, 200, service.copiesOf(id(p, "id")));
    }

    public void syncBank(HttpExchange e, Map<String, String> p) throws IOException {
        sessions.requireAdmin(e);
        JsonObject body = HttpUtil.json(e);
        if (!body.has("examIds") || !body.get("examIds").isJsonArray()) throw new WebException(400, "Thiếu danh sách examIds");
        List<Long> ids = new ArrayList<>();
        for (JsonElement element : body.getAsJsonArray("examIds")) ids.add(element.getAsLong());
        HttpUtil.sendJson(e, 200, Map.of("synced", service.syncBank(id(p, "id"), ids)));
    }
}
