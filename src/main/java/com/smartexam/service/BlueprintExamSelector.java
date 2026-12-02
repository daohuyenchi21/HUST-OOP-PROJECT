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
 */
public final class BlueprintExamSelector {
    private static final double[] TARGET_DIFFICULTY = {0.35, 0.50, 0.15};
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
                int d = Math.max(1, Math.min(3, q.getDifficulty())) - 1;
                double topicLoad = (perTopic.getOrDefault(q.getTopicId(), 0) + 1) / weight.get(q.getTopicId());
                double mixPenalty = Math.max(0, (difficulty[d] + 1.0) / (selected.size() + 1) - TARGET_DIFFICULTY[d]) * 60;
                double score = usageOf(q.getId()) * 12 + topicLoad * 15 + mixPenalty + random.nextDouble();
                if (score < bestScore) { bestScore = score; best = q; }
            }
            selected.add(best);
            left[best.getQtype().equals("MCQ") ? 0 : 1]--;
            perTopic.merge(best.getTopicId(), 1, Integer::sum);
            difficulty[Math.max(1, Math.min(3, best.getDifficulty())) - 1]++;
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
