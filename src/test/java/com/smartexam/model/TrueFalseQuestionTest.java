package com.smartexam.model;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TrueFalseQuestionTest {
    private final TrueFalseQuestion question = new TrueFalseQuestion(1, 1, "Kiểm tra", 1,
        "APPROVED", List.of("midterm"), null, null, null, "Lời giải",
        List.of(
            new TrueFalseQuestion.Statement("a", true, null),
            new TrueFalseQuestion.Statement("b", false, null),
            new TrueFalseQuestion.Statement("c", true, null),
            new TrueFalseQuestion.Statement("d", false, null)
        ));

    @Test void appliesThptPartialCreditScale() {
        assertEquals(1.0, score("[true,false,true,false]"));
        assertEquals(0.5, score("[true,false,true,true]"));
        assertEquals(0.25, score("[true,false,false,true]"));
        assertEquals(0.1, score("[true,true,false,true]"));
        assertEquals(0.0, score("[false,true,false,true]"));
    }

    private double score(String json) {
        return question.calculateScore(new AnswerInput(JsonParser.parseString(json)));
    }
}
