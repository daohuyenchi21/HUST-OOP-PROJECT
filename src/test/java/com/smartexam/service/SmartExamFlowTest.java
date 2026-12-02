package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonPrimitive;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.CourseDao;
import com.smartexam.dao.Database;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.model.User;
import com.smartexam.util.Password;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SmartExamFlowTest {
    @TempDir Path tempDir;

    @Test void importsGeneratesAndGradesACompleteExam() throws Exception {
        runFlow(new Database(tempDir.resolve("flow.db").toString()));
    }

    static void runFlow(Database db) throws Exception {
        try (Database database = db) {
            TagDao tags = new TagDao(database);
            TopicDao topics = new TopicDao(database);
            QuestionDao questions = new QuestionDao(database, tags);
            AttemptDao attempts = new AttemptDao(database);
            ExamDao exams = new ExamDao(database, questions);
            QuestionService questionService = new QuestionService(questions, topics, new CourseDao(database), tags, new ExtractorFactory());

            String sample = Files.readString(Path.of("data/samples/sample_mixed.txt"));
            QuestionService.ImportReport report = questionService.importContent("sample.txt", sample);
            assertEquals(2, report.imported());
            assertEquals(0, report.errors().size());
            report.ids().forEach(questionService::approve);

            UserDao users = new UserDao(database);
            User student = users.createStudent("student", Password.hash("secret12"));
            User admin = users.findByUsername("admin").orElseThrow();
            ExamService examService = new ExamService(exams, topics,
                new RandomExamGenerator(questions), new TopicExamGenerator(questions),
                new WeaknessExamGenerator(questions, attempts));
            long examId = examService.generate(new GenerationRequest(2, List.of(), List.of(),
                "MIXED", "RANDOM", 600), admin.getId());
            assertEquals(1, examService.list(student.getId()).size());
            examService.regenerate(examId, new GenerationRequest(2, List.of(), List.of(),
                "MIDTERM", "RANDOM", 600), admin.getId());
            assertEquals("MIDTERM", exams.findById(examId).orElseThrow().examType());

            List<GradingService.SubmittedAnswer> submitted = new ArrayList<>();
            for (Question question : exams.questions(examId)) {
                if (question instanceof MultipleChoiceQuestion mcq) {
                    submitted.add(new GradingService.SubmittedAnswer(question.getId(),
                        new JsonPrimitive(mcq.getCorrectIndex())));
                } else if (question instanceof TrueFalseQuestion tf) {
                    JsonArray answer = new JsonArray();
                    tf.getStatements().forEach(statement -> answer.add(statement.answer()));
                    submitted.add(new GradingService.SubmittedAnswer(question.getId(), answer));
                }
            }
            GradingService grading = new GradingService(exams, attempts);
            GradingService.Submission result = grading.submit(examId, student.getId(), submitted);
            assertEquals(2.0, result.attempt().score());
            assertEquals(2.0, result.maxScore());
            assertThrows(IllegalArgumentException.class, () -> examService.regenerate(examId,
                new GenerationRequest(2, List.of(), List.of(), "MIDTERM", "RANDOM", 600), admin.getId()));
            assertEquals(2, attempts.progress(student.getId()).stream()
                .mapToInt(progress -> (int) progress.possible()).sum());
            assertEquals(2, grading.review(result.attempt().id(), student.getId(), false).results().size());
            assertEquals(2, attempts.tagProgress(student.getId()).stream()
                .filter(progress -> progress.tagName().equals("midterm"))
                .mapToInt(progress -> (int) progress.possible()).sum());
        }
    }
}
