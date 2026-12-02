package com.smartexam.service;

import com.smartexam.dao.QuestionDao;
import com.smartexam.exception.NotEnoughQuestionsException;
import com.smartexam.model.Question;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class GenerationSupport {
    /** Tỷ lệ câu trắc nghiệm mặc định; phần còn lại là câu đúng/sai. */
    static final double MCQ_RATIO = 0.65;

    private GenerationSupport() {}

    static int wantedMcq(int count) { return (int) Math.round(count * MCQ_RATIO); }

    static List<Question> candidates(QuestionDao dao, GenerationRequest request, Random random,
                                     Comparator<Question> comparator) throws NotEnoughQuestionsException {
        List<Question> mcq = new ArrayList<>(dao.approvedCandidates(request.topicIds(), request.tags(), "MCQ"));
        List<Question> tf = new ArrayList<>(dao.approvedCandidates(request.topicIds(), request.tags(), "TF"));
        if (comparator == null) { Collections.shuffle(mcq, random); Collections.shuffle(tf, random); }
        else { mcq.sort(comparator); tf.sort(comparator); }
        int wantedMcq = wantedMcq(request.count());
        int wantedTf = request.count() - wantedMcq;
        List<Question> selected = new ArrayList<>();
        take(selected, mcq, wantedMcq);
        take(selected, tf, wantedTf);
        return complete(selected, mcq, tf, request, random);
    }

    /**
     * Bù câu còn thiếu từ phần chưa chọn của hai nhóm (ngẫu nhiên), rồi xáo trộn thứ tự trong đề.
     * Vẫn thiếu thì ném {@link NotEnoughQuestionsException}.
     */
    static List<Question> complete(List<Question> selected, List<Question> mcq, List<Question> tf,
                                   GenerationRequest request, Random random) throws NotEnoughQuestionsException {
        if (selected.size() < request.count()) {
            List<Question> remaining = new ArrayList<>();
            remaining.addAll(mcq); remaining.addAll(tf); remaining.removeAll(selected);
            Collections.shuffle(remaining, random);
            take(selected, remaining, request.count() - selected.size());
        }
        if (selected.size() < request.count()) {
            throw new NotEnoughQuestionsException(selected.size(), request.count(),
                    "strategy=" + request.strategy() + ", topicIds=" + request.topicIds() + ", tags=" + request.tags());
        }
        Collections.shuffle(selected, random);
        return selected;
    }

    static Comparator<Question> balancedTopicOrder(List<Long> topicIds) {
        Map<Long,Integer> ranks = new LinkedHashMap<>();
        for (int i=0;i<topicIds.size();i++) ranks.put(topicIds.get(i), i);
        return Comparator.comparingInt(q -> ranks.getOrDefault(q.getTopicId(), Integer.MAX_VALUE));
    }

    static void take(List<Question> target,List<Question> source,int count){
        target.addAll(source.subList(0,Math.max(0,Math.min(count,source.size()))));
    }
}
