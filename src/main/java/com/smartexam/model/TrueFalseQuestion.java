package com.smartexam.model;

import java.util.List;

public final class TrueFalseQuestion extends Question {
    public record Statement(String text, boolean answer, String explanation) {}

    private final List<Statement> statements;

    public TrueFalseQuestion(long id, long topicId, String content, int difficulty,
                             String status, List<String> tags, String analysis, String hint,
                             String reasoning, String solution, List<Statement> statements) {
        super(id, topicId, "TF", content, difficulty, status, tags, analysis, hint, reasoning, solution);
        if (statements.size() != 4) throw new IllegalArgumentException("TF phải có đúng 4 mệnh đề");
        this.statements = List.copyOf(statements);
    }

    @Override
    public boolean validateAnswer(AnswerInput input) {
        return calculateScore(input) == 1.0;
    }

    @Override
    public double calculateScore(AnswerInput input) {
        try {
            if (input == null || !input.value().isJsonArray() || input.value().getAsJsonArray().size() != 4) {
                return 0.0;
            }
            int correct = 0;
            for (int i = 0; i < 4; i++) {
                if (input.value().getAsJsonArray().get(i).getAsBoolean() == statements.get(i).answer()) {
                    correct++;
                }
            }
            return switch (correct) {
                case 4 -> 1.0;
                case 3 -> 0.5;
                case 2 -> 0.25;
                case 1 -> 0.1;
                default -> 0.0;
            };
        } catch (RuntimeException exception) {
            return 0.0;
        }
    }

    public List<Statement> getStatements() { return statements; }
}
