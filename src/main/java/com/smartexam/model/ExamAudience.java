package com.smartexam.model;

/**
 * Trừu tượng hóa khái niệm "đề thi dành cho ai".
 * Mỗi lớp con tự quyết định ai được xem/làm đề bằng cách ghi đè {@link #canAccess(User)},
 * nên nơi gọi không cần biết đề là đề chung hay đề riêng.
 */
public abstract class ExamAudience {
    /** Người dùng này có được xem và làm đề hay không. */
    public abstract boolean canAccess(User user);

    /** Nhãn hiển thị trên danh sách đề. */
    public abstract String label();

    /** ID sinh viên đích để lưu vào CSDL; {@code null} nghĩa là đề chung. */
    public abstract Long targetStudentId();
}
