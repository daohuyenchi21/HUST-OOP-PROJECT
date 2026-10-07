package com.smartexam.service;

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
    public long createCourse(String name){return courses.create(new Course(0,Validator.required(name,"Tên môn")));}
    public long createTopic(long courseId,String name,int order){return topics.create(new Topic(0,courseId,Validator.required(name,"Tên topic"),order));}
    public void updateCourse(long id,String name){courses.update(id,Validator.required(name,"Tên môn"));}
    public void deleteCourse(long id){courses.delete(id);}
    public void updateTopic(long id,String name,int order){topics.update(id,Validator.required(name,"Tên topic"),order);}
    public void deleteTopic(long id){topics.delete(id);}
}
