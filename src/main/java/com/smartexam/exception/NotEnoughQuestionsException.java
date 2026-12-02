package com.smartexam.exception;

/** Ngân hàng không đủ câu đã duyệt phù hợp với yêu cầu sinh đề. */
public final class NotEnoughQuestionsException extends SmartExamException {
    private static final long serialVersionUID = 1L;
    private final int available;
    private final int requested;

    public NotEnoughQuestionsException(int available, int requested, String context) {
        super("Ngân hàng chỉ có " + available + " câu phù hợp, cần " + requested, context);
        this.available = available;
        this.requested = requested;
    }

    @Override
    public int httpStatus() { return 400; }

    public int getAvailable() { return available; }
    public int getRequested() { return requested; }
}
