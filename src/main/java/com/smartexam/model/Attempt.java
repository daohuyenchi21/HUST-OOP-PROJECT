package com.smartexam.model;

public record Attempt(long id, long examId, long studentId, double score, double maxScore,
                      String startedAt, String submittedAt) {
    /** Dạng cũ chưa có điểm tối đa (maxScore = 0 nghĩa là chưa biết). */
    public Attempt(long id, long examId, long studentId, double score, String startedAt, String submittedAt) {
        this(id, examId, studentId, score, 0, startedAt, submittedAt);
    }
}
