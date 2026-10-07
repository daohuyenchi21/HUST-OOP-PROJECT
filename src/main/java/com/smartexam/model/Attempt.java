package com.smartexam.model;

public record Attempt(long id, long examId, long studentId, double score,
                      String startedAt, String submittedAt) {}
