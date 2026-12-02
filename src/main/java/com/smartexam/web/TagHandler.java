package com.smartexam.web;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.dao.TagDao;
import com.smartexam.model.Tag;
import java.io.IOException;
import java.util.Map;

public final class TagHandler {
    private final TagDao tags;private final SessionStore sessions;
    public TagHandler(TagDao tags,SessionStore sessions){this.tags=tags;this.sessions=sessions;}
    public void list(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireUser(e);HttpUtil.sendJson(e,200,tags.findAll());}
    public void create(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);HttpUtil.sendJson(e,201,Map.of("id",tags.create(new Tag(0,HttpUtil.requireString(b, "name"),HttpUtil.requireString(b, "type")))));}
    public void update(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);tags.update(HttpUtil.pathId(p, "id"),HttpUtil.requireString(b, "name"),HttpUtil.requireString(b, "type"));HttpUtil.sendEmpty(e,204);}
    public void delete(HttpExchange e,Map<String,String> p)throws IOException{sessions.requireAdmin(e);tags.delete(HttpUtil.pathId(p, "id"));HttpUtil.sendEmpty(e,204);}
}
