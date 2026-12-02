package com.smartexam.model;

public final class Student extends User {
    public Student(long id, String username, String passwordHash) {
        super(id, username, passwordHash, "STUDENT");
    }

    @Override
    public boolean canTakeExams() { return true; }

    /** Sinh viên chỉ làm bài, không quản lý đề. */
    @Override
    public boolean canManageExams() { return false; }
}
