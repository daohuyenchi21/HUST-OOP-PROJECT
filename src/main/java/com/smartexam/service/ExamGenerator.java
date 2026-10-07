package com.smartexam.service;

import com.smartexam.model.Question;
import java.util.List;

public interface ExamGenerator {
    List<Question> generate(GenerationRequest request, long studentId);
}
