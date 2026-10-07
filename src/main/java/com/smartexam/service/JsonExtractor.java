package com.smartexam.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class JsonExtractor implements DocumentExtractor {
    @Override
    public ExtractionResult extract(String content) {
        List<QuestionDraft> questions = new ArrayList<>();
        List<ExtractionResult.ImportError> errors = new ArrayList<>();
        try {
            JsonElement parsed = JsonParser.parseString(content);
            JsonObject root = parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
            JsonArray items = parsed.isJsonArray() ? parsed.getAsJsonArray() : root.getAsJsonArray("questions");
            if (items == null) throw new IllegalArgumentException("JSON thiếu mảng questions");
            String rootTopic = text(root, "topic", null);
            List<String> rootTags = tags(root.get("tags"));
            for (int i = 0; i < items.size(); i++) {
                try {
                    JsonObject item = items.get(i).getAsJsonObject();
                    String topic = text(item, "topic", rootTopic);
                    String type = text(item, "type", "").toUpperCase(Locale.ROOT);
                    String stem = required(text(item, "content", null), "thiếu content");
                    int difficulty = item.has("difficulty") ? item.get("difficulty").getAsInt() : 1;
                    if (difficulty < 1 || difficulty > 3) throw new IllegalArgumentException("difficulty phải từ 1 đến 3");
                    Set<String> mergedTags = new LinkedHashSet<>(rootTags);
                    mergedTags.addAll(tags(item.get("tags")));
                    List<QuestionDraft.OptionDraft> options = "MCQ".equals(type)
                        ? mcqOptions(item) : tfOptions(item, type);
                    questions.add(new QuestionDraft(required(topic, "thiếu topic"), type, stem, difficulty,
                        List.copyOf(mergedTags), text(item,"analysis",null), text(item,"hint",null),
                        text(item,"reasoning",null), required(text(item,"solution",null), "thiếu solution"), options));
                } catch (RuntimeException exception) {
                    errors.add(new ExtractionResult.ImportError(i + 1, exception.getMessage()));
                }
            }
        } catch (RuntimeException exception) {
            errors.add(new ExtractionResult.ImportError(0, "JSON không hợp lệ: " + exception.getMessage()));
        }
        return new ExtractionResult(questions, errors);
    }

    private List<QuestionDraft.OptionDraft> mcqOptions(JsonObject item) {
        JsonArray values = item.getAsJsonArray("options");
        if (values == null || values.size() != 4) throw new IllegalArgumentException("MCQ phải có 4 options");
        int answer = item.get("answer").getAsInt();
        if (answer < 0 || answer > 3) throw new IllegalArgumentException("answer phải từ 0 đến 3");
        JsonObject explanations = item.has("explanations") ? item.getAsJsonObject("explanations") : null;
        List<QuestionDraft.OptionDraft> options = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String explanation = explanations == null ? null : text(explanations, String.valueOf("ABCD".charAt(i)), null);
            options.add(new QuestionDraft.OptionDraft(required(values.get(i).getAsString(), "option rỗng"), i == answer, explanation));
        }
        return options;
    }

    private List<QuestionDraft.OptionDraft> tfOptions(JsonObject item, String type) {
        if (!"TF".equals(type)) throw new IllegalArgumentException("type phải là MCQ hoặc TF");
        JsonArray values = item.getAsJsonArray("statements");
        if (values == null || values.size() != 4) throw new IllegalArgumentException("TF phải có 4 statements");
        List<QuestionDraft.OptionDraft> options = new ArrayList<>();
        for (JsonElement value : values) {
            JsonObject statement = value.getAsJsonObject();
            options.add(new QuestionDraft.OptionDraft(required(text(statement,"text",null), "statement rỗng"),
                statement.get("answer").getAsBoolean(), text(statement,"explanation",null)));
        }
        return options;
    }

    private List<String> tags(JsonElement element) {
        if (element == null || !element.isJsonArray()) return List.of();
        Set<String> values = new LinkedHashSet<>();
        for (JsonElement item : element.getAsJsonArray()) {
            String value = item.getAsString().trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty()) values.add(value);
        }
        return List.copyOf(values);
    }

    private String text(JsonObject object, String key, String fallback) {
        return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsString().trim() : fallback;
    }

    private String required(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.trim();
    }
}
