package com.smartexam.service;

import com.smartexam.dao.QuestionDao;
import com.smartexam.exception.NotEnoughQuestionsException;
import com.smartexam.model.Question;
import java.util.List;
import java.util.Random;

/** Ưu tiên câu theo thứ tự topic mà Admin đã chọn. */
public final class TopicExamGenerator implements ExamGenerator {
    private final QuestionDao questions;
    private final Random random = new Random();

    public TopicExamGenerator(QuestionDao questions) { this.questions = questions; }

    @Override
    public List<Question> generate(GenerationRequest request) throws NotEnoughQuestionsException {
        return GenerationSupport.candidates(questions, request, random,
                GenerationSupport.balancedTopicOrder(request.topicIds()));
    }
}
