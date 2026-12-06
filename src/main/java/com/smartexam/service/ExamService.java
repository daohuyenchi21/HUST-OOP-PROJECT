package com.smartexam.service;

import com.smartexam.dao.ExamDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.Exam;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.util.Validator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ExamService {
    public record ExamView(Exam exam,List<Map<String,Object>> questions){}
    public record ExamListItem(long id,String title,String examType,int timeLimitSec,String createdAt,int questionCount,Long attemptId,Double score,Double maxScore){}
    public static final int MAX_TITLE=120;
    private record PreparedExam(String title,String type,int timeLimitSec,List<Question> questions){}
    private final ExamDao exams;private final TopicDao topics;private final Map<String,ExamGenerator> generators;
    public ExamService(ExamDao exams,TopicDao topics,ExamGenerator random,ExamGenerator topic,ExamGenerator weakness){this(exams,topics,random,topic,weakness,null);}
    public ExamService(ExamDao exams,TopicDao topics,ExamGenerator random,ExamGenerator topic,ExamGenerator weakness,ExamGenerator balanced){this.exams=exams;this.topics=topics;this.generators=balanced==null?Map.of("RANDOM",random,"TOPIC",topic,"WEAKNESS",weakness):Map.of("RANDOM",random,"TOPIC",topic,"WEAKNESS",weakness,"BALANCED",balanced);}
    public long generate(GenerationRequest raw,long studentId){
        PreparedExam prepared=prepare(raw,studentId);
        return exams.create(prepared.title(),prepared.type(),prepared.timeLimitSec(),studentId,prepared.questions());
    }
    public void regenerate(long id,GenerationRequest raw,long adminId){
        Exam exam=exams.findById(id).orElseThrow(()->new IllegalArgumentException("Không tìm thấy đề"));
        if(exam.createdBy()!=adminId||!exams.isPublished(id))throw new SecurityException("Bạn không có quyền sửa đề này");
        PreparedExam prepared=prepare(raw,adminId);
        exams.replace(id,prepared.title(),prepared.type(),prepared.timeLimitSec(),prepared.questions());
    }
    private PreparedExam prepare(GenerationRequest raw,long userId){
        int count=Validator.between(raw.count(),1,100,"Số câu");String type=Validator.oneOf(raw.examType(),"Loại đề","MIDTERM","FINAL","MIXED");String strategy=Validator.oneOf(raw.strategy(),"Chiến lược",generators.keySet().stream().sorted().toArray(String[]::new));
        int minDifficulty=Validator.between(raw.minDifficulty(),1,10,"Độ khó tối thiểu"),maxDifficulty=Validator.between(raw.maxDifficulty(),1,10,"Độ khó tối đa");
        if(minDifficulty>maxDifficulty)throw new IllegalArgumentException("Độ khó tối thiểu phải nhỏ hơn hoặc bằng độ khó tối đa");
        List<Long> topicIds=raw.topicIds()==null?List.of():raw.topicIds();if(topicIds.isEmpty())topicIds=defaultTopics(type);
        List<String> tags=raw.tags()==null?List.of():raw.tags().stream().map(v->v.toLowerCase(Locale.ROOT)).toList();int time=raw.timeLimitSec()<=0?count*90:Validator.between(raw.timeLimitSec(),60,10800,"Thời gian");
        GenerationRequest request=new GenerationRequest(count,topicIds,tags,type,strategy,time,minDifficulty,maxDifficulty);List<Question> selected=generators.get(strategy).generate(request,userId);
        String custom=raw.title()==null?"":raw.title();if(custom.length()>MAX_TITLE)throw new IllegalArgumentException("Tên đề tối đa "+MAX_TITLE+" ký tự");
        String title=custom.isEmpty()?(type.equals("MIDTERM")?"Giữa kỳ":type.equals("FINAL")?"Cuối kỳ":"Ôn tập")+" · "+count+" câu":custom;
        return new PreparedExam(title,type,time,selected);
    }
    public ExamView get(long id,long userId,boolean admin){Exam exam=exams.findById(id).orElseThrow(()->new IllegalArgumentException("Không tìm thấy đề"));if(!admin&&!exams.isPublished(id))throw new SecurityException("Bạn không có quyền xem đề này");return new ExamView(exam,exams.questions(id).stream().map(this::publicQuestion).toList());}
    public List<ExamListItem> list(long userId){return exams.findPublished(userId).stream().map(item->new ExamListItem(item.exam().id(),item.exam().title(),item.exam().examType(),item.exam().timeLimitSec(),item.exam().createdAt(),item.questionCount(),item.attemptId(),item.score(),item.maxScore())).toList();}
    private List<Long> defaultTopics(String type){List<Topic> all=topics.findAll();if(type.equals("MIDTERM"))return all.stream().filter(t->t.orderIndex()<=7).map(Topic::id).toList();if(type.equals("FINAL"))return all.stream().filter(t->t.orderIndex()>=7).map(Topic::id).toList();return all.stream().map(Topic::id).toList();}
    private Map<String,Object> publicQuestion(Question question){return QuestionView.of(question);}
}
