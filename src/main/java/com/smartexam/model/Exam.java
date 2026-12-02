package com.smartexam.model;

/**
 * Đề thi đã phát hành. {@code createdBy} là Admin tạo đề; {@code audience} cho biết đề dành cho ai
 * (đề chung hoặc đề riêng của một sinh viên).
 */
public record Exam(long id, String title, String examType, int timeLimitSec,
                   long createdBy, String createdAt, ExamAudience audience) {}
