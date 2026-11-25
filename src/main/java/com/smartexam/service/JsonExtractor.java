package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smartexam.service.ExtractionResult.ImportError;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Đọc JSON v2. Mỗi câu có thể ghi {@code course}, {@code topic}, {@code tags} riêng hoặc kế thừa từ gốc.
 * Mã lỗi cú pháp: BAD_JSON, BAD_FIELD, BAD_TYPE, BAD_ANSWER, MISSING_FIELD; ngữ nghĩa xem {@link BankValidator}.
 */
public final class JsonExtractor implements DocumentExtractor {
    @Override
    public ExtractionResult extract(String content) {
        List<QuestionDraft> questions = new ArrayList<>();
        List<ImportError> errors = new ArrayList<>();
        List<ImportError> warnings = new ArrayList<>();
        try {
            if (content.startsWith("﻿")) content = content.substring(1);
            JsonElement parsed = JsonParser.parseString(content);
            JsonObject root = parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
            JsonArray items = parsed.isJsonArray() ? parsed.getAsJsonArray() : root.getAsJsonArray("questions");
            if (items == null) throw new ImportException("BAD_JSON", "JSON thiếu mảng questions");
            String rootCourse = text(root, "course", null);
            String rootTopic = text(root, "topic", null);
            List<String> rootTags = tags(root.get("tags"));
            for (int i = 0; i < items.size(); i++) {
                int block = i + 1;
                try {
                    QuestionDraft draft = draft(items.get(i).getAsJsonObject(), rootCourse, rootTopic, rootTags, block);
                    List<ImportError> problems = BankValidator.errors(draft);
                    if (problems.isEmpty()) { questions.add(draft); warnings.addAll(BankValidator.warnings(draft)); }
                    else errors.addAll(problems);
                } catch (ImportException exception) {
                    errors.add(new ImportError(block, 0, exception.code(), exception.getMessage()));
                } catch (RuntimeException exception) {
                    errors.add(new ImportError(block, 0, "BAD_FIELD", "trường có kiểu dữ liệu sai: " + exception.getMessage()));
                }
            }
        } catch (ImportException exception) {
            errors.add(new ImportError(0, 0, exception.code(), exception.getMessage()));
        } catch (RuntimeException exception) {
            errors.add(new ImportError(0, 0, "BAD_JSON", "JSON không hợp lệ: " + firstLine(exception.getMessage())));
        }
        return new ExtractionResult(questions, errors, warnings);
    }

    private QuestionDraft draft(JsonObject item, String rootCourse, String rootTopic, List<String> rootTags, int block) {
        String type = text(item, "type", "").toUpperCase(Locale.ROOT);
        if (!type.equals("MCQ") && !type.equals("TF")) throw new ImportException("BAD_TYPE", "type phải là MCQ hoặc TF");
        Set<String> mergedTags = new LinkedHashSet<>(rootTags);
        mergedTags.addAll(tags(item.get("tags")));
        List<QuestionDraft.OptionDraft> options = type.equals("MCQ") ? mcqOptions(item) : tfOptions(item);
        int difficulty = item.has("difficulty") && !item.get("difficulty").isJsonNull() ? item.get("difficulty").getAsInt() : 1;
        return new QuestionDraft(text(item, "course", rootCourse), text(item, "topic", rootTopic), type,
            text(item, "content", null), difficulty, List.copyOf(mergedTags),
            text(item, "analysis", null), text(item, "hint", null), text(item, "reasoning", null),
            text(item, "solution", null), options, text(item, "id", null), text(item, "source", null), block, 0);
    }

    private static String firstLine(String message) {
        return message == null ? "" : message.lines().findFirst().orElse("");
    }

    private List<QuestionDraft.OptionDraft> mcqOptions(JsonObject item) {
        JsonArray values = item.getAsJsonArray("options");
        if (values == null || values.size() != 4) throw new ImportException("MISSING_FIELD", "MCQ phải có 4 options");
        int answer = item.has("answer") ? item.get("answer").getAsInt() : -1;
        if (answer < 0 || answer > 3) throw new ImportException("BAD_ANSWER", "answer phải từ 0 đến 3");
        JsonObject explanations = item.has("explanations") ? item.getAsJsonObject("explanations") : null;
        List<QuestionDraft.OptionDraft> options = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String explanation = explanations == null ? null : text(explanations, String.valueOf("ABCD".charAt(i)), null);
            options.add(new QuestionDraft.OptionDraft(values.get(i).getAsString().trim(), i == answer, explanation));
        }
        return options;
    }

    private List<QuestionDraft.OptionDraft> tfOptions(JsonObject item) {
        JsonArray values = item.getAsJsonArray("statements");
        if (values == null || values.size() != 4) throw new ImportException("MISSING_FIELD", "TF phải có 4 statements");
        List<QuestionDraft.OptionDraft> options = new ArrayList<>();
        for (JsonElement value : values) {
            JsonObject statement = value.getAsJsonObject();
            if (!statement.has("answer")) throw new ImportException("BAD_ANSWER", "statement thiếu answer (true/false)");
            String text = text(statement, "text", "");
            options.add(new QuestionDraft.OptionDraft(text, statement.get("answer").getAsBoolean(), text(statement, "explanation", null)));
        }
        return options;
    }

    private List<String> tags(JsonElement element) {
        if (element == null || !element.isJsonArray()) return List.of();
        Set<String> values = new LinkedHashSet<>();
        for (JsonElement item : element.getAsJsonArray()) {
            String value = BankValidator.normalizeTag(item.getAsString());
            if (!value.isEmpty()) values.add(value);
        }
        return List.copyOf(values);
    }

    private String text(JsonObject object, String key, String fallback) {
        return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsString().trim() : fallback;
    }
}
