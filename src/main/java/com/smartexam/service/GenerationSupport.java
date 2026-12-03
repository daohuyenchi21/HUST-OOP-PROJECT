package com.smartexam.service;

import com.smartexam.dao.QuestionDao;
import com.smartexam.model.Question;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class GenerationSupport {
    private GenerationSupport() {}

    static List<Question> candidates(QuestionDao dao, GenerationRequest request, Random random,
                                     Comparator<Question> comparator) {
        List<Question> mcq = new ArrayList<>(dao.approvedCandidates(request.topicIds(), request.tags(), "MCQ", request.minDifficulty(), request.maxDifficulty()));
        List<Question> tf = new ArrayList<>(dao.approvedCandidates(request.topicIds(), request.tags(), "TF", request.minDifficulty(), request.maxDifficulty()));
        if (comparator == null) { Collections.shuffle(mcq, random); Collections.shuffle(tf, random); }
        else { mcq.sort(comparator); tf.sort(comparator); }
        int wantedMcq = (int) Math.round(request.count() * 0.65);
        int wantedTf = request.count() - wantedMcq;
        List<Question> selected = new ArrayList<>();
        take(selected, mcq, wantedMcq);
        take(selected, tf, wantedTf);
        if (selected.size() < request.count()) {
            List<Question> remaining = new ArrayList<>();
            remaining.addAll(mcq); remaining.addAll(tf); remaining.removeAll(selected);
            Collections.shuffle(remaining, random);
            take(selected, remaining, request.count() - selected.size());
        }
        if (selected.size() < request.count()) {
            throw new IllegalArgumentException("Ngân hàng chỉ có " + selected.size() + " câu phù hợp, cần " + request.count());
        }
        Collections.shuffle(selected, random);
        return selected;
    }

    /**
     * Chia đều số câu cho các chủ đề đã chọn (xoay vòng từng câu một, nên chênh lệch giữa hai chủ đề không quá 1 câu
     * trừ khi một chủ đề hết câu), giữ tỷ lệ 65% MCQ / 35% TF trên toàn đề khi ngân hàng cho phép.
     * Câu của cùng chủ đề đứng liền nhau, các chủ đề theo thứ tự đã chọn.
     */
    static List<Question> evenByTopic(QuestionDao dao, GenerationRequest request, Random random) {
        Map<Long, List<Question>> mcq = new LinkedHashMap<>();
        Map<Long, List<Question>> tf = new LinkedHashMap<>();
        for (Long topic : request.topicIds()) { mcq.put(topic, new ArrayList<>()); tf.put(topic, new ArrayList<>()); }
        for (Question q : dao.approvedCandidates(request.topicIds(), request.tags(), "MCQ", request.minDifficulty(), request.maxDifficulty())) mcq.computeIfAbsent(q.getTopicId(), k -> new ArrayList<>()).add(q);
        for (Question q : dao.approvedCandidates(request.topicIds(), request.tags(), "TF", request.minDifficulty(), request.maxDifficulty())) tf.computeIfAbsent(q.getTopicId(), k -> new ArrayList<>()).add(q);
        mcq.values().forEach(list -> Collections.shuffle(list, random));
        tf.values().forEach(list -> Collections.shuffle(list, random));
        List<Long> rotation = new ArrayList<>(mcq.keySet());
        for (Long topic : tf.keySet()) if (!rotation.contains(topic)) rotation.add(topic);
        Collections.shuffle(rotation, random);
        int wantedMcq = (int) Math.round(request.count() * 0.65);
        int pickedMcq = 0;
        Map<Long, List<Question>> chosen = new LinkedHashMap<>();
        int total = 0;
        boolean progressed = true;
        while (total < request.count() && progressed) {
            progressed = false;
            for (Long topic : rotation) {
                if (total >= request.count()) break;
                List<Question> m = mcq.getOrDefault(topic, List.of());
                List<Question> t = tf.getOrDefault(topic, List.of());
                boolean preferMcq = pickedMcq < wantedMcq;
                List<Question> source = preferMcq ? (!m.isEmpty() ? m : t) : (!t.isEmpty() ? t : m);
                if (source.isEmpty()) continue;
                Question q = source.remove(source.size() - 1);
                if (q.getQtype().equals("MCQ")) pickedMcq++;
                chosen.computeIfAbsent(topic, k -> new ArrayList<>()).add(q);
                total++;
                progressed = true;
            }
        }
        if (total < request.count()) throw new IllegalArgumentException("Ngân hàng chỉ có " + total + " câu phù hợp, cần " + request.count());
        List<Question> result = new ArrayList<>();
        for (Long topic : request.topicIds()) {
            List<Question> list = chosen.get(topic);
            if (list == null) continue;
            Collections.shuffle(list, random);
            result.addAll(list);
        }
        for (Map.Entry<Long, List<Question>> entry : chosen.entrySet()) if (!request.topicIds().contains(entry.getKey())) result.addAll(entry.getValue());
        return result;
    }

    static Comparator<Question> balancedTopicOrder(List<Long> topicIds) {
        Map<Long,Integer> ranks = new LinkedHashMap<>();
        for (int i=0;i<topicIds.size();i++) ranks.put(topicIds.get(i), i);
        return Comparator.comparingInt(q -> ranks.getOrDefault(q.getTopicId(), Integer.MAX_VALUE));
    }

    private static void take(List<Question> target,List<Question> source,int count){
        target.addAll(source.subList(0,Math.min(count,source.size())));
    }
}
