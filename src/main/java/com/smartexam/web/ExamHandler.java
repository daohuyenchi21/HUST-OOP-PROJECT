package com.smartexam.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.smartexam.model.User;
import com.smartexam.service.ExamService;
import com.smartexam.service.GenerationRequest;
import com.smartexam.service.GradingService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ExamHandler {
    private final ExamService exams;private final GradingService grading;private final SessionStore sessions;
    public ExamHandler(ExamService exams,GradingService grading,SessionStore sessions){this.exams=exams;this.grading=grading;this.sessions=sessions;}
    public void list(HttpExchange e,Map<String,String> p)throws IOException{User user=sessions.requireUser(e);HttpUtil.sendJson(e,200,exams.list(user.getId()));}
    public void generate(HttpExchange e,Map<String,String> p)throws IOException{User user=sessions.requireAdmin(e);JsonObject b=HttpUtil.json(e);List<Long> topics=longs(b.getAsJsonArray("topicIds"));List<String> tags=strings(b.getAsJsonArray("tags"));GenerationRequest request=new GenerationRequest(number(b,"count",20),topics,tags,text(b,"examType","MIXED"),text(b,"strategy","RANDOM"),number(b,"timeLimitSec",0));HttpUtil.sendJson(e,201,Map.of("examId",exams.generate(request,user.getId())));}
    public void get(HttpExchange e,Map<String,String> p)throws IOException{User user=sessions.requireUser(e);HttpUtil.sendJson(e,200,exams.get(Long.parseLong(p.get("id")),user.getId(),user.isAdmin()));}
    public void submit(HttpExchange e,Map<String,String> p)throws IOException{User user=sessions.requireUser(e);if(user.isAdmin())throw new WebException(403,"Admin chỉ quản lý đề, không thực hiện bài thi");JsonObject b=HttpUtil.json(e);long examId=b.get("examId").getAsLong();List<GradingService.SubmittedAnswer> answers=new ArrayList<>();JsonArray array=b.getAsJsonArray("answers");if(array!=null)for(JsonElement element:array){JsonObject answer=element.getAsJsonObject();answers.add(new GradingService.SubmittedAnswer(answer.get("questionId").getAsLong(),answer.get("selected")));}HttpUtil.sendJson(e,201,grading.submit(examId,user.getId(),answers));}
    public void review(HttpExchange e,Map<String,String> p)throws IOException{User user=sessions.requireUser(e);HttpUtil.sendJson(e,200,grading.review(Long.parseLong(p.get("id")),user.getId(),user.isAdmin()));}
    private List<Long> longs(JsonArray a){if(a==null)return List.of();List<Long> values=new ArrayList<>();for(JsonElement e:a)values.add(e.getAsLong());return values;}
    private List<String> strings(JsonArray a){if(a==null)return List.of();List<String> values=new ArrayList<>();for(JsonElement e:a)values.add(e.getAsString());return values;}
    private int number(JsonObject o,String key,int fallback){return o.has(key)?o.get(key).getAsInt():fallback;}
    private String text(JsonObject o,String key,String fallback){return o.has(key)?o.get(key).getAsString():fallback;}
}
