package com.smartexam.service;

import java.util.List;

/** Yêu cầu sinh đề. Độ khó lọc theo khoảng [minDifficulty, maxDifficulty] trên thang 1..10 (0 = mặc định 1..10). */
public record GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                                String examType, String strategy, int timeLimitSec,
                                int minDifficulty, int maxDifficulty) {
    public GenerationRequest {
        if (minDifficulty <= 0) minDifficulty = 1;
        if (maxDifficulty <= 0) maxDifficulty = 10;
    }

    public GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                             String examType, String strategy, int timeLimitSec) {
        this(count, topicIds, tags, examType, strategy, timeLimitSec, 1, 10);
    }
}
