package com.smartexam.web;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.service.CourseService;
import java.io.IOException;
import java.util.Map;

public final class CourseHandler {
    private final CourseService service;private final SessionStore sessions;
    public CourseHandler(CourseService service,SessionStore sessions){this.service=service;this.sessions=sessions;}
    public void courses(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireUser(e);HttpUtil.sendJson(e,200,service.courses());}
    public void createCourse(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);HttpUtil.sendJson(e,201,Map.of("id",service.createCourse(b.has("code")?b.get("code").getAsString():null,b.get("name").getAsString())));}
    public void topics(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireUser(e);String id=HttpUtil.query(e).get("courseId");HttpUtil.sendJson(e,200,service.topics(id==null||id.isBlank()?null:Long.valueOf(id)));}
    public void createTopic(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);HttpUtil.sendJson(e,201,Map.of("id",service.createTopic(b.get("courseId").getAsLong(),b.get("name").getAsString(),b.get("orderIndex").getAsInt())));}
    public void updateCourse(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);service.updateCourse(Long.parseLong(p.get("id")),b.has("code")?b.get("code").getAsString():null,b.get("name").getAsString());HttpUtil.sendEmpty(e,204);}
    public void deleteCourse(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);service.deleteCourse(Long.parseLong(p.get("id")));HttpUtil.sendEmpty(e,204);}
    public void updateTopic(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);service.updateTopic(Long.parseLong(p.get("id")),b.get("name").getAsString(),b.get("orderIndex").getAsInt());HttpUtil.sendEmpty(e,204);}
    public void summary(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireUser(e);HttpUtil.sendJson(e,200,service.summary(Long.parseLong(p.get("id"))));}
    public void setSummary(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);if(!b.has("markdown"))throw new WebException(400,"Thiếu nội dung markdown");service.setSummary(Long.parseLong(p.get("id")),b.get("markdown").getAsString());HttpUtil.sendEmpty(e,204);}
    public void clearSummary(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);service.setSummary(Long.parseLong(p.get("id")),null);HttpUtil.sendEmpty(e,204);}
    public void deleteTopic(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);service.deleteTopic(Long.parseLong(p.get("id")));HttpUtil.sendEmpty(e,204);}
}
