package com.smartexam.exception;

/** Nộp bài sau hạn chót (giờ bắt đầu do server ghi + thời gian làm bài + thời gian ân hạn). */
public final class ExamTimeExpiredException extends SmartExamException {
    private static final long serialVersionUID = 1L;

    public ExamTimeExpiredException(String message, String context) {
        super(message, context);
    }

    @Override
    public int httpStatus() { return 409; }
}
