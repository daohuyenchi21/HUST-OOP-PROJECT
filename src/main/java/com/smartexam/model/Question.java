package com.smartexam.model;

import java.util.List;

public abstract class Question {
    private final long id;
    private final long topicId;
    private final String qtype;
    private final String content;
    private final int difficulty;
    private final String status;
    private final List<String> tags;
    private final String analysis;
    private final String hint;
    private final String reasoning;
    private final String solution;
    private String externalId;
    private String source;
    private Long examId;
    private Long sourceQuestionId;

    protected Question(long id, long topicId, String qtype, String content, int difficulty,
                       String status, List<String> tags, String analysis, String hint,
                       String reasoning, String solution) {
        this.id = id;
        this.topicId = topicId;
        this.qtype = qtype;
        this.content = content;
        this.difficulty = difficulty;
        this.status = status;
        this.tags = List.copyOf(tags);
        this.analysis = analysis;
        this.hint = hint;
        this.reasoning = reasoning;
        this.solution = solution;
    }

    public abstract boolean validateAnswer(AnswerInput input);
    public abstract double calculateScore(AnswerInput input);

    /** Gắn khóa ổn định (ID trong file nhập) và nguồn gốc; trả về chính đối tượng để chain. */
    public Question withProvenance(String externalId, String source) {
        this.externalId = externalId;
        this.source = source;
        return this;
    }

    /**
     * Gắn nguồn gốc bản sao: {@code examId} là đề sở hữu bản sao (null với câu thuộc ngân hàng),
     * {@code sourceQuestionId} là câu ngân hàng mà bản sao được chép từ đó (null nếu câu nguồn đã bị xóa).
     */
    public Question withOrigin(Long examId, Long sourceQuestionId) {
        this.examId = examId;
        this.sourceQuestionId = sourceQuestionId;
        return this;
    }

    public long getId() { return id; }
    public long getTopicId() { return topicId; }
    public String getQtype() { return qtype; }
    public String getContent() { return content; }
    public int getDifficulty() { return difficulty; }
    public String getStatus() { return status; }
    public List<String> getTags() { return tags; }
    public String getAnalysis() { return analysis; }
    public String getHint() { return hint; }
    public String getReasoning() { return reasoning; }
    public String getSolution() { return solution; }
    public String getExternalId() { return externalId; }
    public String getSource() { return source; }
    public Long getExamId() { return examId; }
    public Long getSourceQuestionId() { return sourceQuestionId; }
    /** Bản sao thuộc một đề (không nằm trong ngân hàng). */
    public boolean isExamCopy() { return examId != null; }
}
