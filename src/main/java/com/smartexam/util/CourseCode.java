package com.smartexam.util;

import java.text.Normalizer;

/** Suy ra mã môn từ tên: lấy từ đầu tiên, bỏ dấu tiếng Việt, chỉ giữ chữ, số, '_' và '-'. */
public final class CourseCode {
    private CourseCode() {}

    /** @return mã gợi ý, hoặc chuỗi rỗng nếu không suy ra được mã hợp lệ (tối đa 20 ký tự) */
    public static String derive(String name) {
        String first = name.trim().split("\\s+")[0].replace('đ', 'd').replace('Đ', 'D');
        String plain = Normalizer.normalize(first, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String code = plain.replaceAll("[^A-Za-z0-9_-]", "");
        return code.length() > 20 ? "" : code;
    }
}
