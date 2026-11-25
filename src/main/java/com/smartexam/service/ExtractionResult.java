package com.smartexam.service;

import java.util.List;

/**
 * Kết quả đọc một file nhập. {@code errors} làm block tương ứng bị bỏ; {@code warnings} không chặn việc nhập.
 */
public record ExtractionResult(List<QuestionDraft> questions, List<ImportError> errors, List<ImportError> warnings) {
    public ExtractionResult(List<QuestionDraft> questions, List<ImportError> errors) {
        this(questions, errors, List.of());
    }

    /**
     * @param block  số thứ tự block trong file (0 nếu lỗi thuộc cả file)
     * @param line   số dòng trong file TXT (0 nếu không xác định, ví dụ JSON)
     * @param code   mã lỗi ổn định, xem {@link BankValidator}
     * @param reason mô tả cho người soạn
     */
    public record ImportError(int block, int line, String code, String reason) {
        public ImportError(int block, String reason) {
            this(block, 0, "INVALID", reason);
        }
    }
}
