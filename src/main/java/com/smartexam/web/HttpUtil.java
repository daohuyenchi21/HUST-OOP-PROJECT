package com.smartexam.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.util.JsonUtil;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HttpUtil {
    private HttpUtil() {}

    public static String body(HttpExchange exchange,int maxBytes)throws IOException{
        try(ByteArrayOutputStream output=new ByteArrayOutputStream()){
            byte[] buffer=new byte[8192];int read,total=0;
            while((read=exchange.getRequestBody().read(buffer))!=-1){total+=read;if(total>maxBytes)throw new WebException(413,"Nội dung vượt quá giới hạn 2 MB");output.write(buffer,0,read);}
            return output.toString(StandardCharsets.UTF_8);
        }
    }
    public static JsonObject json(HttpExchange exchange)throws IOException{
        try{return JsonUtil.object(body(exchange,2*1024*1024));}catch(RuntimeException exception){if(exception instanceof WebException web)throw web;throw new WebException(400,"JSON không hợp lệ");}
    }
    /** Đọc trường chuỗi bắt buộc; thiếu hoặc không phải giá trị đơn thì trả 400 thay vì NullPointerException. */
    public static String requireString(JsonObject body, String key) {
        JsonElement value = body == null ? null : body.get(key);
        if (value == null || value.isJsonNull() || !value.isJsonPrimitive()) {
            throw new WebException(400, "Thiếu trường bắt buộc: " + key);
        }
        return value.getAsString();
    }

    /** Đọc trường số nguyên (long) bắt buộc. */
    public static long requireLong(JsonObject body, String key) {
        String raw = requireString(body, key).trim();
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException exception) {
            throw new WebException(400, "Trường " + key + " phải là số nguyên");
        }
    }

    /** Đọc trường số nguyên (int) bắt buộc. */
    public static int requireInt(JsonObject body, String key) {
        long value = requireLong(body, key);
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new WebException(400, "Trường " + key + " vượt quá giới hạn");
        }
        return (int) value;
    }

    /** Đọc trường chuỗi không bắt buộc: thiếu hoặc null thì trả {@code null}. */
    public static String optionalString(JsonObject body, String key) {
        JsonElement value = body == null ? null : body.get(key);
        if (value == null || value.isJsonNull()) return null;
        if (!value.isJsonPrimitive()) throw new WebException(400, "Trường " + key + " không hợp lệ");
        return value.getAsString();
    }

    /** Đọc ID trên đường dẫn (vd {@code /api/exams/:id}); không phải số thì trả 400 "ID không hợp lệ". */
    public static long pathId(Map<String, String> params, String key) {
        String raw = params == null ? null : params.get(key);
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException exception) {
            throw new WebException(400, "ID không hợp lệ");
        }
    }

    /** Đọc tham số số trên query string (vd {@code ?courseId=2}); trống thì trả {@code null}. */
    public static Long queryLong(Map<String, String> query, String key) {
        String raw = query == null ? null : query.get(key);
        if (raw == null || raw.isBlank()) return null;
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException exception) {
            throw new WebException(400, "Tham số " + key + " phải là số");
        }
    }

    public static void sendJson(HttpExchange exchange,int status,Object value)throws IOException{
        byte[] bytes=JsonUtil.GSON.toJson(value).getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json; charset=utf-8");exchange.getResponseHeaders().set("Cache-Control","no-store");exchange.sendResponseHeaders(status,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
    }
    public static void sendEmpty(HttpExchange exchange,int status)throws IOException{exchange.sendResponseHeaders(status,-1);exchange.close();}
    public static Map<String,String> query(HttpExchange exchange){Map<String,String> values=new LinkedHashMap<>();String raw=exchange.getRequestURI().getRawQuery();if(raw==null)return values;for(String pair:raw.split("&")){String[] parts=pair.split("=",2);values.put(decode(parts[0]),parts.length>1?decode(parts[1]):"");}return values;}
    private static String decode(String value){return URLDecoder.decode(value,StandardCharsets.UTF_8);}
}
