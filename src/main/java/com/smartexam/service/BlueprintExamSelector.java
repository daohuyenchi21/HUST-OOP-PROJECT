package com.smartexam.service;

import com.smartexam.model.Question;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Chọn câu cho một loạt đề: câu ít được dùng nhất trước (giảm trùng giữa các đề), rải đều theo topic
 * (trọng số căn bậc hai của số câu mỗi topic) và bám tỷ lệ độ khó 35/50/15. Cùng seed cho cùng kết quả.
 * Độ khó thang 1..10 chia làm 3 nhóm: dễ 1-3, vừa 4-5, khó 6-10 (xem docs/reference/difficulty.md).
 */
public final class BlueprintExamSelector {
    private static final double[] TARGET_DIFFICULTY = {0.35, 0.50, 0.15};
    public static final String[] BAND_NAMES = {"dễ 1-3", "vừa 4-5", "khó 6-10"};

    /** 0 = dễ (1-3), 1 = vừa (4-5), 2 = khó (6-10). */
    public static int band(int difficulty) { return difficulty <= 3 ? 0 : difficulty <= 5 ? 1 : 2; }
    private final Random random;
    private final Map<Long, Integer> usage = new HashMap<>();

    public BlueprintExamSelector(long seed) { this.random = new Random(seed); }

    public int usageOf(long questionId) { return usage.getOrDefault(questionId, 0); }

    public List<Question> next(List<Question> pool, int count, double mcqShare) {
        List<Question> mcq = pool.stream().filter(q -> q.getQtype().equals("MCQ")).toList();
        List<Question> tf = pool.stream().filter(q -> q.getQtype().equals("TF")).toList();
        int wantedMcq = Math.min((int) Math.round(count * mcqShare), mcq.size());
        int wantedTf = Math.min(count - wantedMcq, tf.size());
        wantedMcq = Math.min(count - wantedTf, mcq.size());
        if (wantedMcq + wantedTf < count) throw new IllegalArgumentException("Ngân hàng chỉ có " + (wantedMcq + wantedTf) + " câu, cần " + count);

        Map<Long, Double> weight = new HashMap<>();
        Map<Long, Integer> topicSize = new HashMap<>();
        for (Question q : pool) topicSize.merge(q.getTopicId(), 1, Integer::sum);
        topicSize.forEach((topic, size) -> weight.put(topic, Math.sqrt(size)));

        List<Question> selected = new ArrayList<>();
        Map<Long, Integer> perTopic = new HashMap<>();
        int[] difficulty = new int[3];
        int[] left = {wantedMcq, wantedTf};
        while (selected.size() < count) {
            Question best = null;
            double bestScore = Double.MAX_VALUE;
            for (Question q : pool) {
                int type = q.getQtype().equals("MCQ") ? 0 : 1;
                if (left[type] == 0 || selected.contains(q)) continue;
                int d = band(q.getDifficulty());
                double topicLoad = (perTopic.getOrDefault(q.getTopicId(), 0) + 1) / weight.get(q.getTopicId());
                double mixPenalty = Math.max(0, (difficulty[d] + 1.0) / (selected.size() + 1) - TARGET_DIFFICULTY[d]) * 60;
                double score = usageOf(q.getId()) * 12 + topicLoad * 15 + mixPenalty + random.nextDouble();
                if (score < bestScore) { bestScore = score; best = q; }
            }
            selected.add(best);
            left[best.getQtype().equals("MCQ") ? 0 : 1]--;
            perTopic.merge(best.getTopicId(), 1, Integer::sum);
            difficulty[band(best.getDifficulty())]++;
        }
        selected.forEach(q -> usage.merge(q.getId(), 1, Integer::sum));
        List<Question> ordered = new ArrayList<>(selected.stream().filter(q -> q.getQtype().equals("MCQ")).toList());
        List<Question> tfs = new ArrayList<>(selected.stream().filter(q -> q.getQtype().equals("TF")).toList());
        Collections.shuffle(ordered, random);
        Collections.shuffle(tfs, random);
        ordered.addAll(tfs);
        return ordered;
    }
}
