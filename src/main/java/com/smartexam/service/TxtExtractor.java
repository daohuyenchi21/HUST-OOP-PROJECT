package com.smartexam.service;

import com.smartexam.service.ExtractionResult.ImportError;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc TXT v2 (xem {@code docs/reference/question-format.md}, phụ lục TXT v2).
 *
 * <p>Mã lỗi cú pháp: NO_BLOCKS, UNKNOWN_DIRECTIVE, BAD_SCHEMA, OUTSIDE_BLOCK, BAD_HEADER, BAD_DIFFICULTY,
 * BAD_ID, UNKNOWN_KEY, UNRECOGNIZED_LINE, DUPLICATE_KEY, UNCLOSED_FENCE, FENCE_OUTSIDE_FIELD,
 * MISSING_FIELD, BAD_ANSWER. Các mã còn lại do {@link BankValidator}.
 */
public final class TxtExtractor implements DocumentExtractor {
    private static final Pattern HEADER = Pattern.compile("^\\[(MCQ|TF)((?:\\|[^\\]|]*)*)]\\s*(?:#.*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DIRECTIVE = Pattern.compile("^#([A-Za-z_]+)\\s*:\\s*(.*)$");
    private static final Pattern NAMED = Pattern.compile(
        "^(Q|ANS|TAGS|HINT|ANALYSIS|REASONING|SOLUTION|SRC|EXPLAIN_[A-Da-d])\\s*:\\s?(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern OPTION = Pattern.compile("^([A-Da-d])\\s*[:.](?:\\s+(.*))?$");
    private static final Pattern UNKNOWN_KEY = Pattern.compile("^[A-Z][A-Z_]+\\s*:");
    private static final Set<String> DIRECTIVES = Set.of("SCHEMA", "COURSE", "TOPIC", "TAGS");
    private static final Set<String> SCHEMAS = Set.of("1", "1.1", "2");
    private static final Set<String> NOT_CONTINUABLE = Set.of("ANS", "TAGS");

    /** Block đang đọc. */
    private static final class Block {
        final int number;
        final int line;
        final String course;
        final String topic;
        final List<String> fileTags;
        final String type;
        int difficulty = 1;
        String externalId;
        final Map<String, List<String>> fields = new LinkedHashMap<>();
        final Map<String, Integer> fieldLines = new LinkedHashMap<>();
        final List<ImportError> errors = new ArrayList<>();
        String last;
        boolean inFence;
        boolean discarding;

        Block(int number, int line, String course, String topic, List<String> fileTags, String type) {
            this.number = number; this.line = line; this.course = course; this.topic = topic;
            this.fileTags = fileTags; this.type = type;
        }

        void error(int atLine, String code, String message) { errors.add(new ImportError(number, atLine, code, message)); }
    }

    @Override
    public ExtractionResult extract(String content) {
        List<QuestionDraft> questions = new ArrayList<>();
        List<ImportError> errors = new ArrayList<>();
        List<ImportError> warnings = new ArrayList<>();
        String course = null;
        String topic = null;
        List<String> fileTags = List.of();
        Block current = null;
        int blocks = 0;
        String[] lines = content.split("\\R", -1);
        for (int index = 0; index < lines.length; index++) {
            int lineNo = index + 1;
            String raw = lines[index];
            if (index == 0 && raw.startsWith("﻿")) raw = raw.substring(1);
            String trimmed = raw.strip();

            if (current != null && current.inFence) {
                if (trimmed.equals("---")) {
                    current.error(lineNo, "UNCLOSED_FENCE", "khối ``` chưa được đóng trước dòng ---");
                    finish(current, questions, errors, warnings);
                    current = null;
                } else {
                    if (!current.discarding) current.fields.get(current.last).add(raw.stripTrailing());
                    if (trimmed.equals("```")) { current.inFence = false; current.discarding = false; }
                }
                continue;
            }
            if (trimmed.equals("---")) {
                if (current != null) finish(current, questions, errors, warnings);
                current = null;
                continue;
            }
            Matcher header = HEADER.matcher(trimmed);
            if (header.matches()) {
                if (current != null) finish(current, questions, errors, warnings);
                current = new Block(++blocks, lineNo, course, topic, fileTags, header.group(1).toUpperCase(Locale.ROOT));
                parseHeaderParams(current, header.group(2), lineNo);
                continue;
            }
            Matcher directive = DIRECTIVE.matcher(trimmed);
            if (directive.matches() && DIRECTIVES.contains(directive.group(1).toUpperCase(Locale.ROOT))) {
                String value = directive.group(2).strip();
                switch (directive.group(1).toUpperCase(Locale.ROOT)) {
                    case "SCHEMA" -> {
                        if (!SCHEMAS.contains(value)) errors.add(new ImportError(0, lineNo, "BAD_SCHEMA", "#SCHEMA '" + value + "' không được hỗ trợ (dùng 2)"));
                    }
                    case "COURSE" -> { course = value.isEmpty() ? null : value; topic = null; }
                    case "TOPIC" -> topic = value.isEmpty() ? null : value;
                    default -> fileTags = parseTags(value);
                }
                continue;
            }
            if (current == null) {
                if (trimmed.isEmpty() || trimmed.startsWith("##") || trimmed.startsWith("# ") || trimmed.startsWith("//")) continue;
                if (directive.matches()) {
                    errors.add(new ImportError(0, lineNo, "UNKNOWN_DIRECTIVE", "chỉ thị #" + directive.group(1) + " không tồn tại (có: #SCHEMA, #COURSE, #TOPIC, #TAGS)"));
                } else {
                    errors.add(new ImportError(0, lineNo, "OUTSIDE_BLOCK", "dòng nằm ngoài block (thiếu header [MCQ]/[TF] hoặc thiếu dòng ---): " + preview(trimmed)));
                }
                continue;
            }
            if (trimmed.isEmpty()) continue;
            readBlockLine(current, raw, trimmed, lineNo);
        }
        if (current != null) {
            if (current.inFence) current.error(lines.length, "UNCLOSED_FENCE", "khối ``` chưa được đóng khi hết file");
            finish(current, questions, errors, warnings);
        }
        if (blocks == 0 && errors.isEmpty()) errors.add(new ImportError(0, 0, "NO_BLOCKS", "không tìm thấy block [MCQ] hoặc [TF]"));
        return new ExtractionResult(questions, errors, warnings);
    }

    private void parseHeaderParams(Block block, String params, int lineNo) {
        for (String part : params.split("\\|")) {
            String param = part.strip();
            if (param.isEmpty()) continue;
            int colon = param.indexOf(':');
            String key = colon < 0 ? param : param.substring(0, colon).strip().toUpperCase(Locale.ROOT);
            String value = colon < 0 ? "" : param.substring(colon + 1).strip();
            if (key.equals("D")) {
                if (value.matches("[1-9]|10")) block.difficulty = Integer.parseInt(value);
                else block.error(lineNo, "BAD_DIFFICULTY", "D phải là số nguyên từ 1 đến 10, nhận '" + value + "'");
            } else if (key.equals("ID")) {
                if (BankValidator.ID_PATTERN.matcher(value).matches()) block.externalId = value;
                else block.error(lineNo, "BAD_ID", "ID '" + value + "' không hợp lệ (chữ, số, '.', '_', '-', tối đa 64 ký tự)");
            } else {
                block.error(lineNo, "BAD_HEADER", "tham số header '" + param + "' không hợp lệ (có: D:1-3, ID:<mã>)");
            }
        }
    }

    private void readBlockLine(Block block, String raw, String trimmed, int lineNo) {
        if (trimmed.startsWith("```")) {
            if (block.last == null || NOT_CONTINUABLE.contains(block.last)) {
                block.error(lineNo, "FENCE_OUTSIDE_FIELD", "khối ``` phải nằm trong Q, lựa chọn, HINT, SOLUTION... (không đứng riêng hay sau ANS/TAGS)");
                boolean oneLine = trimmed.length() >= 6 && trimmed.endsWith("```");
                block.inFence = !oneLine;
                block.discarding = !oneLine;
                return;
            }
            block.fields.get(block.last).add(raw.stripTrailing());
            boolean oneLine = trimmed.length() >= 6 && trimmed.endsWith("```");
            block.inFence = !oneLine;
            return;
        }
        Matcher named = NAMED.matcher(trimmed);
        if (named.matches()) {
            String key = normalizeKey(named.group(1), block.type);
            startField(block, key, named.group(2).strip(), lineNo);
            return;
        }
        Matcher option = OPTION.matcher(trimmed);
        if (option.matches() && optionLetterFits(option.group(1), block.type)) {
            startField(block, option.group(1), option.group(2) == null ? "" : option.group(2).strip(), lineNo);
            return;
        }
        if (UNKNOWN_KEY.matcher(trimmed).find()) {
            block.error(lineNo, "UNKNOWN_KEY", "key không hợp lệ: " + trimmed.substring(0, trimmed.indexOf(':')).strip()
                + " (có: Q, ANS, TAGS, HINT, ANALYSIS, REASONING, SOLUTION, SRC, EXPLAIN_x). Nếu đây là code, đặt trong khối ```");
            return;
        }
        if (block.last == null || NOT_CONTINUABLE.contains(block.last)) {
            block.error(lineNo, "UNRECOGNIZED_LINE", "dòng không thuộc field nào: " + preview(trimmed));
            return;
        }
        block.fields.get(block.last).add(trimmed);
    }

    private void startField(Block block, String key, String firstLine, int lineNo) {
        if (block.fields.containsKey(key)) {
            block.error(lineNo, "DUPLICATE_KEY", "field " + key + " xuất hiện nhiều lần trong một block");
            block.last = null;
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(firstLine);
        block.fields.put(key, lines);
        block.fieldLines.put(key, lineNo);
        block.last = key;
    }

    private void finish(Block block, List<QuestionDraft> questions, List<ImportError> errors, List<ImportError> warnings) {
        boolean broken = block.errors.stream().anyMatch(e -> e.code().equals("UNCLOSED_FENCE"));
        QuestionDraft draft = broken ? null : build(block);
        if (draft != null) block.errors.addAll(BankValidator.errors(draft));
        if (block.errors.isEmpty() && draft != null) {
            questions.add(draft);
            warnings.addAll(BankValidator.warnings(draft));
        } else {
            errors.addAll(block.errors);
        }
    }

    /** Dựng draft từ các field đã gom; thiếu field thì ghi lỗi vào block và trả null. */
    private QuestionDraft build(Block block) {
        boolean mcq = block.type.equals("MCQ");
        String stem = text(block, "Q");
        if (stem == null) block.error(block.line, "MISSING_FIELD", "thiếu Q");
        String solution = text(block, "SOLUTION");
        if (solution == null) block.error(block.line, "MISSING_FIELD", "thiếu SOLUTION");
        String answer = text(block, "ANS");
        if (answer == null) block.error(block.line, "MISSING_FIELD", "thiếu ANS");

        List<QuestionDraft.OptionDraft> options = new ArrayList<>();
        String letters = mcq ? "ABCD" : "abcd";
        boolean[] correct = new boolean[4];
        if (answer != null) {
            if (mcq) {
                int pick = answer.length() == 1 ? "ABCD".indexOf(answer.toUpperCase(Locale.ROOT).charAt(0)) : -1;
                if (pick < 0) block.error(block.fieldLines.get("ANS"), "BAD_ANSWER", "MCQ ANS phải là một chữ A, B, C hoặc D, nhận '" + answer + "'");
                else correct[pick] = true;
            } else {
                String[] tokens = answer.replace(',', ' ').trim().split("\\s+");
                if (tokens.length != 4) {
                    block.error(block.fieldLines.get("ANS"), "BAD_ANSWER", "TF ANS phải có 4 giá trị Đ/S theo thứ tự a-d, nhận " + tokens.length);
                } else {
                    for (int i = 0; i < 4; i++) {
                        Boolean value = truth(tokens[i]);
                        if (value == null) block.error(block.fieldLines.get("ANS"), "BAD_ANSWER", "giá trị TF không hợp lệ: " + tokens[i] + " (dùng Đ/S, T/F)");
                        else correct[i] = value;
                    }
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            String key = String.valueOf(letters.charAt(i));
            String text = text(block, key);
            if (text == null) block.error(block.line, "MISSING_FIELD", (mcq ? "thiếu lựa chọn " : "thiếu mệnh đề ") + key);
            String explain = text(block, "EXPLAIN_" + key);
            options.add(new QuestionDraft.OptionDraft(text == null ? "" : text, correct[i], explain));
        }
        Set<String> tags = new LinkedHashSet<>(block.fileTags);
        tags.addAll(parseTags(text(block, "TAGS")));
        if (!block.errors.isEmpty()) return null;
        return new QuestionDraft(block.course, block.topic, block.type, stem, block.difficulty, List.copyOf(tags),
            text(block, "ANALYSIS"), text(block, "HINT"), text(block, "REASONING"), solution, List.copyOf(options),
            block.externalId, text(block, "SRC"), block.number, block.line);
    }

    private String text(Block block, String key) {
        List<String> lines = block.fields.get(key);
        if (lines == null) return null;
        String joined = String.join("\n", lines).strip();
        return joined.isEmpty() ? null : joined;
    }

    private String normalizeKey(String key, String type) {
        if (key.length() == 1) return key;
        String upper = key.toUpperCase(Locale.ROOT);
        if (upper.startsWith("EXPLAIN_")) {
            char letter = upper.charAt(8);
            return "EXPLAIN_" + (type.equals("MCQ") ? letter : Character.toLowerCase(letter));
        }
        return upper;
    }

    private boolean optionLetterFits(String letter, String type) {
        boolean upper = Character.isUpperCase(letter.charAt(0));
        return type.equals("MCQ") == upper;
    }

    private Boolean truth(String token) {
        String value = token.toUpperCase(Locale.ROOT);
        if (List.of("D", "Đ", "T", "TRUE", "ĐÚNG").contains(value)) return true;
        if (List.of("S", "F", "FALSE", "SAI").contains(value)) return false;
        return null;
    }

    static List<String> parseTags(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split(",")).map(BankValidator::normalizeTag).filter(v -> !v.isEmpty()).distinct().toList();
    }

    private String preview(String value) {
        return value.length() > 60 ? value.substring(0, 57) + "..." : value;
    }
}
