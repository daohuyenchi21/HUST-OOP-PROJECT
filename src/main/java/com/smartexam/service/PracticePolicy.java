package com.smartexam.service;

import com.smartexam.model.Attempt;
import com.smartexam.model.Exam;

import java.util.List;

/** Đề luyện tập: làm không giới hạn số lần, xem được đáp án, danh sách hiện điểm cao nhất. */
public final class PracticePolicy implements AttemptPolicy {
    @Override public String mode() { return "PRACTICE"; }

    @Override public void checkCanStart(Exam exam, List<Attempt> previous) { /* không giới hạn */ }

    @Override public boolean revealAnswers(Exam exam) { return true; }

    @Override
    public Double displayedScore(List<Attempt> submitted) {
        return submitted.stream().mapToDouble(Attempt::score).boxed().max(Double::compare).orElse(null);
    }
}
