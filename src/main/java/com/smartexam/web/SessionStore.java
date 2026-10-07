package com.smartexam.web;

import com.sun.net.httpserver.HttpExchange;
import com.smartexam.dao.UserDao;
import com.smartexam.model.User;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SessionStore {
    private record Session(long userId,Instant expiresAt){}
    private final Map<String,Session> sessions=new ConcurrentHashMap<>();private final SecureRandom random=new SecureRandom();private final UserDao users;
    public SessionStore(UserDao users){this.users=users;}
    public String create(User user){byte[] bytes=new byte[32];random.nextBytes(bytes);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);sessions.put(token,new Session(user.getId(),Instant.now().plus(12, ChronoUnit.HOURS)));return token;}
    public Optional<User> user(HttpExchange exchange){String token=cookie(exchange);if(token==null)return Optional.empty();Session session=sessions.get(token);if(session==null||session.expiresAt().isBefore(Instant.now())){sessions.remove(token);return Optional.empty();}return users.findById(session.userId());}
    public User requireUser(HttpExchange exchange){return user(exchange).orElseThrow(()->new WebException(401,"Bạn cần đăng nhập"));}
    public User requireAdmin(HttpExchange exchange){User user=requireUser(exchange);if(!user.isAdmin())throw new WebException(403,"Chỉ admin được thực hiện thao tác này");return user;}
    public void remove(HttpExchange exchange){String token=cookie(exchange);if(token!=null)sessions.remove(token);}
    public void setCookie(HttpExchange exchange,String token){exchange.getResponseHeaders().add("Set-Cookie","SESSION="+token+"; Path=/; HttpOnly; SameSite=Lax; Max-Age=43200");}
    public void clearCookie(HttpExchange exchange){exchange.getResponseHeaders().add("Set-Cookie","SESSION=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0");}
    private String cookie(HttpExchange exchange){String header=exchange.getRequestHeaders().getFirst("Cookie");if(header==null)return null;for(String part:header.split(";")){String[] pair=part.trim().split("=",2);if(pair.length==2&&pair[0].equals("SESSION"))return pair[1];}return null;}
}
