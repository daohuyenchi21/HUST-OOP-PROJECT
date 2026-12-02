package com.smartexam.service;

import com.smartexam.model.Exam;

/**
 * Chọn luật làm bài theo loại đề, không cần thêm cột vào CSDL:
 * {@code MIXED} (Ôn tập) là luyện tập; {@code MIDTERM}/{@code FINAL} (Giữa kỳ/Cuối kỳ) là thi.
 */
public final class AttemptPolicies {
    private static final AttemptPolicy PRACTICE = new PracticePolicy();
    private static final AttemptPolicy EXAM = new ExamModePolicy();

    private AttemptPolicies() {}

    public static AttemptPolicy forExam(Exam exam) {
        return "MIXED".equals(exam.examType()) ? PRACTICE : EXAM;
    }
}
