package com.smartexam.service;

import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.model.Exam;
import com.smartexam.model.Question;
import com.smartexam.util.QuestionFingerprint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Quản lý nội dung các đề đã tạo: sửa/xóa/thêm câu trong đề, đồng bộ bản sao từ ngân hàng và xóa đề.
 * Mỗi đề giữ bản sao riêng của câu hỏi nên mọi thay đổi ở đây chỉ ảnh hưởng đề đó.
 * Lượt thi đã nộp không đổi: bản sao đã có người làm được giữ lại thành hàng lịch sử trước khi sửa ({@link ExamDao#updateCopy}).
 */
public final class ExamAdminService {
    private final ExamDao exams;
    private final QuestionDao questions;
    private final QuestionService bank;

    public ExamAdminService(ExamDao exams, QuestionDao questions, QuestionService bank) {
        this.exams = exams;
        this.questions = questions;
        this.bank = bank;
    }

    private Exam exam(long examId) {
        return exams.findById(examId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề"));
    }

    private Question copyOf(long examId, long copyId) {
        Question copy = questions.findById(copyId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy câu hỏi"));
        if (copy.getExamId() == null || copy.getExamId() != examId) throw new IllegalArgumentException("Câu hỏi không thuộc đề này");
        return copy;
    }

    /** Nội dung đầy đủ của đề cho trình quản lý (kèm đáp án): từng câu, đã có người làm chưa, còn câu nguồn không, có khác nguồn không. */
    public Map<String, Object> manage(long examId) {
        Exam exam = exam(examId);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Question copy : exams.questions(examId)) {
            Question source = copy.getSourceQuestionId() == null ? null : questions.findById(copy.getSourceQuestionId()).orElse(null);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("question", copy);
            item.put("answered", exams.hasAnswers(copy.getId()));
            item.put("hasSource", source != null);
            item.put("differsFromSource", source != null && differs(copy, source));
            items.add(item);
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("exam", exam);
        view.put("impact", exams.impact(examId));
        view.put("questions", items);
        return view;
    }

    /** Sửa một bản sao bằng JSON của trình sửa (cùng định dạng với trình sửa câu ngân hàng). */
    public void update(long examId, long copyId, String json) {
        Question current = copyOf(examId, copyId);
        exams.updateCopy(examId, copyId, bank.rebuild(current, json, false));
    }

    /** Cập nhật bản sao theo nội dung hiện tại của câu nguồn trong ngân hàng. */
    public void sync(long examId, long copyId) {
        Question copy = copyOf(examId, copyId);
        Question source = copy.getSourceQuestionId() == null ? null : questions.findById(copy.getSourceQuestionId()).orElse(null);
        if (source == null || source.isExamCopy()) throw new IllegalArgumentException("Câu nguồn trong ngân hàng không còn");
        exams.updateCopy(examId, copyId, source);
    }

    public void remove(long examId, long copyId) {
        copyOf(examId, copyId);
        exams.removeQuestion(examId, copyId);
    }

    public long add(long examId, long bankQuestionId) {
        exam(examId);
        return exams.addQuestion(examId, bankQuestionId);
    }

    public ExamDao.Impact impact(long examId) {
        exam(examId);
        return exams.impact(examId);
    }

    public void delete(long examId) {
        exam(examId);
        exams.deleteExam(examId);
    }

    /** Các đề đang có bản sao của một câu ngân hàng, kèm cờ đã có người làm và cờ bản sao khác ngân hàng. */
    public List<Map<String, Object>> copiesOf(long bankQuestionId) {
        Question source = questions.findById(bankQuestionId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy câu hỏi"));
        if (source.isExamCopy()) throw new IllegalArgumentException("Đây không phải câu của ngân hàng");
        List<Map<String, Object>> values = new ArrayList<>();
        for (ExamDao.CopyUsage usage : exams.copiesOfSource(bankQuestionId)) {
            Question copy = questions.findById(usage.copyId()).orElse(null);
            if (copy == null) continue;
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("examId", usage.examId());
            value.put("examTitle", usage.examTitle());
            value.put("copyId", usage.copyId());
            value.put("answered", usage.answered());
            value.put("differs", differs(copy, source));
            values.add(value);
        }
        return values;
    }

    /** Đồng bộ câu ngân hàng sang bản sao trong các đề được chọn. Trả về số bản sao đã cập nhật. */
    public int syncBank(long bankQuestionId, List<Long> examIds) {
        if (examIds == null || examIds.isEmpty()) throw new IllegalArgumentException("Chưa chọn đề nào");
        Question source = questions.findById(bankQuestionId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy câu hỏi"));
        if (source.isExamCopy()) throw new IllegalArgumentException("Đây không phải câu của ngân hàng");
        int synced = 0;
        for (ExamDao.CopyUsage usage : exams.copiesOfSource(bankQuestionId)) {
            if (!examIds.contains(usage.examId())) continue;
            exams.updateCopy(usage.examId(), usage.copyId(), source);
            synced++;
        }
        return synced;
    }

    static boolean differs(Question copy, Question source) {
        return !QuestionFingerprint.identity(copy).equals(QuestionFingerprint.identity(source))
            || copy.getDifficulty() != source.getDifficulty()
            || copy.getTopicId() != source.getTopicId()
            || !copy.getTags().stream().sorted().toList().equals(source.getTags().stream().sorted().toList())
            || !Objects.equals(blank(copy.getSolution()), blank(source.getSolution()))
            || !Objects.equals(blank(copy.getAnalysis()), blank(source.getAnalysis()))
            || !Objects.equals(blank(copy.getHint()), blank(source.getHint()))
            || !Objects.equals(blank(copy.getReasoning()), blank(source.getReasoning()));
    }

    private static String blank(String value) { return value == null ? "" : value.strip(); }
}
