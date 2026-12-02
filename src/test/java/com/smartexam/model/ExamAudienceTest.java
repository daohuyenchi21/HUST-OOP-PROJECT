package com.smartexam.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExamAudienceTest {
    private final User admin = new Admin(1, "admin", "hash");
    private final User owner = new Student(2, "sv1", "hash");
    private final User other = new Student(3, "sv2", "hash");

    @Test void publicAudienceLetsEveryoneIn() {
        ExamAudience audience = new PublicAudience();   // upcasting
        assertTrue(audience.canAccess(admin));
        assertTrue(audience.canAccess(owner));
        assertTrue(audience.canAccess(other));
        assertFalse(audience.canAccess(null));
        assertNull(audience.targetStudentId());
        assertEquals("Đề chung", audience.label());
    }

    @Test void privateAudienceOnlyLetsTheTargetAndManagersIn() {
        ExamAudience audience = new PrivateAudience((Student) owner);
        assertTrue(audience.canAccess(owner));
        assertTrue(audience.canAccess(admin));
        assertFalse(audience.canAccess(other));
        assertEquals(2L, audience.targetStudentId());
        assertEquals("Riêng · sv1", audience.label());
    }

    @Test void theSameCallDispatchesToTheRuntimeType() {
        List<ExamAudience> audiences = List.of(new PublicAudience(), new PrivateAudience(2, "sv1"));
        // Cùng một lời gọi canAccess(other), kết quả khác nhau theo kiểu thực tế của đối tượng.
        assertEquals(List.of(true, false), audiences.stream().map(a -> a.canAccess(other)).toList());
    }
}
