package com.smartexam.service;

import com.smartexam.dao.QuestionDao;
import com.smartexam.model.Question;
import java.util.List;
import java.util.Random;

public final class TopicExamGenerator implements ExamGenerator {
    private final QuestionDao questions;private final Random random=new Random();
    public TopicExamGenerator(QuestionDao questions){this.questions=questions;}
    @Override public List<Question> generate(GenerationRequest request,long studentId){return GenerationSupport.candidates(questions,request,random,GenerationSupport.balancedTopicOrder(request.topicIds()));}
}
