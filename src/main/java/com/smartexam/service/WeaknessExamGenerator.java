package com.smartexam.service;

import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.model.LearningProgress;
import com.smartexam.model.Question;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class WeaknessExamGenerator implements ExamGenerator {
    private final QuestionDao questions;private final AttemptDao attempts;private final Random random=new Random();
    public WeaknessExamGenerator(QuestionDao questions,AttemptDao attempts){this.questions=questions;this.attempts=attempts;}
    @Override public List<Question> generate(GenerationRequest request,long studentId){
        Map<Long,Double> mastery=new HashMap<>();for(LearningProgress progress:attempts.progress(studentId))mastery.put(progress.topicId(),progress.mastery());
        Comparator<Question> weakest=Comparator.comparingDouble(q->mastery.getOrDefault(q.getTopicId(),0.0));
        return GenerationSupport.candidates(questions,request,random,weakest);
    }
}
