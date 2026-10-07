package com.smartexam.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.ExamDao;
import com.smartexam.model.AnswerInput;
import com.smartexam.model.Answer;
import com.smartexam.model.Attempt;
import com.smartexam.model.Exam;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.google.gson.JsonParser;

public final class GradingService {
    public record SubmittedAnswer(long questionId,JsonElement selected){}
    public record Submission(Attempt attempt,double maxScore,List<Map<String,Object>> results){}
    private final ExamDao exams;private final AttemptDao attempts;
    public GradingService(ExamDao exams,AttemptDao attempts){this.exams=exams;this.attempts=attempts;}
    public Submission submit(long examId,long studentId,List<SubmittedAnswer> submitted){
        exams.findById(examId).orElseThrow(()->new IllegalArgumentException("Không tìm thấy đề"));if(!exams.isPublished(examId))throw new SecurityException("Bạn không có quyền nộp đề này");
        Map<Long,JsonElement> inputs=new HashMap<>();if(submitted!=null)for(SubmittedAnswer answer:submitted)inputs.put(answer.questionId(),answer.selected());
        List<AttemptDao.ScoredAnswer> scored=new ArrayList<>();List<Map<String,Object>> results=new ArrayList<>();List<Question> questions=exams.questions(examId);
        for(Question question:questions){JsonElement selected=inputs.getOrDefault(question.getId(),JsonNull.INSTANCE);double score=question.calculateScore(new AnswerInput(selected));scored.add(new AttemptDao.ScoredAnswer(question.getId(),selected.toString(),score));results.add(result(question,selected,score));}
        Attempt attempt=attempts.create(examId,studentId,scored);return new Submission(attempt,questions.size(),results);
    }
    public Submission review(long attemptId,long userId,boolean admin){Attempt attempt=attempts.findById(attemptId).orElseThrow(()->new IllegalArgumentException("Không tìm thấy lượt làm bài"));if(!admin&&attempt.studentId()!=userId)throw new SecurityException("Bạn không có quyền xem kết quả này");Map<Long,Answer> stored=new HashMap<>();for(Answer answer:attempts.answers(attemptId))stored.put(answer.questionId(),answer);List<Question> questions=exams.questions(attempt.examId());List<Map<String,Object>> results=new ArrayList<>();for(Question question:questions){Answer answer=stored.get(question.getId());JsonElement selected=answer==null?JsonNull.INSTANCE:JsonParser.parseString(answer.selected());results.add(result(question,selected,answer==null?0:answer.score()));}return new Submission(attempt,questions.size(),results);}
    private Map<String,Object> result(Question question,JsonElement selected,double score){Map<String,Object> value=new LinkedHashMap<>();value.put("questionId",question.getId());value.put("content",question.getContent());value.put("qtype",question.getQtype());value.put("selected",selected);value.put("score",score);value.put("analysis",question.getAnalysis());value.put("hint",question.getHint());value.put("reasoning",question.getReasoning());value.put("solution",question.getSolution());if(question instanceof MultipleChoiceQuestion mcq){value.put("correctAnswer",mcq.getCorrectIndex());value.put("explanations",mcq.getOptions().stream().map(MultipleChoiceQuestion.Option::explanation).toList());}else if(question instanceof TrueFalseQuestion tf){value.put("correctAnswer",tf.getStatements().stream().map(TrueFalseQuestion.Statement::answer).toList());value.put("explanations",tf.getStatements().stream().map(TrueFalseQuestion.Statement::explanation).toList());}return value;}
}
