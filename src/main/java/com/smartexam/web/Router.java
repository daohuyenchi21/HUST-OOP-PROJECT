package com.smartexam.web;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Router {
    @FunctionalInterface public interface Handler{void handle(HttpExchange exchange,Map<String,String> params)throws IOException;}
    private record Route(String method,Pattern pattern,List<String> names,Handler handler){}
    private final List<Route> routes=new ArrayList<>();
    public void add(String method,String template,Handler handler){List<String> names=new ArrayList<>();StringBuilder regex=new StringBuilder("^");for(String part:template.split("/",-1)){if(part.isEmpty())continue;regex.append('/');if(part.startsWith(":")){names.add(part.substring(1));regex.append("([^/]+)");}else regex.append(Pattern.quote(part));}regex.append("/?$");routes.add(new Route(method,Pattern.compile(regex.toString()),names,handler));}
    public boolean dispatch(HttpExchange exchange)throws IOException{String path=exchange.getRequestURI().getPath();for(Route route:routes){Matcher matcher=route.pattern().matcher(path);if(route.method().equalsIgnoreCase(exchange.getRequestMethod())&&matcher.matches()){Map<String,String> params=new HashMap<>();for(int i=0;i<route.names().size();i++)params.put(route.names().get(i),matcher.group(i+1));route.handler().handle(exchange,params);return true;}}return false;}
}
