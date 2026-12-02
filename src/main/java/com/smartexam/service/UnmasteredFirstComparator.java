package com.smartexam.service;

import com.smartexam.model.Question;

import java.util.Comparator;
import java.util.Map;

/**
 * Xếp câu sinh viên chưa làm lên đầu, tiếp theo là câu từng làm với điểm cao nhất thấp dần lên;
 * câu đã đạt điểm tối đa xuống cuối. Hai câu bằng nhau giữ nguyên thứ tự (sắp xếp ổn định),
 * nên xáo trộn trước khi sắp vẫn giữ được tính ngẫu nhiên.
 */
public final class UnmasteredFirstComparator implements Comparator<Question> {
    /** Giá trị cho câu chưa làm: nhỏ hơn mọi điểm thật (0..1) nên luôn đứng đầu. */
    private static final double NOT_ATTEMPTED = -1.0;

    private final Map<Long, Double> bestScores;

    public UnmasteredFirstComparator(Map<Long, Double> bestScores) {
        this.bestScores = bestScores;
    }

    @Override
    public int compare(Question first, Question second) {
        return Double.compare(rank(first), rank(second));
    }

    private double rank(Question question) {
        return bestScores.getOrDefault(question.getId(), NOT_ATTEMPTED);
    }
}
