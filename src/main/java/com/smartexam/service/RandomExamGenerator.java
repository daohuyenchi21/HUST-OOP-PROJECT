package com.smartexam.service;

import com.smartexam.dao.QuestionDao;
import com.smartexam.exception.NotEnoughQuestionsException;
import com.smartexam.model.Question;
import java.util.List;
import java.util.Random;

/** Chọn ngẫu nhiên trong các câu đã duyệt, giữ tỷ lệ 65% MCQ / 35% TF. */
public final class RandomExamGenerator implements ExamGenerator {
    private final QuestionDao questions;
    private final Random random = new Random();

    public RandomExamGenerator(QuestionDao questions) { this.questions = questions; }

    @Override
    public List<Question> generate(GenerationRequest request) throws NotEnoughQuestionsException {
        return GenerationSupport.candidates(questions, request, random, null);
    }
}
