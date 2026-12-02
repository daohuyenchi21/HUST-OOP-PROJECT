package com.smartexam.model;

/** Đề riêng: chỉ sinh viên đích và người quản lý đề được xem và làm. */
public final class PrivateAudience extends ExamAudience {
    private final long studentId;
    private final String username;

    /** Dùng ở tầng service: tham số kiểu {@link Student} đảm bảo không thể giao đề riêng cho Admin. */
    public PrivateAudience(Student student) {
        this(student.getId(), student.getUsername());
    }

    /** Dùng ở tầng DAO để dựng lại đối tượng từ CSDL. */
    public PrivateAudience(long studentId, String username) {
        this.studentId = studentId;
        this.username = username;
    }

    @Override
    public boolean canAccess(User user) {
        return user != null && (user.canManageExams() || user.getId() == studentId);
    }

    @Override
    public String label() { return "Riêng · " + username; }

    @Override
    public Long targetStudentId() { return studentId; }

    public long getStudentId() { return studentId; }
    public String getUsername() { return username; }
}
