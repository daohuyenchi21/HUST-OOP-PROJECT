package com.smartexam.exception;

/** Sinh viên đã dùng hết số lượt làm bài mà luật làm bài ({@code AttemptPolicy}) cho phép. */
public final class AttemptLimitException extends SmartExamException {
    private static final long serialVersionUID = 1L;

    public AttemptLimitException(String message, String context) {
        super(message, context);
    }

    @Override
    public int httpStatus() { return 409; }
}
