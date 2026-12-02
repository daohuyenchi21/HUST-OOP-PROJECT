package com.smartexam.exception;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmartExamExceptionTest {
    @Test void eachSubclassChoosesItsOwnHttpStatus() {
        List<SmartExamException> errors = List.of(
                new InvalidRequestException("x", null),
                new NotEnoughDataException("x", null),
                new NotEnoughQuestionsException(3, 5, null),
                new ExamAccessDeniedException("x", null));
        assertEquals(List.of(400, 400, 400, 403), errors.stream().map(SmartExamException::httpStatus).toList());
    }

    @Test void toStringNamesTheClassAndTheContext() {
        SmartExamException error = new InvalidRequestException("Sinh viên không tồn tại", "targetStudentId=99");
        assertEquals("InvalidRequestException: Sinh viên không tồn tại [targetStudentId=99]", error.toString());
        assertEquals("ExamAccessDeniedException: Cấm", new ExamAccessDeniedException("Cấm", "").toString());
    }

    @Test void oneCatchBlockHandlesEverySubclass() {
        int status;
        try {
            throw new NotEnoughQuestionsException(3, 5, "topicIds=[1]");
        } catch (SmartExamException error) {
            status = error.httpStatus();
            assertTrue(error.getMessage().contains("chỉ có 3"));
        }
        assertEquals(400, status);
    }
}
