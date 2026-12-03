package com.smartexam.service;

import com.smartexam.dao.QuestionDao;
import com.smartexam.model.Question;
import java.util.ArrayList;
import java.util.List;

/** Chiến lược "Cân bằng": rải đều chủ đề và bám tỷ lệ độ khó dễ/vừa/khó 35/50/15 (cùng bộ chọn với tools/make_exams). */
public final class BalancedExamGenerator implements ExamGenerator {
    private final QuestionDao questions;
    public BalancedExamGenerator(QuestionDao questions) { this.questions = questions; }
    @Override public List<Question> generate(GenerationRequest request, long studentId) {
        List<Question> pool = new ArrayList<>(questions.approvedCandidates(request.topicIds(), request.tags(), "MCQ", request.minDifficulty(), request.maxDifficulty()));
        pool.addAll(questions.approvedCandidates(request.topicIds(), request.tags(), "TF", request.minDifficulty(), request.maxDifficulty()));
        return new BlueprintExamSelector(System.nanoTime()).next(pool, request.count(), 0.65);
    }
}
