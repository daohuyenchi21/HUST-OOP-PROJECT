package com.smartexam.util;

import java.util.Locale;

public final class Validator {
    private Validator() {}

    public static String required(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " không được để trống");
        return value.trim();
    }

    public static int between(int value, int min, int max, String field) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(field + " phải từ " + min + " đến " + max);
        }
        return value;
    }

    public static String oneOf(String value, String field, String... allowed) {
        String normalized = required(value, field).toUpperCase(Locale.ROOT);
        for (String candidate : allowed) if (candidate.equals(normalized)) return normalized;
        throw new IllegalArgumentException(field + " không hợp lệ");
    }
}
