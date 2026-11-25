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
}
