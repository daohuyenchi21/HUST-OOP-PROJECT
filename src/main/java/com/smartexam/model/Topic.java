package com.smartexam.model;

/** {@code hasSummary}: chủ đề đã có file tóm tắt lý thuyết (markdown); nội dung lấy riêng qua {@code TopicDao.summary}. */
public record Topic(long id, long courseId, String name, int orderIndex, boolean hasSummary) {
    public Topic(long id, long courseId, String name, int orderIndex) { this(id, courseId, name, orderIndex, false); }
}
