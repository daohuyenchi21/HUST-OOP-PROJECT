package com.smartexam.service;

import java.util.List;

/**
 * Câu hỏi sau khi đọc từ TXT/JSON, trước khi tra môn/topic trong DB.
 *
 * @param course     mã hoặc tên môn (null nếu file không ghi; khi đó dùng môn duy nhất của hệ thống)
 * @param externalId khóa ổn định do người soạn đặt (null nếu không có)
 * @param source     nguồn gốc, ví dụ "OOP cuối kì 20221, trang 3"
 * @param block      số thứ tự block/phần tử trong file (bắt đầu từ 1)
 * @param line       dòng bắt đầu của block trong file TXT (0 với JSON)
 */
public record QuestionDraft(
    String course,
    String topic,
    String type,
    String content,
    int difficulty,
    List<String> tags,
    String analysis,
    String hint,
    String reasoning,
    String solution,
    List<OptionDraft> options,
    String externalId,
    String source,
    int block,
    int line
) {
    public record OptionDraft(String text, boolean correct, String explanation) {}
}
