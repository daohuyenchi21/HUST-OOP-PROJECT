package com.smartexam.service;

import com.smartexam.exception.ResourceInUseException;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.Course;
import com.smartexam.model.Topic;
import com.smartexam.util.Validator;
import java.util.List;

public final class CourseService {
    private final CourseDao courses;private final TopicDao topics;
    public CourseService(CourseDao courses,TopicDao topics){this.courses=courses;this.topics=topics;}
    public List<Course> courses(){return courses.findAll();}
    public List<Topic> topics(Long courseId){return topics.findByCourse(courseId);}
    public long createCourse(String code,String name){
        String cleanName=Validator.required(name,"Tên môn");
        String cleanCode=code==null||code.isBlank()?deriveCode(cleanName):validCode(code);
        ensureCodeFree(cleanCode,0);
        return courses.create(new Course(0,cleanCode,cleanName));
    }
    public long createTopic(long courseId,String name,int order){return topics.create(new Topic(0,courseId,Validator.required(name,"Tên topic"),order));}
    public void updateCourse(long id,String code,String name){
        Course current=courses.findById(id).orElseThrow(()->new IllegalArgumentException("Không tìm thấy môn học"));
        String cleanCode=code==null||code.isBlank()?current.code():validCode(code);
        ensureCodeFree(cleanCode,id);
        courses.update(id,cleanCode,Validator.required(name,"Tên môn"));
    }
    private String validCode(String code){
        String value=code.trim();
        if(!value.matches("[A-Za-z0-9_-]{1,20}"))throw new IllegalArgumentException("Mã môn chỉ gồm chữ, số, '_' hoặc '-' (tối đa 20 ký tự)");
        return value;
    }
    private String deriveCode(String name){
        String code=com.smartexam.util.CourseCode.derive(name);
        if(code.isEmpty())throw new IllegalArgumentException("Không suy ra được mã môn từ tên, hãy nhập mã môn");
        return code;
    }
    private void ensureCodeFree(String code,long selfId){
        courses.findByCode(code).filter(other->other.id()!=selfId).ifPresent(other->{throw new IllegalArgumentException("Mã môn '"+code+"' đã được dùng cho "+other.name());});
    }
    /** Không xoá môn còn câu hỏi nằm trong đề: xoá sẽ làm mất đề thi và bài làm cũ. */
    public void deleteCourse(long id){
        int used=courses.countExamQuestions(id);
        if(used>0)throw new ResourceInUseException("Môn học có "+used+" câu hỏi đang nằm trong đề thi, không thể xoá","courseId="+id);
        courses.delete(id);
    }
    public void updateTopic(long id,String name,int order){topics.update(id,Validator.required(name,"Tên topic"),order);}
    /** Không xoá topic còn câu hỏi nằm trong đề. */
    public void deleteTopic(long id){
        int used=topics.countExamQuestions(id);
        if(used>0)throw new ResourceInUseException("Topic có "+used+" câu hỏi đang nằm trong đề thi, không thể xoá","topicId="+id);
        topics.delete(id);
    }
}
