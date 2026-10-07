package com.smartexam.model;

public record LearningProgress(long topicId, String topicName, double earned, double possible,
                               double mastery) {}
