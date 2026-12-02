package com.smartexam.service;

import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlueprintExamSelectorTest {
    private static List<Question> pool(int mcq, int tf, int topics) {
        List<Question> pool = new ArrayList<>();
        for (int i = 0; i < mcq; i++) pool.add(new MultipleChoiceQuestion(i + 1, i % topics + 1, "q" + i, i % 3 + 1, "APPROVED", List.of(), null, null, null, null,
            List.of(new MultipleChoiceQuestion.Option("a", true, null), new MultipleChoiceQuestion.Option("b", false, null),
                new MultipleChoiceQuestion.Option("c", false, null), new MultipleChoiceQuestion.Option("d", false, null))));
        for (int i = 0; i < tf; i++) pool.add(new TrueFalseQuestion(1000 + i, i % topics + 1, "t" + i, i % 3 + 1, "APPROVED", List.of(), null, null, null, null,
            List.of(new TrueFalseQuestion.Statement("a", true, null), new TrueFalseQuestion.Statement("b", false, null),
                new TrueFalseQuestion.Statement("c", true, null), new TrueFalseQuestion.Statement("d", false, null))));
        return pool;
    }

    @Test void keepsRatioAndSpreadsUsageAcrossExams() {
        List<Question> pool = pool(100, 60, 8);
        BlueprintExamSelector selector = new BlueprintExamSelector(7);
        List<Set<Long>> exams = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            List<Question> exam = selector.next(pool, 30, 0.65);
            assertEquals(30, exam.size());
            assertEquals(30, new HashSet<>(exam).size(), "không lặp câu trong một đề");
            assertEquals(20, exam.stream().filter(q -> q.getQtype().equals("MCQ")).count());
            assertEquals(8, exam.stream().map(Question::getTopicId).distinct().count(), "đề phải phủ đủ mọi topic");
            exams.add(exam.stream().map(Question::getId).collect(java.util.stream.Collectors.toSet()));
        }
        // 300 vị trí trên 160 câu: ưu tiên câu ít dùng nên không câu nào dùng quá 3 lần
        assertTrue(pool.stream().mapToInt(q -> selector.usageOf(q.getId())).max().orElse(0) <= 3);
    }

    @Test void sameSeedGivesSameExamsAndTooSmallPoolFails() {
        List<Question> pool = pool(40, 20, 4);
        assertEquals(new BlueprintExamSelector(1).next(pool, 30, 0.65).stream().map(Question::getId).toList(),
            new BlueprintExamSelector(1).next(pool, 30, 0.65).stream().map(Question::getId).toList());
        assertThrows(IllegalArgumentException.class, () -> new BlueprintExamSelector(1).next(pool(5, 5, 2), 30, 0.65));
    }
}
