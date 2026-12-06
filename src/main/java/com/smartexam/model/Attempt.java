package com.smartexam.model;

/** {@code kind}: {@code EXAM} là lượt thi một đề; {@code REVIEW} là một lần làm tập "câu hỏi cần làm lại" (thuộc đề chứa riêng của học viên). */
public record Attempt(long id, long examId, long studentId, double score, double maxScore,
                      String startedAt, String submittedAt, String kind) {
    public static final String EXAM = "EXAM";
    public static final String REVIEW = "REVIEW";

    public Attempt(long id, long examId, long studentId, double score, double maxScore, String startedAt, String submittedAt) {
        this(id, examId, studentId, score, maxScore, startedAt, submittedAt, EXAM);
    }

    public boolean isReview() { return REVIEW.equals(kind); }

    /** Dạng cũ chưa có điểm tối đa (maxScore = 0 nghĩa là chưa biết). */
    public Attempt(long id, long examId, long studentId, double score, String startedAt, String submittedAt) {
        this(id, examId, studentId, score, 0, startedAt, submittedAt);
    }
}
