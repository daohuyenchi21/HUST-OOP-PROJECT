package com.smartexam.model;

import java.util.List;

public record StudentProfile(long studentId, List<LearningProgress> progress) {}
