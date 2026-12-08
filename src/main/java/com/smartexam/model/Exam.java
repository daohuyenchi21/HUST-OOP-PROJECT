package com.smartexam.model;

/** {@code courseId}: môn của đề (null với đề cũ chưa có câu và tập "cần làm lại" ẩn). */
public record Exam(long id, String title, String examType, int timeLimitSec,
                   long createdBy, String createdAt, Long courseId) {
    public Exam(long id, String title, String examType, int timeLimitSec, long createdBy, String createdAt) {
        this(id, title, examType, timeLimitSec, createdBy, createdAt, null);
    }
}
