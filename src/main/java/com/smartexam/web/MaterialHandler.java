package com.smartexam.web;

import com.sun.net.httpserver.HttpExchange;
import com.smartexam.dao.MaterialDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.model.LearningMaterial;
import com.smartexam.service.QuestionService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MaterialHandler {
    private record Upload(String filename,String content){}
    private final QuestionService questions;private final QuestionDao questionDao;private final MaterialDao materials;private final SessionStore sessions;private final Path directory;
    public MaterialHandler(QuestionService questions,QuestionDao questionDao,MaterialDao materials,SessionStore sessions,Path directory){this.questions=questions;this.questionDao=questionDao;this.materials=materials;this.sessions=sessions;this.directory=directory;}
    public void upload(HttpExchange exchange,Map<String,String> ignored)throws IOException{
        sessions.requireAdmin(exchange);boolean dryRun="true".equals(HttpUtil.query(exchange).get("dryRun"));String contentType=exchange.getRequestHeaders().getFirst("Content-Type");String raw=HttpUtil.body(exchange,2*1024*1024);Upload upload;
        if(contentType!=null&&contentType.startsWith("multipart/form-data"))upload=parseMultipart(contentType,raw);else{String filename=exchange.getRequestHeaders().getFirst("X-Filename");if(filename==null)throw new WebException(400,"Thiếu tên file");upload=new Upload(filename,raw);}
        String safe=Path.of(upload.filename()).getFileName().toString().replaceAll("[^A-Za-z0-9._-]","_");if(!(safe.toLowerCase().endsWith(".txt")||safe.toLowerCase().endsWith(".json")))throw new WebException(400,"Chỉ chấp nhận .txt hoặc .json");
        if(dryRun){HttpUtil.sendJson(exchange,200,questions.preview(safe,upload.content()));return;}
        QuestionService.ImportReport report=questions.importContent(safe,upload.content());Files.createDirectories(directory);Path target=directory.resolve(Instant.now().toEpochMilli()+"-"+safe);Files.writeString(target,upload.content(),StandardCharsets.UTF_8);
        if(!report.ids().isEmpty()){long topicId=questionDao.findById(report.ids().get(0)).orElseThrow().getTopicId();materials.create(new LearningMaterial(0,topicId,safe,target.toString()));}
        HttpUtil.sendJson(exchange,201,report);
    }
    private Upload parseMultipart(String contentType,String raw){
        Matcher boundaryMatcher=Pattern.compile("boundary=(?:\"([^\"]+)\"|([^;]+))").matcher(contentType);if(!boundaryMatcher.find())throw new WebException(400,"Multipart thiếu boundary");String boundary=boundaryMatcher.group(1)!=null?boundaryMatcher.group(1):boundaryMatcher.group(2).trim();
        for(String part:raw.split(Pattern.quote("--"+boundary))){if(!part.contains("filename="))continue;int divider=part.indexOf("\r\n\r\n");if(divider<0)continue;String headers=part.substring(0,divider);Matcher filename=Pattern.compile("filename=\"([^\"]+)\"").matcher(headers);if(!filename.find())continue;String body=part.substring(divider+4);if(body.endsWith("\r\n"))body=body.substring(0,body.length()-2);return new Upload(filename.group(1),body);}
        throw new WebException(400,"Không tìm thấy file trong multipart");
    }
}
