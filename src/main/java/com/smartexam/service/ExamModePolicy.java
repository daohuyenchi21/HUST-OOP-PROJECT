package com.smartexam.service;

import com.smartexam.exception.AttemptLimitException;
import com.smartexam.model.Attempt;
import com.smartexam.model.Exam;

import java.util.Comparator;
import java.util.List;

/** Đề thi: chỉ 1 lượt, không xem đáp án (chỉ thấy điểm), danh sách hiện điểm của lượt đó. */
public final class ExamModePolicy implements AttemptPolicy {
    @Override public String mode() { return "EXAM"; }

    @Override
    public void checkCanStart(Exam exam, List<Attempt> previous) throws AttemptLimitException {
        if (!previous.isEmpty()) {
            throw new AttemptLimitException("Bạn đã hết lượt làm đề này",
                    "examId=" + exam.id() + ", attempts=" + previous.size());
        }
    }

    @Override public boolean revealAnswers(Exam exam) { return false; }

    @Override
    public Double displayedScore(List<Attempt> submitted) {
        return submitted.stream().min(Comparator.comparingLong(Attempt::id)).map(Attempt::score).orElse(null);
    }
}
