package com.smartexam.model;

/** Môn học. {@code code} là mã ngắn (vd IT3100) dùng cho chỉ thị {@code #COURSE:} khi nhập câu hỏi. */
public record Course(long id, String code, String name) {}
