package com.smartexam.exception;

/** Yêu cầu không hợp lệ: thiếu sinh viên đích, sinh viên không tồn tại, giao đề cho Admin... */
public final class InvalidRequestException extends SmartExamException {
    private static final long serialVersionUID = 1L;
    public InvalidRequestException(String message, String context) {
        super(message, context);
    }

    @Override
    public int httpStatus() { return 400; }
}
