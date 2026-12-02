package com.smartexam.service;

import com.smartexam.exception.NotEnoughDataException;
import com.smartexam.exception.NotEnoughQuestionsException;
import com.smartexam.model.Question;
import java.util.List;

/**
 * Chiến lược sinh đề (Strategy). {@link ExamService} chọn cài đặt theo tên chiến lược và gọi
 * {@link #generate(GenerationRequest)} mà không cần biết lớp cụ thể.
 * Thông tin "đề dành cho ai" nằm trong {@code request.audience()}.
 */
public interface ExamGenerator {
    List<Question> generate(GenerationRequest request) throws NotEnoughQuestionsException, NotEnoughDataException;
}
