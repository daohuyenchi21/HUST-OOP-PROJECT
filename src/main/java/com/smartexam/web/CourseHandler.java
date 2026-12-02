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
    public void createCourse(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);HttpUtil.sendJson(e,201,Map.of("id",service.createCourse(HttpUtil.optionalString(b, "code"),HttpUtil.requireString(b, "name"))));}
    public void topics(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireUser(e);HttpUtil.sendJson(e,200,service.topics(HttpUtil.queryLong(HttpUtil.query(e),"courseId")));}
    public void createTopic(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);HttpUtil.sendJson(e,201,Map.of("id",service.createTopic(HttpUtil.requireLong(b, "courseId"),HttpUtil.requireString(b, "name"),HttpUtil.requireInt(b, "orderIndex"))));}
    public void updateCourse(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);service.updateCourse(HttpUtil.pathId(p, "id"),HttpUtil.optionalString(b, "code"),HttpUtil.requireString(b, "name"));HttpUtil.sendEmpty(e,204);}
    public void deleteCourse(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);service.deleteCourse(HttpUtil.pathId(p, "id"));HttpUtil.sendEmpty(e,204);}
    public void updateTopic(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);service.updateTopic(HttpUtil.pathId(p, "id"),HttpUtil.requireString(b, "name"),HttpUtil.requireInt(b, "orderIndex"));HttpUtil.sendEmpty(e,204);}
    public void deleteTopic(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);service.deleteTopic(HttpUtil.pathId(p, "id"));HttpUtil.sendEmpty(e,204);}
}
