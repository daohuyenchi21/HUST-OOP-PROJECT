package com.smartexam.dao;

import com.smartexam.model.Attempt;
import com.smartexam.model.AttemptState;
import com.smartexam.model.LearningProgress;
import com.smartexam.model.TagProgress;
import com.smartexam.model.Answer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AttemptDao {
    public record ScoredAnswer(long questionId, String selected, double score) {}
    public static final long GRACE_SECONDS = 30;
    private final Database database;
    public AttemptDao(Database database){this.database=database;}

    public Attempt create(long examId,long studentId,List<ScoredAnswer> answers){
        return database.transaction(c->{
            Attempt attempt=insertSubmitted(c,examId,studentId,answers,Attempt.EXAM);
            ReviewDao.applyResults(c,studentId,answers);
            return attempt;
        });
    }

    /** Lưu một lần làm tập "câu hỏi cần làm lại" như một lượt đã nộp: câu đúng rời tập, câu sai ở lại (s0 = s1). */
    public Attempt createReview(long studentId,long containerExamId,List<ScoredAnswer> answers){
        return database.transaction(c->{
            Attempt attempt=insertSubmitted(c,containerExamId,studentId,answers,Attempt.REVIEW);
            ReviewDao.applyReviewRun(c,studentId,answers);
            return attempt;
        });
    }

    private static Attempt insertSubmitted(Connection c,long examId,long studentId,List<ScoredAnswer> answers,String kind)throws SQLException{
        String now=Instant.now().toString();double total=answers.stream().mapToDouble(ScoredAnswer::score).sum();long id;
        try(PreparedStatement s=c.prepareStatement("INSERT INTO attempts(exam_id,student_id,score,max_score,started_at,submitted_at,kind) VALUES(?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
            s.setLong(1,examId);s.setLong(2,studentId);s.setDouble(3,total);s.setDouble(4,answers.size());s.setString(5,now);s.setString(6,now);s.setString(7,kind);s.executeUpdate();
            try(ResultSet r=s.getGeneratedKeys()){r.next();id=r.getLong(1);}
        }
        try(PreparedStatement s=c.prepareStatement("INSERT INTO answers(attempt_id,question_id,selected,score) VALUES(?,?,?,?)")){for(ScoredAnswer answer:answers){s.setLong(1,id);s.setLong(2,answer.questionId());s.setString(3,answer.selected());s.setDouble(4,answer.score());s.addBatch();}s.executeBatch();}
        return new Attempt(id,examId,studentId,total,answers.size(),now,now,kind);
    }

    /** Số lần học viên làm sai câu này (tính cả các bản sao cùng câu nguồn ở các đề khác), dùng cho báo cáo. */
    public int timesWrong(long studentId,long questionId){
        return database.use(c->{
            try(PreparedStatement s=c.prepareStatement("SELECT COUNT(*) FROM answers a JOIN attempts t ON t.id=a.attempt_id JOIN questions q ON q.id=a.question_id "
                +"WHERE t.student_id=? AND a.score<1 AND (q.id=? OR (q.source_question_id IS NOT NULL AND q.source_question_id=(SELECT COALESCE(source_question_id,id) FROM questions WHERE id=?)))")){
                s.setLong(1,studentId);s.setLong(2,questionId);s.setLong(3,questionId);
                try(ResultSet r=s.executeQuery()){r.next();return r.getInt(1);}
            }
        });
    }

    /** Lượt làm lại đã nộp ngay trước lượt {@code beforeId} của học viên (để so sánh xu hướng), nếu có. */
    public Optional<Attempt> previousReview(long studentId,long beforeId){return previousReview(studentId,beforeId,null);}

    /** Như trên nhưng chỉ xét các lượt làm lại của một môn (môn của đề chứa, hoặc môn của câu đầu tiên với lượt cũ). */
    public Optional<Attempt> previousReview(long studentId,long beforeId,Long courseId){
        return database.use(c->{
            String sql="SELECT t.* FROM attempts t JOIN exams e ON e.id=t.exam_id WHERE t.student_id=? AND t.kind='REVIEW' AND t.status='SUBMITTED' AND t.id<? "
                +(courseId==null?"":"AND COALESCE(e.course_id,(SELECT tp.course_id FROM answers a JOIN questions q ON q.id=a.question_id JOIN topics tp ON tp.id=q.topic_id WHERE a.attempt_id=t.id ORDER BY a.id LIMIT 1))=? ")
                +"ORDER BY t.id DESC LIMIT 1";
            try(PreparedStatement s=c.prepareStatement(sql)){
                s.setLong(1,studentId);s.setLong(2,beforeId);if(courseId!=null)s.setLong(3,courseId);
                try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(map(r)):Optional.<Attempt>empty();}
            }
        });
    }

    private static Attempt map(ResultSet r)throws SQLException{return new Attempt(r.getLong("id"),r.getLong("exam_id"),r.getLong("student_id"),r.getDouble("score"),r.getDouble("max_score"),r.getString("started_at"),r.getString("submitted_at"),r.getString("kind"));}

    public Optional<AttemptState> findInProgress(long studentId,long examId){return database.use(c->findOpen(c,studentId,examId));}

    private Optional<AttemptState> findOpen(Connection c,long studentId,long examId)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("SELECT * FROM attempts WHERE student_id=? AND exam_id=? AND status='IN_PROGRESS' ORDER BY id DESC LIMIT 1")){
            s.setLong(1,studentId);s.setLong(2,examId);
            try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(state(r)):Optional.<AttemptState>empty();}
        }
    }

    private static AttemptState state(ResultSet r)throws SQLException{return new AttemptState(r.getLong("id"),r.getLong("exam_id"),r.getLong("student_id"),r.getString("status"),r.getString("started_at"),r.getString("expires_at"));}

    /** Bắt đầu (hoặc tiếp tục) lượt thi tính giờ; mốc hết hạn do server giữ. */
    public AttemptState startExam(long examId,long studentId,int limitSec){
        return database.transaction(c->{
            Instant now=Instant.now();
            Optional<AttemptState> open=findOpen(c,studentId,examId);
            if(open.isPresent()){
                if(Instant.parse(open.get().expiresAt()).plusSeconds(GRACE_SECONDS).isAfter(now))return open.get();
                markExpired(c,open.get().id());
            }
            Instant expires=now.plusSeconds(limitSec);long id;
            try(PreparedStatement s=c.prepareStatement("INSERT INTO attempts(exam_id,student_id,score,started_at,submitted_at,status,expires_at) VALUES(?,?,0,?,NULL,'IN_PROGRESS',?)",Statement.RETURN_GENERATED_KEYS)){
                s.setLong(1,examId);s.setLong(2,studentId);s.setString(3,now.toString());s.setString(4,expires.toString());s.executeUpdate();
                try(ResultSet r=s.getGeneratedKeys()){r.next();id=r.getLong(1);}
            }
            return new AttemptState(id,examId,studentId,"IN_PROGRESS",now.toString(),expires.toString());
        });
    }

    public void markExpired(long attemptId){database.use(c->{markExpired(c,attemptId);return null;});}

    private static void markExpired(Connection c,long attemptId)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("UPDATE attempts SET status='EXPIRED' WHERE id=? AND status='IN_PROGRESS'")){s.setLong(1,attemptId);s.executeUpdate();}
    }

    public Attempt finish(AttemptState state,List<ScoredAnswer> answers){
        return database.transaction(c->{
            String now=Instant.now().toString();double total=answers.stream().mapToDouble(ScoredAnswer::score).sum();
            try(PreparedStatement s=c.prepareStatement("UPDATE attempts SET score=?,max_score=?,submitted_at=?,status='SUBMITTED' WHERE id=? AND student_id=? AND status='IN_PROGRESS'")){
                s.setDouble(1,total);s.setDouble(2,answers.size());s.setString(3,now);s.setLong(4,state.id());s.setLong(5,state.studentId());
                if(s.executeUpdate()!=1)throw new IllegalArgumentException("Lượt làm bài không còn hiệu lực");
            }
            try(PreparedStatement s=c.prepareStatement("INSERT INTO answers(attempt_id,question_id,selected,score) VALUES(?,?,?,?)")){for(ScoredAnswer answer:answers){s.setLong(1,state.id());s.setLong(2,answer.questionId());s.setString(3,answer.selected());s.setDouble(4,answer.score());s.addBatch();}s.executeBatch();}
            ReviewDao.applyResults(c,state.studentId(),answers);
            return new Attempt(state.id(),state.examId(),state.studentId(),total,answers.size(),state.startedAt(),now);
        });
    }

    public List<Attempt> history(long studentId){return database.use(c->{List<Attempt> values=new ArrayList<>();try(PreparedStatement s=c.prepareStatement("SELECT * FROM attempts WHERE student_id=? AND status='SUBMITTED' ORDER BY submitted_at DESC")){s.setLong(1,studentId);try(ResultSet r=s.executeQuery()){while(r.next())values.add(new Attempt(r.getLong("id"),r.getLong("exam_id"),r.getLong("student_id"),r.getDouble("score"),r.getDouble("max_score"),r.getString("started_at"),r.getString("submitted_at"),r.getString("kind")));}}return values;});}

    public Optional<Attempt> findById(long id){return database.use(c->{try(PreparedStatement s=c.prepareStatement("SELECT * FROM attempts WHERE id=?")){s.setLong(1,id);try(ResultSet r=s.executeQuery()){return r.next()?Optional.of(new Attempt(r.getLong("id"),r.getLong("exam_id"),r.getLong("student_id"),r.getDouble("score"),r.getDouble("max_score"),r.getString("started_at"),r.getString("submitted_at"),r.getString("kind"))):Optional.empty();}}});}

    public List<Answer> answers(long attemptId){return database.use(c->{List<Answer> values=new ArrayList<>();try(PreparedStatement s=c.prepareStatement("SELECT * FROM answers WHERE attempt_id=? ORDER BY id")){s.setLong(1,attemptId);try(ResultSet r=s.executeQuery()){while(r.next())values.add(new Answer(r.getLong("id"),r.getLong("attempt_id"),r.getLong("question_id"),r.getString("selected"),r.getDouble("score")));}}return values;});}

    public List<LearningProgress> progress(long studentId){return database.use(c->{
        List<LearningProgress> values=new ArrayList<>();
        String sql="SELECT t.id,t.name,COALESCE(SUM(a.score),0) earned,COUNT(a.id) possible FROM topics t LEFT JOIN questions q ON q.topic_id=t.id LEFT JOIN answers a ON a.question_id=q.id AND a.attempt_id IN (SELECT id FROM attempts WHERE student_id=?) GROUP BY t.id,t.name,t.order_index ORDER BY t.order_index";
        try(PreparedStatement s=c.prepareStatement(sql)){s.setLong(1,studentId);try(ResultSet r=s.executeQuery()){while(r.next()){double earned=r.getDouble("earned"),possible=r.getDouble("possible");values.add(new LearningProgress(r.getLong("id"),r.getString("name"),earned,possible,possible==0?0:earned/possible));}}}
        return values;
    });}

    public List<TagProgress> tagProgress(long studentId){return database.use(c->{
        List<TagProgress> values=new ArrayList<>();String sql="SELECT t.id,t.name,t.type,COALESCE(SUM(a.score),0) earned,COUNT(a.id) possible FROM tags t LEFT JOIN question_tags qt ON qt.tag_id=t.id LEFT JOIN answers a ON a.question_id=qt.question_id AND a.attempt_id IN (SELECT id FROM attempts WHERE student_id=?) GROUP BY t.id,t.name,t.type ORDER BY t.type,t.name";
        try(PreparedStatement s=c.prepareStatement(sql)){s.setLong(1,studentId);try(ResultSet r=s.executeQuery()){while(r.next()){double earned=r.getDouble("earned"),possible=r.getDouble("possible");values.add(new TagProgress(r.getLong("id"),r.getString("name"),r.getString("type"),earned,possible,possible==0?0:earned/possible));}}}return values;
    });}
}
