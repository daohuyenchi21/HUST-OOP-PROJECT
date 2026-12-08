package com.smartexam.service;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.ProgressDao;
import com.smartexam.dao.ProgressDao.AttemptRow;
import com.smartexam.dao.ProgressDao.Latest;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.Course;
import com.smartexam.model.Topic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Tiến độ học theo môn → chủ đề → tag.
 *
 * <p>Thành thạo của một chủ đề hoặc tag là điểm trung bình của <b>lần trả lời gần nhất</b> của từng câu đã gặp
 * (các bản sao của một câu trong nhiều đề tính là một câu; lượt làm lại được tính). Độ phủ là số câu đã gặp trên số câu
 * đã duyệt của ngân hàng. Chủ đề hoặc tag chỉ được xếp "yếu nhất" khi đã gặp ít nhất {@link #MIN_ANSWERED} câu.
 */
public final class ProgressService {
    public static final int MIN_ANSWERED = 3;
    private final ProgressDao progress;
    private final CourseDao courses;
    private final TopicDao topics;

    public ProgressService(ProgressDao progress, CourseDao courses, TopicDao topics) {
        this.progress = progress; this.courses = courses; this.topics = topics;
    }

    private static final class Stat {
        long answered; double earned; String lastAt;
        void add(Latest latest) {
            answered++; earned += latest.score();
            if (lastAt == null || latest.submittedAt() != null && latest.submittedAt().compareTo(lastAt) > 0) lastAt = latest.submittedAt();
        }
        Double mastery() { return answered == 0 ? null : earned / answered; }
    }

    /** Mỗi môn một dòng cho các tab: số câu đã duyệt, đã gặp và thành thạo chung. */
    public List<Map<String, Object>> overview(long studentId) {
        List<Latest> latest = progress.latestAnswers(studentId);
        Map<Long, Stat> byCourse = new HashMap<>();
        for (Latest item : latest) byCourse.computeIfAbsent(item.courseId(), k -> new Stat()).add(item);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Course course : courses.findAll()) {
            if (topics.findByCourse(course.id()).isEmpty()) continue;
            Stat stat = byCourse.getOrDefault(course.id(), new Stat());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", course.id()); row.put("code", course.code()); row.put("name", course.name());
            row.put("approved", progress.approvedByTopic(course.id()).values().stream().mapToLong(Long::longValue).sum());
            row.put("answered", stat.answered); row.put("mastery", stat.mastery());
            row.put("reviewCount", progress.reviewCount(studentId, course.id()));
            rows.add(row);
        }
        return rows;
    }

    public Map<String, Object> course(long studentId, long courseId) {
        Course course = courses.findById(courseId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy môn học"));
        List<Topic> courseTopics = topics.findByCourse(courseId);
        Map<Long, Long> approved = progress.approvedByTopic(courseId);
        Map<Long, Map<String, Long>> approvedTags = new HashMap<>();
        Map<String, String> tagType = new HashMap<>();
        for (ProgressDao.TagCount row : progress.approvedByTopicAndTag(courseId)) {
            approvedTags.computeIfAbsent(row.topicId(), k -> new TreeMap<>()).put(row.name(), row.count());
            tagType.put(row.name(), row.type());
        }
        Map<Long, List<String[]>> tagsOf = progress.tagsOfAnswered(studentId);
        List<Latest> mine = progress.latestAnswers(studentId).stream().filter(item -> item.courseId() == courseId).toList();

        Map<Long, Stat> topicStats = new HashMap<>();
        Map<Long, Map<String, Stat>> tagStats = new HashMap<>();
        Map<String, Stat> courseTags = new TreeMap<>();
        for (Latest item : mine) {
            topicStats.computeIfAbsent(item.topicId(), k -> new Stat()).add(item);
            for (String[] tag : tagsOf.getOrDefault(item.questionId(), List.of())) {
                tagStats.computeIfAbsent(item.topicId(), k -> new TreeMap<>()).computeIfAbsent(tag[0], k -> new Stat()).add(item);
                courseTags.computeIfAbsent(tag[0], k -> new Stat()).add(item);
                tagType.putIfAbsent(tag[0], tag[1]);
            }
        }

        List<Map<String, Object>> topicRows = new ArrayList<>();
        for (Topic topic : courseTopics) {
            Stat stat = topicStats.getOrDefault(topic.id(), new Stat());
            Map<String, Stat> answeredTags = tagStats.getOrDefault(topic.id(), Map.of());
            Map<String, Long> bankTags = approvedTags.getOrDefault(topic.id(), Map.of());
            java.util.Set<String> names = new java.util.TreeSet<>(bankTags.keySet());
            names.addAll(answeredTags.keySet());
            List<Map<String, Object>> tagRows = new ArrayList<>();
            for (String name : names) {
                Stat tagStat = answeredTags.getOrDefault(name, new Stat());
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("name", name); row.put("type", tagType.getOrDefault(name, "SKILL"));
                row.put("approved", bankTags.getOrDefault(name, 0L)); row.put("answered", tagStat.answered); row.put("mastery", tagStat.mastery());
                tagRows.add(row);
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", topic.id()); row.put("name", topic.name()); row.put("orderIndex", topic.orderIndex()); row.put("hasSummary", topic.hasSummary());
            row.put("approved", approved.getOrDefault(topic.id(), 0L)); row.put("answered", stat.answered);
            row.put("mastery", stat.mastery()); row.put("lastAt", stat.lastAt); row.put("tags", tagRows);
            topicRows.add(row);
        }

        List<Map<String, Object>> weakestTopics = topicRows.stream()
            .filter(row -> (Long) row.get("answered") >= MIN_ANSWERED)
            .sorted(Comparator.comparingDouble(row -> (Double) row.get("mastery")))
            .limit(3).map(row -> Map.<String, Object>of("id", row.get("id"), "name", row.get("name"), "mastery", row.get("mastery"), "answered", row.get("answered"))).toList();
        List<Map<String, Object>> weakestTags = new ArrayList<>();
        courseTags.entrySet().stream().filter(entry -> entry.getValue().answered >= MIN_ANSWERED)
            .sorted(Comparator.comparingDouble(entry -> entry.getValue().mastery()))
            .limit(3).forEach(entry -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("name", entry.getKey()); row.put("type", tagType.getOrDefault(entry.getKey(), "SKILL"));
                row.put("mastery", entry.getValue().mastery()); row.put("answered", entry.getValue().answered);
                weakestTags.add(row);
            });

        List<AttemptRow> attempts = progress.attempts(studentId).stream().filter(row -> row.courseId() != null && row.courseId() == courseId).toList();
        List<AttemptRow> exams = attempts.stream().filter(row -> !"REVIEW".equals(row.kind()) && row.maxScore() > 0).toList();
        Double average = exams.isEmpty() ? null : exams.stream().mapToDouble(row -> row.score() / row.maxScore()).average().orElse(0) * 100;

        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> courseInfo = new LinkedHashMap<>();
        courseInfo.put("id", course.id()); courseInfo.put("code", course.code()); courseInfo.put("name", course.name());
        result.put("course", courseInfo);
        result.put("approved", approved.values().stream().mapToLong(Long::longValue).sum());
        result.put("answered", (long) mine.size());
        result.put("examAttempts", (long) exams.size());
        result.put("averagePercent", average);
        result.put("reviewCount", progress.reviewCount(studentId, courseId));
        result.put("topics", topicRows);
        result.put("weakestTopics", weakestTopics);
        result.put("weakestTags", weakestTags);
        result.put("history", attempts.stream().limit(5).toList());
        return result;
    }
}
