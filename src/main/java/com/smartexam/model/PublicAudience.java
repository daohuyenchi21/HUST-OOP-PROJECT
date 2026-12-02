package com.smartexam.model;

/** Đề chung: mọi người dùng đã đăng nhập đều được xem và làm. */
public final class PublicAudience extends ExamAudience {
    @Override
    public boolean canAccess(User user) { return user != null; }

    @Override
    public String label() { return "Đề chung"; }

    @Override
    public Long targetStudentId() { return null; }
}
