package com.smartexam.service;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.Course;
import com.smartexam.model.Topic;
import com.smartexam.util.Validator;
import java.util.List;
import java.util.Map;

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
    public void deleteCourse(long id){courses.delete(id);}
    public void updateTopic(long id,String name,int order){topics.update(id,Validator.required(name,"Tên topic"),order);}
    public void deleteTopic(long id){topics.delete(id);}
    /** Tóm tắt lý thuyết (markdown) của một chương. */
    public Map<String,Object> summary(long topicId){
        Topic topic=topics.findById(topicId).orElseThrow(()->new IllegalArgumentException("Không tìm thấy chủ đề"));
        Map<String,Object> value=new java.util.LinkedHashMap<>();value.put("topicId",topic.id());value.put("name",topic.name());value.put("markdown",topics.summary(topicId).orElse(""));return value;
    }
    public void setSummary(long topicId,String markdown){
        if(markdown!=null&&markdown.length()>TopicDao.MAX_SUMMARY_CHARS)throw new IllegalArgumentException("Tóm tắt tối đa "+TopicDao.MAX_SUMMARY_CHARS+" ký tự");
        topics.setSummary(topicId,markdown);
    }
}
