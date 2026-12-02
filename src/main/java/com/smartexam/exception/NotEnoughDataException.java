package com.smartexam.exception;

/** Sinh viên đích chưa có lượt làm bài nên chưa tính được phần yếu. */
public final class NotEnoughDataException extends SmartExamException {
    private static final long serialVersionUID = 1L;
    public NotEnoughDataException(String message, String context) {
        super(message, context);
    }

    @Override
    public int httpStatus() { return 400; }
}
