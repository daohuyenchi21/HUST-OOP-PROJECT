package com.smartexam.service;

import com.google.gson.JsonElement;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.ReviewDao;
import com.smartexam.model.AnswerInput;
import com.smartexam.model.Question;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ReviewService {
    private final ReviewDao reviews;
    private final QuestionDao questions;
    private final ExamDao exams;

    public ReviewService(ReviewDao reviews, QuestionDao questions, ExamDao exams) {
        this.reviews = reviews;
        this.questions = questions;
        this.exams = exams;
    }

    /** Chấm một câu ngay (chế độ ôn tập) và cập nhật tập "cần làm lại" của chính người dùng. */
    public Map<String, Object> check(long userId, long questionId, JsonElement selected) {
        Question question = usable(userId, questionId);
        double score = question.calculateScore(new AnswerInput(selected));
        reviews.recordCheck(userId, questionId, score >= 1.0);
        Map<String, Object> result = new LinkedHashMap<>(GradingService.result(question, selected, score));
        var state = reviews.find(userId, questionId);
        result.put("inReviewSet", state.isPresent());
        result.put("flagged", state.map(ReviewDao.Entry::flagged).orElse(false));
        return result;
    }

    public void setFlag(long userId, long questionId, boolean flagged) {
        if (flagged) usable(userId, questionId);
        reviews.setFlag(userId, questionId, flagged);
    }

    public List<Map<String, Object>> list(long userId) {
        List<ReviewDao.Entry> entries = reviews.list(userId);
        Map<Long, Question> byId = new HashMap<>();
        Map<Long, String> titles = new HashMap<>();
        for (Question question : questions.findByIds(entries.stream().map(ReviewDao.Entry::questionId).toList())) byId.put(question.getId(), question);
        List<Map<String, Object>> values = new ArrayList<>();
        for (ReviewDao.Entry entry : entries) {
            Question question = byId.get(entry.questionId());
            if (question == null) continue;
            Map<String, Object> value = new LinkedHashMap<>(QuestionView.of(question));
            value.put("examTitle", titles.computeIfAbsent(question.getExamId(), id -> exams.findById(id).map(com.smartexam.model.Exam::title).orElse("")));
            value.put("flagged", entry.flagged());
            value.put("wrongPending", entry.wrongPending());
            values.add(value);
        }
        return values;
    }

    private Question usable(long userId, long questionId) {
        Question question = questions.findById(questionId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy câu hỏi"));
        if (!question.isExamCopy()) throw new IllegalArgumentException("Chỉ làm được câu hỏi thuộc một đề");
        if (reviews.find(userId, questionId).isEmpty() && !exams.containsPublishedQuestion(questionId)) throw new SecurityException("Bạn không có quyền truy cập câu hỏi này");
        return question;
    }
}
