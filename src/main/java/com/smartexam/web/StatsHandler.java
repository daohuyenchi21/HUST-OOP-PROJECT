package com.smartexam.web;

import com.sun.net.httpserver.HttpExchange;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.UserDao;
import com.smartexam.exception.ExamAccessDeniedException;
import com.smartexam.model.LearningProgress;
import com.smartexam.model.Student;
import com.smartexam.model.User;
import com.smartexam.service.QuestionService;
import com.smartexam.service.RecommendationService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class StatsHandler {
    private final RecommendationService recommendations;
    private final AttemptDao attempts;
    private final QuestionService questions;
    private final UserDao users;
    private final SessionStore sessions;

    public StatsHandler(RecommendationService recommendations, AttemptDao attempts, QuestionService questions,
                        UserDao users, SessionStore sessions) {
        this.recommendations = recommendations;
        this.attempts = attempts;
        this.questions = questions;
        this.users = users;
        this.sessions = sessions;
    }

    /** Thống kê mastery của một sinh viên: chính sinh viên đó hoặc người quản lý đề. */
    public void stats(HttpExchange e, Map<String, String> p) throws IOException {
        User user = sessions.requireUser(e);
        long id = HttpUtil.pathId(p, "studentId");
        if (!user.canManageExams() && user.getId() != id) {
            throw new ExamAccessDeniedException("Bạn không có quyền xem thống kê này", "userId=" + user.getId() + ", studentId=" + id);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("profile", recommendations.profile(id));
        result.put("tagProgress", attempts.tagProgress(id));
        result.put("weakest", recommendations.weakest(id, 3));
        result.put("attempts", attempts.history(id));
        result.put("approvedQuestions", questions.approvedCount());
        result.put("pendingQuestions", user.canManageExams() ? questions.pendingCount() : 0);
        HttpUtil.sendJson(e, 200, result);
    }

    /** API nội bộ GET /api/students: danh sách sinh viên cho trang Tạo đề và dashboard của Admin. */
    public void students(HttpExchange e, Map<String, String> p) throws IOException {
        User user = sessions.requireUser(e);
        if (!user.canManageExams()) {
            throw new ExamAccessDeniedException("Chỉ người quản lý đề được xem danh sách sinh viên", "userId=" + user.getId());
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Student student : users.findStudents()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", student.getId());
            item.put("username", student.getUsername());
            item.put("attemptCount", attempts.history(student.getId()).size());
            List<LearningProgress> weakest = recommendations.weakest(student.getId(), 1);
            item.put("weakestTopic", weakest.isEmpty() ? null : weakest.get(0).topicName());
            item.put("weakestMastery", weakest.isEmpty() ? null : weakest.get(0).mastery());
            result.add(item);
        }
        HttpUtil.sendJson(e, 200, result);
    }
}
