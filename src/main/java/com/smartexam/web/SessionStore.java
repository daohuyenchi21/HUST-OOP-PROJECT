package com.smartexam.web;

import com.sun.net.httpserver.HttpExchange;
import com.smartexam.dao.SessionDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

public final class SessionStore {
    private static final long TTL_HOURS = 12;
    private final SecureRandom random=new SecureRandom();private final UserDao users;private final SessionDao store;
    public SessionStore(UserDao users,SessionDao store){this.users=users;this.store=store;}
    public String create(User user){byte[] bytes=new byte[32];random.nextBytes(bytes);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);store.create(hash(token),user.getId(),Instant.now().plus(TTL_HOURS, ChronoUnit.HOURS));return token;}
    public Optional<User> userByToken(String token){if(token==null||token.isBlank())return Optional.empty();return store.findUserId(hash(token)).flatMap(users::findById);}
    public Optional<User> user(HttpExchange exchange){return userByToken(cookie(exchange));}
    private static String hash(String token){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    public User requireUser(HttpExchange exchange){return user(exchange).orElseThrow(()->new WebException(401,"Bạn cần đăng nhập"));}
    public User requireAdmin(HttpExchange exchange){User user=requireUser(exchange);if(!user.isAdmin())throw new WebException(403,"Chỉ admin được thực hiện thao tác này");return user;}
    public void remove(HttpExchange exchange){String token=cookie(exchange);if(token!=null)store.delete(hash(token));}
    public void setCookie(HttpExchange exchange,String token){exchange.getResponseHeaders().add("Set-Cookie","SESSION="+token+"; Path=/; HttpOnly; SameSite=Lax; Max-Age=43200");}
    public void clearCookie(HttpExchange exchange){exchange.getResponseHeaders().add("Set-Cookie","SESSION=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0");}
    private String cookie(HttpExchange exchange){String header=exchange.getRequestHeaders().getFirst("Cookie");if(header==null)return null;for(String part:header.split(";")){String[] pair=part.trim().split("=",2);if(pair.length==2&&pair[0].equals("SESSION"))return pair[1].replaceAll("^\"|\"$","");}return null;}
}
