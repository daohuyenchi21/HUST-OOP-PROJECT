package com.smartexam.model;

public final class Admin extends User {
    public Admin(long id, String username, String passwordHash) {
        super(id, username, passwordHash, "ADMIN");
    }

    /** Admin chỉ quản lý đề, không làm bài. */
    @Override
    public boolean canTakeExams() { return false; }

    @Override
    public boolean canManageExams() { return true; }
}
