package com.smartexam.web;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.service.QuestionService;
import java.io.IOException;
import java.util.Map;

public final class QuestionHandler {
    private final QuestionService service;private final SessionStore sessions;
    public QuestionHandler(QuestionService service,SessionStore sessions){this.service=service;this.sessions=sessions;}
    public void list(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);Map<String,String> q=HttpUtil.query(e);Long topic=HttpUtil.queryLong(q,"topicId");var values=service.search(topic,q.get("status"),q.get("qtype"),q.get("tag"));HttpUtil.sendJson(e,200,values);}
    public void importContent(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);String filename=HttpUtil.optionalString(b, "filename");HttpUtil.sendJson(e,201,service.importContent(filename,HttpUtil.requireString(b, "content")));}
    public void validate(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);String filename=HttpUtil.optionalString(b, "filename");HttpUtil.sendJson(e,200,service.preview(filename,HttpUtil.requireString(b, "content")));}
    public void update(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);long id=HttpUtil.pathId(p, "id");JsonObject b=HttpUtil.json(e);if(b.has("question"))service.update(id,b.get("question").toString());else if(b.has("status")&&"APPROVED".equalsIgnoreCase(HttpUtil.requireString(b, "status")))service.approve(id);else throw new WebException(400,"Thiếu nội dung cập nhật");HttpUtil.sendEmpty(e,204);}
    public void delete(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);service.delete(HttpUtil.pathId(p, "id"));HttpUtil.sendEmpty(e,204);}
}
