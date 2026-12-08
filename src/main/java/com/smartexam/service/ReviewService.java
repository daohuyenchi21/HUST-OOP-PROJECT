package com.smartexam.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.ExamDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.ReviewDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.AnswerInput;
import com.smartexam.model.Attempt;
import com.smartexam.model.Question;
import com.smartexam.model.Topic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tập "câu hỏi cần làm lại" của học viên.
 * <ul>
 *   <li>Câu vào tập khi làm sai trong một lần THI, hoặc khi học viên đánh dấu lúc thi.</li>
 *   <li>Học viên làm tập này như một lượt thi đã nộp ({@link #submitRun}): câu đúng rời tập, câu sai ở lại; không có đáp án hay giải thích
 *       trong lúc làm và không đánh dấu thêm.</li>
 * </ul>
 */
public final class ReviewService {
    private final ReviewDao reviews;
    private final QuestionDao questions;
    private final ExamDao exams;
    private final AttemptDao attempts;
    private final TopicDao topics;

    public ReviewService(ReviewDao reviews, QuestionDao questions, ExamDao exams, AttemptDao attempts, TopicDao topics) {
        this.reviews = reviews;
        this.questions = questions;
        this.exams = exams;
        this.attempts = attempts;
        this.topics = topics;
    }

    public void setFlag(long userId, long questionId, boolean flagged) {
        if (flagged) usable(userId, questionId);
        reviews.setFlag(userId, questionId, flagged);
    }

    /** Các câu hiện có trong tập (không kèm đáp án), mỗi câu là một bản sao trong một đề và có tên đề. */
    public List<Map<String, Object>> list(long userId) { return list(userId, null); }

    /** Như trên, chỉ gồm câu của môn {@code courseId} (null là mọi môn). */
    public List<Map<String, Object>> list(long userId, Long courseId) {
        List<ReviewDao.Entry> entries = reviews.list(userId, courseId);
        Map<Long, Question> byId = new HashMap<>();
        Map<Long, String> titles = new HashMap<>();
        for (Question question : questions.findByIds(entries.stream().map(ReviewDao.Entry::questionId).toList())) byId.put(question.getId(), question);
        List<Map<String, Object>> values = new ArrayList<>();
        for (ReviewDao.Entry entry : entries) {
            Question question = byId.get(entry.questionId());
            if (question == null) continue;
            Map<String, Object> value = new LinkedHashMap<>(QuestionView.of(question));
            value.put("examTitle", titles.computeIfAbsent(question.getExamId(), id -> exams.findById(id).map(com.smartexam.model.Exam::title).orElse("")));
            value.put("flagged", entry.flagged());
            value.put("wrongPending", entry.wrongPending());
            values.add(value);
        }
        return values;
    }

    /**
     * Nộp một lần làm lại tập. Mỗi câu gửi lên phải đang trong tập; câu bỏ trống tính là sai. Lượt được lưu như một lượt thi đã nộp
     * (kind REVIEW) kèm thống kê; câu đúng rời tập, câu sai ở lại. Câu được thêm vào tập trong lúc làm không bị đụng tới.
     */
    public GradingService.Submission submitRun(long userId, List<GradingService.SubmittedAnswer> submitted) { return submitRun(userId, null, submitted); }

    /**
     * Một lần làm lại chỉ gồm câu của <b>một môn</b>: {@code courseId} cho biết môn (null thì suy ra từ các câu gửi lên); gửi câu của nhiều môn
     * hoặc của môn khác {@code courseId} bị từ chối.
     */
    public GradingService.Submission submitRun(long userId, Long courseId, List<GradingService.SubmittedAnswer> submitted) {
        if (submitted == null || submitted.isEmpty()) throw new IllegalArgumentException("Không có câu nào để nộp");
        Set<Long> inSet = reviews.list(userId, courseId).stream().map(ReviewDao.Entry::questionId).collect(Collectors.toSet());
        Map<Long, JsonElement> inputs = new LinkedHashMap<>();
        for (GradingService.SubmittedAnswer answer : submitted) {
            if (inSet.contains(answer.questionId())) inputs.putIfAbsent(answer.questionId(), answer.selected() == null ? JsonNull.INSTANCE : answer.selected());
        }
        if (inputs.isEmpty()) throw new IllegalArgumentException("Tập câu hỏi cần làm lại đã thay đổi, hãy tải lại trang");
        List<Question> run = questions.findByIds(new ArrayList<>(inputs.keySet()));
        Set<Long> courseIds = run.stream().map(question -> topics.findById(question.getTopicId()).map(Topic::courseId).orElse(-1L)).collect(Collectors.toSet());
        if (courseIds.size() > 1) throw new IllegalArgumentException("Một lần làm lại chỉ gồm câu của một môn học");
        long runCourse = courseIds.iterator().next();
        List<AttemptDao.ScoredAnswer> scored = new ArrayList<>();
        List<Map<String, Object>> results = new ArrayList<>();
        for (Question question : run) {
            JsonElement selected = inputs.get(question.getId());
            double score = question.calculateScore(new AnswerInput(selected));
            scored.add(new AttemptDao.ScoredAnswer(question.getId(), selected.toString(), score));
            results.add(GradingService.result(question, selected, score));
        }
        Attempt attempt = attempts.createReview(userId, exams.reviewContainer(userId, runCourse), scored);
        return new GradingService.Submission(attempt, run.size(), results, null).withReport(report(attempt, run, results));
    }

    /** Gắn báo cáo ngắn vào kết quả của một lần làm lại (lượt thi thường giữ nguyên). */
    public GradingService.Submission withReport(GradingService.Submission submission) {
        if (!submission.attempt().isReview()) return submission;
        List<Long> ids = submission.results().stream().map(r -> (Long) r.get("questionId")).toList();
        Map<Long, Question> byId = new HashMap<>();
        for (Question question : exams.questionsByIds(ids)) byId.put(question.getId(), question);
        List<Question> run = ids.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
        return submission.withReport(report(submission.attempt(), run, submission.results()));
    }

    /**
     * Báo cáo ngắn của một lần làm lại: tổng kết đúng/sai, số câu còn lại trong tập, so với lần làm lại trước,
     * thống kê sai theo chủ đề (kèm gợi ý ôn lý thuyết nếu chương có tóm tắt) và danh sách câu sai (đề, chủ đề, số lần đã sai).
     */
    private Map<String, Object> report(Attempt attempt, List<Question> run, List<Map<String, Object>> results) {
        Map<Long, Double> scoreById = new HashMap<>();
        for (Map<String, Object> result : results) scoreById.put((Long) result.get("questionId"), ((Number) result.get("score")).doubleValue());
        int correct = (int) scoreById.values().stream().filter(score -> score >= 1.0).count();
        Map<Long, int[]> perTopic = new LinkedHashMap<>(); // topicId -> {sai, tổng}
        List<Map<String, Object>> wrong = new ArrayList<>();
        Map<Long, String> examTitles = new HashMap<>();
        for (Question question : run) {
            boolean ok = scoreById.getOrDefault(question.getId(), 0.0) >= 1.0;
            int[] counts = perTopic.computeIfAbsent(question.getTopicId(), id -> new int[2]);
            counts[1]++;
            if (ok) continue;
            counts[0]++;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("questionId", question.getId());
            item.put("preview", QuestionView.preview(question.getContent(), 140));
            item.put("qtype", question.getQtype());
            item.put("difficulty", question.getDifficulty());
            item.put("examTitle", question.getExamId() == null ? "" : examTitles.computeIfAbsent(question.getExamId(), id -> exams.findById(id).map(com.smartexam.model.Exam::title).orElse("")));
            item.put("timesWrong", attempts.timesWrong(attempt.studentId(), question.getId()));
            wrong.add(item);
        }
        List<Map<String, Object>> byTopic = new ArrayList<>();
        for (var entry : perTopic.entrySet()) {
            Topic topic = topics.findById(entry.getKey()).orElse(null);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("topicId", entry.getKey());
            row.put("topic", topic == null ? "" : topic.name());
            row.put("wrong", entry.getValue()[0]);
            row.put("total", entry.getValue()[1]);
            row.put("hasSummary", topic != null && topic.hasSummary());
            byTopic.add(row);
        }
        byTopic.sort((a, b) -> Integer.compare((int) b.get("wrong"), (int) a.get("wrong")));
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("correct", correct);
        report.put("total", run.size());
        report.put("percent", run.isEmpty() ? 0 : Math.round(100.0 * correct / run.size()));
        Long courseId = run.isEmpty() ? null : topics.findById(run.get(0).getTopicId()).map(Topic::courseId).orElse(null);
        report.put("courseId", courseId);
        report.put("remaining", reviews.count(attempt.studentId(), courseId));
        report.put("byTopic", byTopic);
        report.put("wrongItems", wrong);
        attempts.previousReview(attempt.studentId(), attempt.id(), courseId).ifPresent(previous -> {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("score", previous.score());
            value.put("maxScore", previous.maxScore());
            value.put("submittedAt", previous.submittedAt());
            report.put("previous", value);
        });
        return report;
    }

    private Question usable(long userId, long questionId) {
        Question question = questions.findById(questionId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy câu hỏi"));
        if (!question.isExamCopy()) throw new IllegalArgumentException("Chỉ đánh dấu được câu hỏi thuộc một đề");
        if (reviews.find(userId, questionId).isEmpty() && !exams.containsPublishedQuestion(questionId)) throw new SecurityException("Bạn không có quyền truy cập câu hỏi này");
        return question;
    }
}
