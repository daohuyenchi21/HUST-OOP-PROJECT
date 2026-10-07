package com.smartexam.model;

public final class Admin extends User {
    public Admin(long id, String username, String passwordHash) {
        super(id, username, passwordHash, "ADMIN");
    }
}
