package com.smartexam.service;

import java.util.List;

public record QuestionDraft(
    String topic,
    String type,
    String content,
    int difficulty,
    List<String> tags,
    String analysis,
    String hint,
    String reasoning,
    String solution,
    List<OptionDraft> options
) {
    public record OptionDraft(String text, boolean correct, String explanation) {}
}
