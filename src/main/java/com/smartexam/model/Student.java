package com.smartexam.model;

public final class Student extends User {
    public Student(long id, String username, String passwordHash) {
        super(id, username, passwordHash, "STUDENT");
    }
}
