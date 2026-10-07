package com.smartexam.model;

public record Exam(long id, String title, String examType, int timeLimitSec,
                   long createdBy, String createdAt) {}
