package com.smartexam.service;

/** Lỗi nhập liệu có mã ổn định, để báo cáo cho người soạn và để test đối chiếu. */
public final class ImportException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;
    private final String code;
    private final int line;

    public ImportException(String code, String message) {
        this(code, 0, message);
    }

    public ImportException(String code, int line, String message) {
        super(message);
        this.code = code;
        this.line = line;
    }

    public String code() { return code; }
    public int line() { return line; }
}
