package com.smartexam.service;

import java.util.List;

/**
 * Yêu cầu sinh đề. Độ khó lọc theo khoảng [minDifficulty, maxDifficulty] trên thang 1..10 (0 = mặc định 1..10).
 * {@code title} là tên đề do người tạo đặt; null hoặc trống thì hệ thống tự đặt tên.
 * {@code courseId} là môn của đề (một đề chỉ lấy câu của một môn); {@code topicIds} trống nghĩa là mọi chủ đề của môn đó.
 * {@code tags} là các tag mà câu được chọn phải có đủ. Khi {@code courseId} null, môn được suy ra từ chủ đề đã chọn
 * hoặc từ môn duy nhất của hệ thống.
 */
public record GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                                String examType, String strategy, int timeLimitSec,
                                int minDifficulty, int maxDifficulty, String title, Long courseId) {
    public GenerationRequest {
        if (minDifficulty <= 0) minDifficulty = 1;
        if (maxDifficulty <= 0) maxDifficulty = 10;
        if (title != null) title = title.strip();
    }

    public GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                             String examType, String strategy, int timeLimitSec,
                             int minDifficulty, int maxDifficulty, String title) {
        this(count, topicIds, tags, examType, strategy, timeLimitSec, minDifficulty, maxDifficulty, title, null);
    }

    public GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                             String examType, String strategy, int timeLimitSec,
                             int minDifficulty, int maxDifficulty) {
        this(count, topicIds, tags, examType, strategy, timeLimitSec, minDifficulty, maxDifficulty, null, null);
    }

    public GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                             String examType, String strategy, int timeLimitSec) {
        this(count, topicIds, tags, examType, strategy, timeLimitSec, 1, 10);
    }
}
