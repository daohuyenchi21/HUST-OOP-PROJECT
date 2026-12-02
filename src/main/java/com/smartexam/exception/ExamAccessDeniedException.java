package com.smartexam.exception;

/** Người dùng không có quyền với đề thi: mở/nộp đề riêng của người khác, Admin nộp bài... */
public final class ExamAccessDeniedException extends SmartExamException {
    private static final long serialVersionUID = 1L;
    public ExamAccessDeniedException(String message, String context) {
        super(message, context);
    }

    @Override
    public int httpStatus() { return 403; }
}
