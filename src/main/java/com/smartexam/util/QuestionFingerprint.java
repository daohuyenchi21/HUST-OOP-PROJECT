package com.smartexam.util;

import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Dấu vân tay của câu hỏi.
 * <ul>
 *   <li>{@link #identity}: băm nội dung định danh (loại, đề, lựa chọn, đáp án). Dùng để phát hiện câu trùng.</li>
 *   <li>{@link #full}: chuỗi gồm mọi trường người dùng nhập. Dùng để biết nhập lại có thay đổi gì không.</li>
 * </ul>
 */
public final class QuestionFingerprint {
    private QuestionFingerprint() {}

    public static String identity(String type, String content, List<String> texts, List<Boolean> correct) {
        StringBuilder canonical = new StringBuilder(normalize(type)).append('\u0001').append(normalize(content));
        for (int i = 0; i < texts.size(); i++) {
            canonical.append('\u0001').append(normalize(texts.get(i))).append('=').append(correct.get(i) ? '1' : '0');
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static String identity(Question question) {
        List<String> texts = new ArrayList<>();
        List<Boolean> flags = new ArrayList<>();
        for (Object[] option : options(question)) { texts.add((String) option[0]); flags.add((Boolean) option[1]); }
        return identity(question.getQtype(), question.getContent(), texts, flags);
    }

    public static String full(Question question) {
        StringBuilder text = new StringBuilder();
        text.append(question.getTopicId()).append('|').append(question.getQtype()).append('|')
            .append(question.getContent()).append('|').append(question.getDifficulty()).append('|')
            .append(question.getTags().stream().sorted().toList()).append('|')
            .append(Objects.toString(question.getAnalysis(), "")).append('|')
            .append(Objects.toString(question.getHint(), "")).append('|')
            .append(Objects.toString(question.getReasoning(), "")).append('|')
            .append(Objects.toString(question.getSolution(), "")).append('|')
            .append(Objects.toString(question.getExternalId(), "")).append('|')
            .append(Objects.toString(question.getSource(), ""));
        for (Object[] option : options(question)) {
            text.append('|').append(option[0]).append('=').append(option[1]).append('~').append(Objects.toString(option[2], ""));
        }
        return text.toString();
    }

    private static List<Object[]> options(Question question) {
        List<Object[]> values = new ArrayList<>();
        if (question instanceof MultipleChoiceQuestion mcq) {
            for (var option : mcq.getOptions()) values.add(new Object[]{option.text(), option.correct(), option.explanation()});
        } else if (question instanceof TrueFalseQuestion tf) {
            for (var statement : tf.getStatements()) values.add(new Object[]{statement.text(), statement.answer(), statement.explanation()});
        }
        return values;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip().replaceAll("\s+", " ").toLowerCase(Locale.ROOT);
    }
}
