package com.smartexam.model;

public record Answer(long id, long attemptId, long questionId, String selected, double score) {}
