package com.smartexam.model;

/**
 * Một lượt làm bài. Lượt có hai trạng thái:
 * đang làm ({@code submittedAt == null}, server đã ghi {@code startedAt}) và đã nộp (có {@code submittedAt} và điểm).
 */
public record Attempt(long id, long examId, long studentId, double score,
                      String startedAt, String submittedAt) {
    public boolean submitted() { return submittedAt != null; }
}
