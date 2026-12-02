package com.smartexam.service;

import com.smartexam.dao.AttemptDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.exception.InvalidRequestException;
import com.smartexam.exception.NotEnoughDataException;
import com.smartexam.exception.NotEnoughQuestionsException;
import com.smartexam.model.LearningProgress;
import com.smartexam.model.PrivateAudience;
import com.smartexam.model.Question;
import com.smartexam.util.QuotaAllocator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Sinh đề tập trung vào phần yếu của một sinh viên cụ thể.
 * <ol>
 *   <li>Đọc mastery theo topic của sinh viên đích (không phải của Admin tạo đề).</li>
 *   <li>Trọng số mỗi topic = (1 − mastery) + {@value #BASE_WEIGHT}; topic chưa làm có mastery {@value #UNKNOWN_MASTERY}.</li>
 *   <li>Chia số câu cho từng topic theo trọng số bằng {@link QuotaAllocator}, riêng cho nhóm MCQ và TF.</li>
 *   <li>Trong mỗi topic: xáo trộn rồi ưu tiên câu chưa làm hoặc chưa đạt điểm tối đa.</li>
 * </ol>
 */
public final class WeaknessExamGenerator implements ExamGenerator {
    /** Mastery giả định cho topic sinh viên chưa làm câu nào (trung tính). */
    static final double UNKNOWN_MASTERY = 0.5;
    /** Trọng số cộng thêm để topic đã thành thạo vẫn có vài câu ôn lại. */
    static final double BASE_WEIGHT = 0.1;

    private final QuestionDao questions;
    private final AttemptDao attempts;
    private final Random random;

    public WeaknessExamGenerator(QuestionDao questions, AttemptDao attempts) {
        this(questions, attempts, new Random());
    }

    /** Cho phép test truyền {@link Random} có seed cố định. */
    public WeaknessExamGenerator(QuestionDao questions, AttemptDao attempts, Random random) {
        this.questions = questions;
        this.attempts = attempts;
        this.random = random;
    }

    @Override
    public List<Question> generate(GenerationRequest request) throws NotEnoughDataException, NotEnoughQuestionsException {
        if (!(request.audience() instanceof PrivateAudience target)) {
            throw new InvalidRequestException("Chọn sinh viên cho đề theo phần yếu", "strategy=WEAKNESS");
        }
        Map<Long, Double> mastery = masteryByTopic(target);
        Map<Long, Double> bestScores = attempts.bestScores(target.getStudentId());
        UnmasteredFirstComparator unmasteredFirst = new UnmasteredFirstComparator(bestScores);

        List<Question> mcq = questions.approvedCandidates(request.topicIds(), request.tags(), "MCQ");
        List<Question> tf = questions.approvedCandidates(request.topicIds(), request.tags(), "TF");
        int wantedMcq = GenerationSupport.wantedMcq(request.count());

        List<Question> selected = new ArrayList<>();
        selected.addAll(pickByWeakness(mcq, wantedMcq, mastery, unmasteredFirst));
        selected.addAll(pickByWeakness(tf, request.count() - wantedMcq, mastery, unmasteredFirst));
        return GenerationSupport.complete(selected, mcq, tf, request, random);
    }

    /** Mastery của các topic sinh viên đã làm. Chưa làm câu nào ở mọi topic → không đủ dữ liệu. */
    private Map<Long, Double> masteryByTopic(PrivateAudience target) throws NotEnoughDataException {
        Map<Long, Double> mastery = new HashMap<>();
        for (LearningProgress progress : attempts.progress(target.getStudentId())) {
            if (progress.possible() > 0) mastery.put(progress.topicId(), progress.mastery());
        }
        if (mastery.isEmpty()) {
            throw new NotEnoughDataException("Sinh viên " + target.getUsername()
                    + " chưa có lượt làm bài, hãy dùng chiến lược Ngẫu nhiên", "studentId=" + target.getStudentId());
        }
        return mastery;
    }

    /** Chia {@code wanted} câu của một nhóm (MCQ hoặc TF) cho các topic theo độ yếu. */
    private List<Question> pickByWeakness(List<Question> pool, int wanted, Map<Long, Double> mastery,
                                          UnmasteredFirstComparator unmasteredFirst) {
        Map<Long, List<Question>> byTopic = new LinkedHashMap<>();
        for (Question question : pool) byTopic.computeIfAbsent(question.getTopicId(), id -> new ArrayList<>()).add(question);

        Map<Long, Double> weights = new LinkedHashMap<>();
        Map<Long, Integer> available = new LinkedHashMap<>();
        for (Map.Entry<Long, List<Question>> entry : byTopic.entrySet()) {
            weights.put(entry.getKey(), weight(mastery.getOrDefault(entry.getKey(), UNKNOWN_MASTERY)));
            available.put(entry.getKey(), entry.getValue().size());
        }
        Map<Long, Integer> quota = QuotaAllocator.allocate(weights, available, wanted);

        List<Question> picked = new ArrayList<>();
        for (Map.Entry<Long, List<Question>> entry : byTopic.entrySet()) {
            List<Question> topicQuestions = new ArrayList<>(entry.getValue());
            Collections.shuffle(topicQuestions, random);
            topicQuestions.sort(unmasteredFirst);   // ổn định: giữ thứ tự ngẫu nhiên giữa các câu bằng nhau
            GenerationSupport.take(picked, topicQuestions, quota.getOrDefault(entry.getKey(), 0));
        }
        return picked;
    }

    static double weight(double mastery) {
        return (1.0 - mastery) + BASE_WEIGHT;
    }
}
