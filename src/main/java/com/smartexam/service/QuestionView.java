package com.smartexam.service;

import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;

import java.util.LinkedHashMap;
import java.util.Map;

/** Dạng câu hỏi gửi cho người làm bài: không có đáp án và lời giải. */
final class QuestionView {
    private QuestionView() {}

    /** Rút gọn đề bài để xem nhanh: khối mã thành "‹mã›", gộp khoảng trắng, cắt bớt. */
    static String preview(String content, int max) {
        String text = (content == null ? "" : content).replaceAll("(?s)```[^\\n]*\\n.*?\\n?```", " ‹mã› ").replaceAll("\\s+", " ").strip();
        return text.length() > max ? text.substring(0, max - 1) + "…" : text;
    }

    static Map<String, Object> of(Question question) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", question.getId());
        value.put("topicId", question.getTopicId());
        if (question.getExamId() != null) value.put("examId", question.getExamId());
        value.put("qtype", question.getQtype());
        value.put("content", question.getContent());
        value.put("difficulty", question.getDifficulty());
        value.put("tags", question.getTags());
        if (question instanceof MultipleChoiceQuestion mcq) value.put("options", mcq.getOptions().stream().map(MultipleChoiceQuestion.Option::text).toList());
        else if (question instanceof TrueFalseQuestion tf) value.put("statements", tf.getStatements().stream().map(TrueFalseQuestion.Statement::text).toList());
        return value;
    }
}
