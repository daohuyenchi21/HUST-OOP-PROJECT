package com.smartexam.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.AttemptDao.ScoredAnswer;
import com.smartexam.model.AnswerInput;
import com.smartexam.model.AttemptState;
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
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import com.google.gson.JsonParser;

public final class GradingService {
    public record SubmittedAnswer(long questionId,JsonElement selected){}
    /** {@code report}: báo cáo ngắn của một lần làm lại tập câu hỏi (null với lượt thi thường). */
    public record Submission(Attempt attempt,double maxScore,List<Map<String,Object>> results,Map<String,Object> report){
        public Submission(Attempt attempt,double maxScore,List<Map<String,Object>> results){this(attempt,maxScore,results,null);}
        public Submission withReport(Map<String,Object> value){return new Submission(attempt,maxScore,results,value);}
    }
    private final ExamDao exams;private final AttemptDao attempts;
    public GradingService(ExamDao exams,AttemptDao attempts){this.exams=exams;this.attempts=attempts;}
    public Map<String,Object> start(long examId,long studentId){
        Exam exam=exams.findById(examId).orElseThrow(()->new IllegalArgumentException("Không tìm thấy đề"));if(!exams.isPublished(examId))throw new SecurityException("Bạn không có quyền làm đề này");
        AttemptState state=attempts.startExam(examId,studentId,exam.timeLimitSec());
        Map<String,Object> value=new LinkedHashMap<>();value.put("attemptId",state.id());value.put("startedAt",state.startedAt());value.put("expiresAt",state.expiresAt());value.put("serverNow",Instant.now().toString());value.put("timeLimitSec",exam.timeLimitSec());return value;
    }
    public Submission submit(long examId,long studentId,List<SubmittedAnswer> submitted){return submit(examId,studentId,submitted,false);}
    public Submission submit(long examId,long studentId,List<SubmittedAnswer> submitted,boolean requireStarted){
        exams.findById(examId).orElseThrow(()->new IllegalArgumentException("Không tìm thấy đề"));if(!exams.isPublished(examId))throw new SecurityException("Bạn không có quyền nộp đề này");
        Optional<AttemptState> open=attempts.findInProgress(studentId,examId);
        if(requireStarted&&open.isEmpty())throw new IllegalArgumentException("Hãy bắt đầu bài thi trước khi nộp");
        if(open.isPresent()&&Instant.now().isAfter(Instant.parse(open.get().expiresAt()).plusSeconds(AttemptDao.GRACE_SECONDS))){attempts.markExpired(open.get().id());throw new ExamExpiredException("Đã hết giờ làm bài");}
        Map<Long,JsonElement> inputs=new HashMap<>();if(submitted!=null)for(SubmittedAnswer answer:submitted)inputs.put(answer.questionId(),answer.selected());
        List<AttemptDao.ScoredAnswer> scored=new ArrayList<>();List<Map<String,Object>> results=new ArrayList<>();List<Question> questions=exams.questions(examId);
        for(Question question:questions){JsonElement selected=inputs.getOrDefault(question.getId(),JsonNull.INSTANCE);double score=question.calculateScore(new AnswerInput(selected));scored.add(new AttemptDao.ScoredAnswer(question.getId(),selected.toString(),score));results.add(result(question,selected,score));}
        Attempt attempt=open.isPresent()?attempts.finish(open.get(),scored):attempts.create(examId,studentId,scored);return new Submission(attempt,attempt.maxScore()>0?attempt.maxScore():questions.size(),results);
    }
    /**
     * Dựng lại kết quả của lượt đã nộp từ chính các câu mà lượt đó đã trả lời (bản sao tại thời điểm làm bài),
     * không dựa vào danh sách câu hiện tại của đề, nên sửa hoặc xóa câu trong đề về sau không làm đổi kết quả cũ.
     */
    public Submission review(long attemptId,long userId,boolean admin){
        Attempt attempt=attempts.findById(attemptId).filter(a->a.submittedAt()!=null).orElseThrow(()->new IllegalArgumentException("Không tìm thấy lượt làm bài"));
        if(!admin&&attempt.studentId()!=userId)throw new SecurityException("Bạn không có quyền xem kết quả này");
        List<Answer> stored=attempts.answers(attemptId);
        Map<Long,Question> byId=new HashMap<>();for(Question question:exams.questionsByIds(stored.stream().map(Answer::questionId).toList()))byId.put(question.getId(),question);
        List<Map<String,Object>> results=new ArrayList<>();
        for(Answer answer:stored){Question question=byId.get(answer.questionId());if(question==null)continue;results.add(result(question,JsonParser.parseString(answer.selected()),answer.score()));}
        return new Submission(attempt,attempt.maxScore()>0?attempt.maxScore():results.size(),results);
    }
    static Map<String,Object> result(Question question,JsonElement selected,double score){Map<String,Object> value=new LinkedHashMap<>();value.put("questionId",question.getId());value.put("content",question.getContent());value.put("qtype",question.getQtype());value.put("selected",selected);value.put("score",score);value.put("analysis",question.getAnalysis());value.put("hint",question.getHint());value.put("reasoning",question.getReasoning());value.put("solution",question.getSolution());if(question instanceof MultipleChoiceQuestion mcq){value.put("options",mcq.getOptions().stream().map(MultipleChoiceQuestion.Option::text).toList());value.put("correctAnswer",mcq.getCorrectIndex());value.put("explanations",mcq.getOptions().stream().map(MultipleChoiceQuestion.Option::explanation).toList());}else if(question instanceof TrueFalseQuestion tf){value.put("options",tf.getStatements().stream().map(TrueFalseQuestion.Statement::text).toList());value.put("correctAnswer",tf.getStatements().stream().map(TrueFalseQuestion.Statement::answer).toList());value.put("explanations",tf.getStatements().stream().map(TrueFalseQuestion.Statement::explanation).toList());}return value;}
}
