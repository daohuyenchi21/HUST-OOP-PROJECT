package com.smartexam.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.service.QuestionService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class QuestionHandler {
    private final QuestionService service;private final SessionStore sessions;
    public QuestionHandler(QuestionService service,SessionStore sessions){this.service=service;this.sessions=sessions;}
    public void list(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);Map<String,String> q=HttpUtil.query(e);Long topic=q.containsKey("topicId")&&!q.get("topicId").isBlank()?Long.valueOf(q.get("topicId")):null;var values=service.search(topic,q.get("status"),q.get("qtype"),q.get("tag"));HttpUtil.sendJson(e,200,values);}
    public void importContent(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);String filename=b.has("filename")?b.get("filename").getAsString():null;HttpUtil.sendJson(e,201,service.importContent(filename,b.get("content").getAsString()));}
    public void validate(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);String filename=b.has("filename")?b.get("filename").getAsString():null;HttpUtil.sendJson(e,200,service.preview(filename,b.get("content").getAsString()));}
    public void update(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);long id=Long.parseLong(p.get("id"));JsonObject b=HttpUtil.json(e);if(b.has("question"))service.update(id,b.get("question").toString());else if(b.has("status")&&"APPROVED".equalsIgnoreCase(b.get("status").getAsString()))service.approve(id);else throw new WebException(400,"Thiếu nội dung cập nhật");HttpUtil.sendEmpty(e,204);}
    public void availability(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);Map<String,String> q=HttpUtil.query(e);
        if(!q.containsKey("courseId")||q.get("courseId").isBlank())throw new WebException(400,"Thiếu courseId");
        List<Long> topicIds=new ArrayList<>();if(q.containsKey("topicIds")&&!q.get("topicIds").isBlank())for(String id:q.get("topicIds").split(","))topicIds.add(Long.valueOf(id.trim()));
        List<String> tags=new ArrayList<>();if(q.containsKey("tags")&&!q.get("tags").isBlank())for(String tag:q.get("tags").split(","))if(!tag.isBlank())tags.add(tag.trim());
        int min=q.containsKey("minDifficulty")&&!q.get("minDifficulty").isBlank()?Integer.parseInt(q.get("minDifficulty")):1,max=q.containsKey("maxDifficulty")&&!q.get("maxDifficulty").isBlank()?Integer.parseInt(q.get("maxDifficulty")):10;
        HttpUtil.sendJson(e,200,service.availability(Long.parseLong(q.get("courseId")),topicIds,tags,min,max));}
    public void approveBatch(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);if(!b.has("ids")||!b.get("ids").isJsonArray())throw new WebException(400,"Thiếu danh sách ids");List<Long> ids=new ArrayList<>();for(JsonElement element:b.getAsJsonArray("ids"))ids.add(element.getAsLong());HttpUtil.sendJson(e,200,Map.of("approved",service.approveAll(ids)));}
    public void deleteBatch(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);if(!b.has("ids")||!b.get("ids").isJsonArray())throw new WebException(400,"Thiếu danh sách ids");List<Long> ids=new ArrayList<>();for(JsonElement element:b.getAsJsonArray("ids"))ids.add(element.getAsLong());HttpUtil.sendJson(e,200,Map.of("deleted",service.deleteAll(ids)));}
    public void delete(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);service.delete(Long.parseLong(p.get("id")));HttpUtil.sendEmpty(e,204);}
}
