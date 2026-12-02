package com.smartexam.exception;

/**
 * Gốc của các lỗi nghiệp vụ trong SmartExam.
 * <p>
 * Mỗi lớp con tự trả về mã HTTP qua {@link #httpStatus()}, nên {@code Server} chỉ cần một khối
 * {@code catch (SmartExamException e)} cho mọi lỗi nghiệp vụ. Trường {@code context} ghi lỗi xảy ra
 * ở đâu và với dữ liệu nào (theo mẫu {@code MyException} của bài tập tuần 9); nó chỉ được ghi vào log.
 * <p>
 * Kế thừa {@link RuntimeException} vì tầng DAO chạy trong lambda ({@code database.use(c -> ...)}),
 * nơi ngoại lệ checked không đi qua được. Các phương thức vẫn khai báo {@code throws} để ghi rõ hợp đồng.
 */
public abstract class SmartExamException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final String context;

    protected SmartExamException(String message, String context) {
        super(message);
        this.context = context;
    }

    protected SmartExamException(String message, String context, Throwable cause) {
        super(message, cause);
        this.context = context;
    }

    /** Mã HTTP trả về cho trình duyệt. */
    public abstract int httpStatus();

    public String getContext() { return context; }

    @Override
    public String toString() {
        String base = getClass().getSimpleName() + ": " + getMessage();
        return context == null || context.isEmpty() ? base : base + " [" + context + "]";
    }
}
