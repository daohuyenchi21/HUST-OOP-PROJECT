package com.smartexam.model;

/**
 * Người dùng của hệ thống. Lớp con quyết định quyền trong luồng đề thi bằng cách ghi đè
 * {@link #canTakeExams()} và {@link #canManageExams()} (đa hình thay cho so sánh chuỗi role).
 */
public abstract class User {
    private final long id;
    private final String username;
    private final String passwordHash;
    private final String role;

    protected User(long id, String username, String passwordHash, String role) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    /** Có được làm và nộp bài thi hay không. */
    public abstract boolean canTakeExams();

    /** Có được tạo, tạo lại, xem trước mọi đề và xem thống kê của người khác hay không. */
    public abstract boolean canManageExams();

    public long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
    public boolean isAdmin() { return "ADMIN".equals(role); }
}
