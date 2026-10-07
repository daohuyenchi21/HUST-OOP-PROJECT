package com.smartexam.service;

import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class QuestionService {
    public record ImportReport(int imported,List<Long> ids,List<ExtractionResult.ImportError> errors){}
    private static final Map<String,String> TOPIC_ALIASES=Map.of(
        "OOP-02-DongGoi","OOP-03-TruuTuongDongGoi",
        "OOP-03-KeThua","OOP-06-KetTapKeThua"
    );
    private final QuestionDao questions;private final TopicDao topics;private final ExtractorFactory extractors;
    public QuestionService(QuestionDao questions,TopicDao topics,ExtractorFactory extractors){this.questions=questions;this.topics=topics;this.extractors=extractors;}
    public ImportReport importContent(String filename,String content){
        ExtractionResult extracted=(filename==null?extractors.forContent(content):extractors.forFilename(filename)).extract(content);
        List<Question> valid=new ArrayList<>();List<ExtractionResult.ImportError> errors=new ArrayList<>(extracted.errors());int block=0;
        for(QuestionDraft draft:extracted.questions()){block++;try{valid.add(toQuestion(draft,"PENDING"));}catch(RuntimeException exception){errors.add(new ExtractionResult.ImportError(block,exception.getMessage()));}}
        List<Long> ids=questions.createAll(valid);return new ImportReport(ids.size(),ids,errors);
    }
    public List<Question> search(Long topicId,String status,String type,String tag){return questions.search(topicId,status,type,tag);}
    public void approve(long id){questions.setStatus(id,"APPROVED");}
    public void update(long id,String json){
        Question current=questions.findById(id).orElseThrow(()->new IllegalArgumentException("Không tìm thấy câu hỏi"));
        ExtractionResult result=new JsonExtractor().extract("{\"questions\":["+json+"]}");
        if(result.questions().size()!=1){String reason=result.errors().isEmpty()?"Dữ liệu câu hỏi không hợp lệ":result.errors().get(0).reason();throw new IllegalArgumentException(reason);}
        questions.replace(id,toQuestion(result.questions().get(0),current.getStatus()));
    }
    public void delete(long id){questions.delete(id);}
    public long pendingCount(){return questions.countByStatus("PENDING");}
    public long approvedCount(){return questions.countByStatus("APPROVED");}
    private Question toQuestion(QuestionDraft draft,String status){
        String topicName=TOPIC_ALIASES.getOrDefault(draft.topic(),draft.topic());long topicId=topics.findByName(topicName).orElseThrow(()->new IllegalArgumentException("Topic không tồn tại: "+draft.topic())).id();
        if("MCQ".equals(draft.type())){
            List<MultipleChoiceQuestion.Option> values=draft.options().stream().map(v->new MultipleChoiceQuestion.Option(v.text(),v.correct(),v.explanation())).toList();
            return new MultipleChoiceQuestion(0,topicId,draft.content(),draft.difficulty(),status,draft.tags(),draft.analysis(),draft.hint(),draft.reasoning(),draft.solution(),values);
        }
        List<TrueFalseQuestion.Statement> values=draft.options().stream().map(v->new TrueFalseQuestion.Statement(v.text(),v.correct(),v.explanation())).toList();
        return new TrueFalseQuestion(0,topicId,draft.content(),draft.difficulty(),status,draft.tags(),draft.analysis(),draft.hint(),draft.reasoning(),draft.solution(),values);
    }
}
