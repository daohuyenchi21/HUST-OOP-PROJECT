package com.smartexam.service;

import com.smartexam.service.ExtractionResult.ImportError;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Kiểm tra ngữ nghĩa của một câu hỏi đã đọc xong. Dùng chung cho TXT và JSON, nên hai định dạng
 * luôn chấp nhận và từ chối đúng cùng một tập câu.
 *
 * <p>Mã lỗi (chặn câu): MISSING_TOPIC, MISSING_FIELD, BAD_TYPE, BAD_DIFFICULTY, BAD_ID, BAD_ANSWER,
 * BAD_TAG, DUPLICATE_OPTION, TOO_LONG. Mã lỗi từ lúc đọc cú pháp TXT/JSON và lúc nhập vào DB được
 * khai báo ở {@link TxtExtractor}, {@link JsonExtractor} và {@link QuestionService}.
 * Cảnh báo (không chặn): TOO_MANY_TAGS, NEW_TAG, DUPLICATE_CONTENT, REAPPROVAL, LOW_COVERAGE.
 */
public final class BankValidator {
    public static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");
    public static final Pattern TAG_PATTERN = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]{0,31}");
    public static final int MAX_STEM = 5000;
    public static final int MAX_OPTION = 1000;
    public static final int MAX_EXPLANATION = 5000;
    public static final int MAX_TAGS = 8;

    private BankValidator() {}

    /** Các lỗi khiến câu hỏi không được nhập. Danh sách rỗng nghĩa là hợp lệ. */
    public static List<ImportError> errors(QuestionDraft draft) {
        List<ImportError> errors = new ArrayList<>();
        int block = draft.block();
        int line = draft.line();
        if (blank(draft.topic())) errors.add(new ImportError(block, line, "MISSING_TOPIC", "thiếu #TOPIC (hoặc trường topic) cho câu hỏi này"));
        if (!"MCQ".equals(draft.type()) && !"TF".equals(draft.type())) errors.add(new ImportError(block, line, "BAD_TYPE", "type phải là MCQ hoặc TF"));
        if (draft.difficulty() < 1 || draft.difficulty() > 10) errors.add(new ImportError(block, line, "BAD_DIFFICULTY", "difficulty phải từ 1 đến 10"));
        if (draft.externalId() != null && !ID_PATTERN.matcher(draft.externalId()).matches()) {
            errors.add(new ImportError(block, line, "BAD_ID", "ID '" + draft.externalId() + "' không hợp lệ (chữ, số, '.', '_', '-', tối đa 64 ký tự)"));
        }
        if (blank(draft.content())) errors.add(new ImportError(block, line, "MISSING_FIELD", "thiếu Q (nội dung câu hỏi)"));
        if (blank(draft.solution())) errors.add(new ImportError(block, line, "MISSING_FIELD", "thiếu SOLUTION (lời giải bắt buộc)"));
        if (draft.options().size() != 4) errors.add(new ImportError(block, line, "MISSING_FIELD", "cần đúng 4 lựa chọn/mệnh đề"));
        if (length(draft.content()) > MAX_STEM) errors.add(new ImportError(block, line, "TOO_LONG", "Q dài quá " + MAX_STEM + " ký tự"));
        for (String text : new String[]{draft.analysis(), draft.hint(), draft.reasoning(), draft.solution()}) {
            if (length(text) > MAX_EXPLANATION) { errors.add(new ImportError(block, line, "TOO_LONG", "một trường giải thích dài quá " + MAX_EXPLANATION + " ký tự")); break; }
        }
        Set<String> seen = new HashSet<>();
        for (QuestionDraft.OptionDraft option : draft.options()) {
            if (blank(option.text())) { errors.add(new ImportError(block, line, "MISSING_FIELD", "có lựa chọn/mệnh đề rỗng")); continue; }
            if (option.text().length() > MAX_OPTION) errors.add(new ImportError(block, line, "TOO_LONG", "một lựa chọn dài quá " + MAX_OPTION + " ký tự"));
            if (!seen.add(normalize(option.text()))) errors.add(new ImportError(block, line, "DUPLICATE_OPTION", "hai lựa chọn/mệnh đề giống nhau: " + shorten(option.text())));
        }
        if ("MCQ".equals(draft.type()) && draft.options().stream().filter(QuestionDraft.OptionDraft::correct).count() != 1) {
            errors.add(new ImportError(block, line, "BAD_ANSWER", "MCQ phải có đúng một đáp án đúng"));
        }
        for (String tag : draft.tags()) {
            if (!TAG_PATTERN.matcher(tag).matches()) errors.add(new ImportError(block, line, "BAD_TAG", "tag '" + tag + "' không hợp lệ (chữ, số, '_' hoặc '-', không có khoảng trắng, tối đa 32 ký tự)"));
        }
        return errors;
    }

    /** Cảnh báo về chất lượng dữ liệu. Cảnh báo tag mới cần DB nên do {@link QuestionService} tạo. */
    public static List<ImportError> warnings(QuestionDraft draft) {
        List<ImportError> warnings = new ArrayList<>();
        if (draft.tags().size() > MAX_TAGS) {
            warnings.add(new ImportError(draft.block(), draft.line(), "TOO_MANY_TAGS", "có " + draft.tags().size() + " tag, nên giữ tối đa " + MAX_TAGS));
        }
        return warnings;
    }

    public static String normalizeTag(String tag) {
        return tag.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalize(String value) {
        return value.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String shorten(String value) {
        String single = value.strip().replaceAll("\\s+", " ");
        return single.length() > 40 ? single.substring(0, 37) + "..." : single;
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static int length(String value) { return value == null ? 0 : value.length(); }
}
