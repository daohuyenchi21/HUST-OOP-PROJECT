package com.smartexam.service;

import java.util.List;

public record GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                                String examType, String strategy, int timeLimitSec) {}
