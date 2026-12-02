package com.smartexam.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;
import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.ExamDao;
import com.smartexam.exception.AttemptLimitException;
import com.smartexam.exception.ExamAccessDeniedException;
import com.smartexam.exception.ExamTimeExpiredException;
import com.smartexam.exception.InvalidRequestException;
import com.smartexam.model.Answer;
import com.smartexam.model.AnswerInput;
import com.smartexam.model.Attempt;
import com.smartexam.model.Exam;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.model.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Quy trình làm bài: bắt đầu → nộp → chấm → xem lại.
 * <ul>
 *   <li>Server ghi giờ bắt đầu ({@link #start}) và tự kiểm tra hạn nộp ({@link #submit}),
 *       không tin đồng hồ của trình duyệt.</li>
 *   <li>Số lượt làm và việc xem đáp án do {@link AttemptPolicy} của đề quyết định.</li>
 * </ul>
 */
public final class GradingService {
    /** Cho phép nộp trễ chừng này giây so với hạn chót, bù cho độ trễ mạng và tự nộp khi hết giờ. */
    public static final int GRACE_SECONDS = 30;

    public record SubmittedAnswer(long questionId, JsonElement selected) {}

    /** Kết quả chấm. {@code answersRevealed = false} thì {@code results} không chứa đáp án và lời giải. */
    public record Submission(Attempt attempt, double maxScore, List<Map<String, Object>> results,
                             boolean answersRevealed, String mode) {}

    /** Lượt đang làm trả cho giao diện; {@code deadline} do server tính, đồng hồ đếm theo giá trị này. */
    public record StartedAttempt(long attemptId, long examId, String startedAt, String deadline,
                                 long remainingSec, int timeLimitSec, String mode) {}

    private final ExamDao exams;
    private final AttemptDao attempts;
    private final ExamService examService;
    private final Clock clock;

    public GradingService(ExamDao exams, AttemptDao attempts, ExamService examService) {
        this(exams, attempts, examService, Clock.systemUTC());
    }

    /** Nạp chồng constructor: test truyền {@link Clock} cố định để giả lập hết giờ. */
    public GradingService(ExamDao exams, AttemptDao attempts, ExamService examService, Clock clock) {
        this.exams = exams;
        this.attempts = attempts;
        this.examService = examService;
        this.clock = clock;
    }

    /**
     * Bắt đầu (hoặc tiếp tục) làm đề. Lượt đang làm còn hạn thì trả lại lượt đó, nên tải lại trang
     * không làm mất giờ. Lượt đang làm đã quá hạn bị đóng với 0 điểm trước khi xét lượt mới.
     */
    public StartedAttempt start(long examId, User user)
            throws ExamAccessDeniedException, AttemptLimitException {
        Exam exam = examFor(examId, user);
        AttemptPolicy policy = AttemptPolicies.forExam(exam);
        Instant now = clock.instant();

        Optional<Attempt> open = attempts.findInProgress(examId, user.getId());
        if (open.isPresent()) {
            if (!isLate(exam, open.get(), now)) return view(exam, open.get(), policy, now);
            attempts.closeExpired(open.get().id(), now);
        }
        policy.checkCanStart(exam, attempts.forExam(examId, user.getId()));
        return view(exam, attempts.start(examId, user.getId(), now), policy, now);
    }

    /** Chấm và lưu bài nộp của lượt đang làm. Phải bắt đầu trước, và nộp trong hạn. */
    public Submission submit(long examId, User user, List<SubmittedAnswer> submitted)
            throws ExamAccessDeniedException, ExamTimeExpiredException, InvalidRequestException {
        Exam exam = examFor(examId, user);
        Attempt attempt = attempts.findInProgress(examId, user.getId()).orElseThrow(() ->
                new InvalidRequestException("Bạn chưa bắt đầu làm đề này hoặc bài đã được nộp",
                        "examId=" + examId + ", userId=" + user.getId()));
        Instant now = clock.instant();
        if (isLate(exam, attempt, now)) {
            throw new ExamTimeExpiredException("Đã hết giờ làm bài", "attemptId=" + attempt.id() + ", deadline=" + deadline(exam, attempt));
        }

        Map<Long, JsonElement> inputs = new HashMap<>();
        if (submitted != null) for (SubmittedAnswer answer : submitted) inputs.put(answer.questionId(), answer.selected());

        AttemptPolicy policy = AttemptPolicies.forExam(exam);
        boolean reveal = policy.revealAnswers(exam);
        List<AttemptDao.ScoredAnswer> scored = new ArrayList<>();
        List<Map<String, Object>> results = new ArrayList<>();
        List<Question> questions = exams.questions(examId);
        for (Question question : questions) {
            JsonElement selected = inputs.getOrDefault(question.getId(), JsonNull.INSTANCE);
            if (selected == null) selected = JsonNull.INSTANCE;
            // Đa hình: MultipleChoiceQuestion và TrueFalseQuestion chấm theo quy tắc riêng.
            double score = question.calculateScore(new AnswerInput(selected));
            scored.add(new AttemptDao.ScoredAnswer(question.getId(), selected.toString(), score));
            results.add(result(question, selected, score, reveal));
        }
        Attempt saved = attempts.submit(attempt.id(), scored, now);
        return new Submission(saved, questions.size(), results, reveal, policy.mode());
    }

    /** Xem lại một lượt đã nộp: chỉ chủ lượt làm hoặc người quản lý đề. Đáp án hiện theo luật làm bài. */
    public Submission review(long attemptId, User user) throws ExamAccessDeniedException, InvalidRequestException {
        Attempt attempt = attempts.findById(attemptId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt làm bài"));
        if (!user.canManageExams() && attempt.studentId() != user.getId()) {
            throw new ExamAccessDeniedException("Bạn không có quyền xem kết quả này", "attemptId=" + attemptId + ", userId=" + user.getId());
        }
        if (!attempt.submitted()) {
            throw new InvalidRequestException("Bài làm chưa được nộp", "attemptId=" + attemptId);
        }
        Exam exam = exams.findById(attempt.examId()).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề"));
        AttemptPolicy policy = AttemptPolicies.forExam(exam);
        // Người quản lý đề luôn xem được đáp án; sinh viên thì theo luật của đề.
        boolean reveal = user.canManageExams() || policy.revealAnswers(exam);

        Map<Long, Answer> stored = new HashMap<>();
        for (Answer answer : attempts.answers(attemptId)) stored.put(answer.questionId(), answer);
        List<Question> questions = exams.questions(attempt.examId());
        List<Map<String, Object>> results = new ArrayList<>();
        for (Question question : questions) {
            Answer answer = stored.get(question.getId());
            JsonElement selected = answer == null ? JsonNull.INSTANCE : JsonParser.parseString(answer.selected());
            results.add(result(question, selected, answer == null ? 0 : answer.score(), reveal));
        }
        return new Submission(attempt, questions.size(), results, reveal, policy.mode());
    }

    /** Đề phải tồn tại, người dùng được làm bài và thuộc đối tượng nhận đề. */
    private Exam examFor(long examId, User user) throws ExamAccessDeniedException {
        if (!user.canTakeExams()) {
            throw new ExamAccessDeniedException("Tài khoản này chỉ quản lý đề, không thực hiện bài thi", "userId=" + user.getId());
        }
        Exam exam = exams.findById(examId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề"));
        examService.requireAccess(exam, user);
        return exam;
    }

    /** Hạn chót = giờ bắt đầu + thời gian làm bài. Đề không giới hạn giờ thì không có hạn. */
    private Instant deadline(Exam exam, Attempt attempt) {
        Instant started = Instant.parse(attempt.startedAt());
        return exam.timeLimitSec() <= 0 ? Instant.MAX : started.plusSeconds(exam.timeLimitSec());
    }

    private boolean isLate(Exam exam, Attempt attempt, Instant now) {
        Instant deadline = deadline(exam, attempt);
        return deadline != Instant.MAX && now.isAfter(deadline.plusSeconds(GRACE_SECONDS));
    }

    private StartedAttempt view(Exam exam, Attempt attempt, AttemptPolicy policy, Instant now) {
        Instant deadline = deadline(exam, attempt);
        long remaining = deadline == Instant.MAX ? -1 : Math.max(0, Duration.between(now, deadline).getSeconds());
        return new StartedAttempt(attempt.id(), exam.id(), attempt.startedAt(),
                deadline == Instant.MAX ? null : deadline.toString(), remaining, exam.timeLimitSec(), policy.mode());
    }

    private Map<String, Object> result(Question question, JsonElement selected, double score, boolean reveal) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("questionId", question.getId());
        value.put("content", question.getContent());
        value.put("qtype", question.getQtype());
        value.put("selected", selected);
        value.put("score", score);
        if (!reveal) return value;   // Đề thi: sinh viên chỉ thấy điểm từng câu, không thấy đáp án và lời giải.
        value.put("analysis", question.getAnalysis());
        value.put("hint", question.getHint());
        value.put("reasoning", question.getReasoning());
        value.put("solution", question.getSolution());
        if (question instanceof MultipleChoiceQuestion mcq) {
            value.put("correctAnswer", mcq.getCorrectIndex());
            value.put("explanations", mcq.getOptions().stream().map(MultipleChoiceQuestion.Option::explanation).toList());
        } else if (question instanceof TrueFalseQuestion tf) {
            value.put("correctAnswer", tf.getStatements().stream().map(TrueFalseQuestion.Statement::answer).toList());
            value.put("explanations", tf.getStatements().stream().map(TrueFalseQuestion.Statement::explanation).toList());
        }
        return value;
    }
}
