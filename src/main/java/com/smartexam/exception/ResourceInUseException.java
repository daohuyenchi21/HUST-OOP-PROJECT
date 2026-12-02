package com.smartexam.exception;

/**
 * Dữ liệu đang được đề thi hoặc bài làm tham chiếu nên không xoá/sửa được
 * (câu hỏi đã nằm trong đề, topic/môn có câu như vậy, câu đã có sinh viên làm).
 * Trả 409 Conflict: yêu cầu hợp lệ nhưng xung đột với trạng thái hiện tại của dữ liệu.
 */
public final class ResourceInUseException extends SmartExamException {
    private static final long serialVersionUID = 1L;

    public ResourceInUseException(String message, String context) {
        super(message, context);
    }

    @Override
    public int httpStatus() { return 409; }
}
