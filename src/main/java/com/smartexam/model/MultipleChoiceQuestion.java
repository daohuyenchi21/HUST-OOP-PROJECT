package com.smartexam.model;

import java.util.List;

public final class MultipleChoiceQuestion extends Question {
    public record Option(String text, boolean correct, String explanation) {}

    private final List<Option> options;
    private final int correctIndex;

    public MultipleChoiceQuestion(long id, long topicId, String content, int difficulty,
                                  String status, List<String> tags, String analysis, String hint,
                                  String reasoning, String solution, List<Option> options) {
        super(id, topicId, "MCQ", content, difficulty, status, tags, analysis, hint, reasoning, solution);
        if (options.size() != 4) throw new IllegalArgumentException("MCQ phải có đúng 4 lựa chọn");
        this.options = List.copyOf(options);
        int found = -1;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).correct()) {
                if (found >= 0) throw new IllegalArgumentException("MCQ chỉ có một đáp án đúng");
                found = i;
            }
        }
        if (found < 0) throw new IllegalArgumentException("MCQ thiếu đáp án đúng");
        this.correctIndex = found;
    }

    @Override
    public boolean validateAnswer(AnswerInput input) {
        return calculateScore(input) == 1.0;
    }

    @Override
    public double calculateScore(AnswerInput input) {
        try {
            return input != null && input.value().getAsInt() == correctIndex ? 1.0 : 0.0;
        } catch (RuntimeException exception) {
            return 0.0;
        }
    }

    public List<Option> getOptions() { return options; }
    public int getCorrectIndex() { return correctIndex; }
}
