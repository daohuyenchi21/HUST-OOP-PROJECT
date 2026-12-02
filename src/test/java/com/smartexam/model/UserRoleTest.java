package com.smartexam.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserRoleTest {
    @Test void adminManagesExamsButDoesNotTakeThem() {
        User user = new Admin(1, "admin", "hash");   // upcasting: biến kiểu User, đối tượng Admin
        assertTrue(user.canManageExams());
        assertFalse(user.canTakeExams());
    }

    @Test void studentTakesExamsButDoesNotManageThem() {
        User user = new Student(2, "sv1", "hash");
        assertTrue(user.canTakeExams());
        assertFalse(user.canManageExams());
    }
}
