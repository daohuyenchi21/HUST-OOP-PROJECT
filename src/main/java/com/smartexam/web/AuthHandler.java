package com.smartexam.web;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.model.User;
import com.smartexam.service.AuthService;
import java.io.IOException;
import java.util.Map;

public final class AuthHandler {
    private final AuthService auth;private final SessionStore sessions;
    public AuthHandler(AuthService auth,SessionStore sessions){this.auth=auth;this.sessions=sessions;}
    public void register(HttpExchange exchange,Map<String,String> ignored)throws IOException{JsonObject body=HttpUtil.json(exchange);User user=auth.register(HttpUtil.requireString(body, "username"),HttpUtil.requireString(body, "password"));sessions.setCookie(exchange,sessions.create(user));HttpUtil.sendJson(exchange,201,view(user));}
    public void login(HttpExchange exchange,Map<String,String> ignored)throws IOException{JsonObject body=HttpUtil.json(exchange);User user=auth.login(HttpUtil.requireString(body, "username"),HttpUtil.requireString(body, "password"));sessions.setCookie(exchange,sessions.create(user));HttpUtil.sendJson(exchange,200,view(user));}
    public void logout(HttpExchange exchange,Map<String,String> ignored)throws IOException{sessions.remove(exchange);sessions.clearCookie(exchange);HttpUtil.sendEmpty(exchange,204);}
    public void me(HttpExchange exchange,Map<String,String> ignored)throws IOException{HttpUtil.sendJson(exchange,200,view(sessions.requireUser(exchange)));}
    private Map<String,Object> view(User user){return Map.of("id",user.getId(),"username",user.getUsername(),"role",user.getRole());}
}
