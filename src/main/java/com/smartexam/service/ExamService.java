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
    public record ExamListItem(long id,String title,String examType,int timeLimitSec,String createdAt,int questionCount,Long attemptId,Double score,Double maxScore,Long courseId){}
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
        long courseId=resolveCourse(raw);List<Topic> courseTopics=topics.findByCourse(courseId);
        List<Long> topicIds=raw.topicIds()==null?List.of():raw.topicIds();
        if(topicIds.isEmpty())topicIds=defaultTopics(type,courseTopics);
        else{java.util.Set<Long> allowed=courseTopics.stream().map(Topic::id).collect(java.util.stream.Collectors.toSet());for(Long id:topicIds)if(!allowed.contains(id))throw new IllegalArgumentException("Chủ đề "+id+" không thuộc môn đã chọn");}
        List<String> tags=raw.tags()==null?List.of():raw.tags().stream().map(v->v.toLowerCase(Locale.ROOT)).toList();int time=raw.timeLimitSec()<=0?count*90:Validator.between(raw.timeLimitSec(),60,10800,"Thời gian");
        GenerationRequest request=new GenerationRequest(count,topicIds,tags,type,strategy,time,minDifficulty,maxDifficulty,null,courseId);List<Question> selected=generators.get(strategy).generate(request,userId);
        String custom=raw.title()==null?"":raw.title();if(custom.length()>MAX_TITLE)throw new IllegalArgumentException("Tên đề tối đa "+MAX_TITLE+" ký tự");
        String title=custom.isEmpty()?(type.equals("MIDTERM")?"Giữa kỳ":type.equals("FINAL")?"Cuối kỳ":"Ôn tập")+" · "+count+" câu":custom;
        return new PreparedExam(title,type,time,selected);
    }
    public ExamView get(long id,long userId,boolean admin){Exam exam=exams.findById(id).orElseThrow(()->new IllegalArgumentException("Không tìm thấy đề"));if(!admin&&!exams.isPublished(id))throw new SecurityException("Bạn không có quyền xem đề này");return new ExamView(exam,exams.questions(id).stream().map(this::publicQuestion).toList());}
    public List<ExamListItem> list(long userId){return exams.findPublished(userId).stream().map(item->new ExamListItem(item.exam().id(),item.exam().title(),item.exam().examType(),item.exam().timeLimitSec(),item.exam().createdAt(),item.questionCount(),item.attemptId(),item.score(),item.maxScore(),item.exam().courseId())).toList();}
    /** Môn của đề: theo {@code courseId}, nếu không có thì theo các chủ đề đã chọn, nếu không có nữa thì môn duy nhất của hệ thống. Một đề chỉ thuộc một môn. */
    private long resolveCourse(GenerationRequest raw){
        if(raw.courseId()!=null){if(topics.findByCourse(raw.courseId()).isEmpty())throw new IllegalArgumentException("Môn học không tồn tại hoặc chưa có chủ đề");return raw.courseId();}
        java.util.Set<Long> courses=new java.util.LinkedHashSet<>();
        List<Long> chosen=raw.topicIds()==null?List.of():raw.topicIds();
        if(!chosen.isEmpty()){for(Long id:chosen)courses.add(topics.findById(id).orElseThrow(()->new IllegalArgumentException("Không tìm thấy chủ đề "+id)).courseId());
            if(courses.size()>1)throw new IllegalArgumentException("Một đề chỉ được lấy câu của một môn học");return courses.iterator().next();}
        for(Topic topic:topics.findAll())courses.add(topic.courseId());
        if(courses.size()==1)return courses.iterator().next();
        throw new IllegalArgumentException("Hãy chọn môn học trước khi tạo đề");
    }
    private List<Long> defaultTopics(String type,List<Topic> all){if(type.equals("MIDTERM"))return all.stream().filter(t->t.orderIndex()<=7).map(Topic::id).toList();if(type.equals("FINAL"))return all.stream().filter(t->t.orderIndex()>=7).map(Topic::id).toList();return all.stream().map(Topic::id).toList();}
    private Map<String,Object> publicQuestion(Question question){return QuestionView.of(question);}
}
