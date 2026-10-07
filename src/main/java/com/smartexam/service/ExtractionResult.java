package com.smartexam.service;

import java.util.List;

public record ExtractionResult(List<QuestionDraft> questions, List<ImportError> errors) {
    public record ImportError(int block, String reason) {}
}
