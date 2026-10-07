package com.smartexam.web;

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
    public static void sendJson(HttpExchange exchange,int status,Object value)throws IOException{
        byte[] bytes=JsonUtil.GSON.toJson(value).getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json; charset=utf-8");exchange.getResponseHeaders().set("Cache-Control","no-store");exchange.sendResponseHeaders(status,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
    }
    public static void sendEmpty(HttpExchange exchange,int status)throws IOException{exchange.sendResponseHeaders(status,-1);exchange.close();}
    public static Map<String,String> query(HttpExchange exchange){Map<String,String> values=new LinkedHashMap<>();String raw=exchange.getRequestURI().getRawQuery();if(raw==null)return values;for(String pair:raw.split("&")){String[] parts=pair.split("=",2);values.put(decode(parts[0]),parts.length>1?decode(parts[1]):"");}return values;}
    private static String decode(String value){return URLDecoder.decode(value,StandardCharsets.UTF_8);}
}
