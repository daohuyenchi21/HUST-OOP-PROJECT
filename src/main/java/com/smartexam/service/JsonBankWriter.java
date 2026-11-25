package com.smartexam.service;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;

/** Ghi các câu đã kiểm tra ra JSON v2 (định dạng mà {@link JsonExtractor} đọc lại được). */
public final class JsonBankWriter {
    private JsonBankWriter() {}

    public static String write(List<QuestionDraft> drafts) {
        JsonObject root = new JsonObject();
        root.addProperty("schema", 2);
        JsonArray questions = new JsonArray();
        for (QuestionDraft draft : drafts) questions.add(toJson(draft));
        root.add("questions", questions);
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root);
    }

    static JsonObject toJson(QuestionDraft draft) {
        JsonObject item = new JsonObject();
        put(item, "course", draft.course());
        put(item, "topic", draft.topic());
        put(item, "id", draft.externalId());
        item.addProperty("type", draft.type());
        item.addProperty("difficulty", draft.difficulty());
        JsonArray tags = new JsonArray();
        draft.tags().forEach(tags::add);
        item.add("tags", tags);
        put(item, "source", draft.source());
        item.addProperty("content", draft.content());
        put(item, "analysis", draft.analysis());
        put(item, "hint", draft.hint());
        put(item, "reasoning", draft.reasoning());
        put(item, "solution", draft.solution());
        if (draft.type().equals("MCQ")) {
            JsonArray options = new JsonArray();
            JsonObject explanations = new JsonObject();
            for (int i = 0; i < draft.options().size(); i++) {
                QuestionDraft.OptionDraft option = draft.options().get(i);
                options.add(option.text());
                if (option.correct()) item.addProperty("answer", i);
                if (option.explanation() != null) explanations.addProperty(String.valueOf("ABCD".charAt(i)), option.explanation());
            }
            item.add("options", options);
            if (explanations.size() > 0) item.add("explanations", explanations);
        } else {
            JsonArray statements = new JsonArray();
            for (QuestionDraft.OptionDraft option : draft.options()) {
                JsonObject statement = new JsonObject();
                statement.addProperty("text", option.text());
                statement.addProperty("answer", option.correct());
                put(statement, "explanation", option.explanation());
                statements.add(statement);
            }
            item.add("statements", statements);
        }
        return item;
    }

    private static void put(JsonObject object, String key, String value) {
        if (value != null) object.addProperty(key, value);
    }
}
