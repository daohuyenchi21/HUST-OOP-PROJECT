package com.smartexam.model;

public record AttemptState(long id, long examId, long studentId, String status, String startedAt, String expiresAt) {}
