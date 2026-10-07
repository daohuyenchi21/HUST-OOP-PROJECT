package com.smartexam.service;

import java.util.Locale;

public final class ExtractorFactory {
    private final DocumentExtractor txtExtractor = new TxtExtractor();
    private final DocumentExtractor jsonExtractor = new JsonExtractor();

    public DocumentExtractor forFilename(String filename) {
        String normalized = filename.toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".txt")) return txtExtractor;
        if (normalized.endsWith(".json")) return jsonExtractor;
        throw new IllegalArgumentException("Chỉ chấp nhận file .txt hoặc .json");
    }

    public DocumentExtractor forContent(String content) {
        String trimmed = content.stripLeading();
        return trimmed.startsWith("{") || trimmed.startsWith("[") ? jsonExtractor : txtExtractor;
    }
}
