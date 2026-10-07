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
        List<Question> mcq = new ArrayList<>(dao.approvedCandidates(request.topicIds(), request.tags(), "MCQ"));
        List<Question> tf = new ArrayList<>(dao.approvedCandidates(request.topicIds(), request.tags(), "TF"));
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

    static Comparator<Question> balancedTopicOrder(List<Long> topicIds) {
        Map<Long,Integer> ranks = new LinkedHashMap<>();
        for (int i=0;i<topicIds.size();i++) ranks.put(topicIds.get(i), i);
        return Comparator.comparingInt(q -> ranks.getOrDefault(q.getTopicId(), Integer.MAX_VALUE));
    }

    private static void take(List<Question> target,List<Question> source,int count){
        target.addAll(source.subList(0,Math.min(count,source.size())));
    }
}
