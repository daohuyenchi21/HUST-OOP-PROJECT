package com.smartexam.web;

import com.sun.net.httpserver.HttpExchange;
import com.smartexam.dao.AttemptDao;
import com.smartexam.model.User;
import com.smartexam.service.ProgressService;
import com.smartexam.service.QuestionService;
import com.smartexam.service.RecommendationService;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class StatsHandler {
    private final RecommendationService recommendations;private final AttemptDao attempts;private final QuestionService questions;private final SessionStore sessions;private final ProgressService progress;
    public StatsHandler(RecommendationService recommendations,AttemptDao attempts,QuestionService questions,SessionStore sessions,ProgressService progress){this.recommendations=recommendations;this.attempts=attempts;this.questions=questions;this.sessions=sessions;this.progress=progress;}
    /** Tiến độ theo môn: danh sách môn cho các tab. Học viên chỉ xem của mình. */
    public void progressOverview(HttpExchange e,Map<String,String> p)throws IOException{User user=sessions.requireUser(e);long id=Long.parseLong(p.get("studentId"));if(!user.isAdmin()&&user.getId()!=id)throw new WebException(403,"Bạn không có quyền xem thống kê này");HttpUtil.sendJson(e,200,progress.overview(id));}
    /** Tiến độ của một môn: chủ đề, tag, yếu nhất, lịch sử. */
    public void progressCourse(HttpExchange e,Map<String,String> p)throws IOException{User user=sessions.requireUser(e);long id=Long.parseLong(p.get("studentId"));if(!user.isAdmin()&&user.getId()!=id)throw new WebException(403,"Bạn không có quyền xem thống kê này");HttpUtil.sendJson(e,200,progress.course(id,Long.parseLong(p.get("courseId"))));}
    public void stats(HttpExchange e,Map<String,String> p)throws IOException{User user=sessions.requireUser(e);long id=Long.parseLong(p.get("studentId"));if(!user.isAdmin()&&user.getId()!=id)throw new WebException(403,"Bạn không có quyền xem thống kê này");Map<String,Object> result=new LinkedHashMap<>();result.put("profile",recommendations.profile(id));result.put("tagProgress",attempts.tagProgress(id));result.put("weakest",recommendations.weakest(id,3));result.put("attempts",attempts.history(id));result.put("approvedQuestions",questions.approvedCount());result.put("pendingQuestions",user.isAdmin()?questions.pendingCount():0);HttpUtil.sendJson(e,200,result);}
}
