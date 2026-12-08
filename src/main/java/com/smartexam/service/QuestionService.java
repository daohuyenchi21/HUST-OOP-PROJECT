package com.smartexam.service;

import com.smartexam.dao.CourseDao;
import com.smartexam.dao.QuestionDao;
import com.smartexam.dao.TagDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.model.Course;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.Tag;
import com.smartexam.model.Topic;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.service.ExtractionResult.ImportError;
import com.smartexam.util.QuestionFingerprint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Nhập câu hỏi từ TXT/JSON vào ngân hàng.
 *
 * <p>Mã lỗi ở bước này: UNKNOWN_COURSE, AMBIGUOUS_COURSE, UNKNOWN_TOPIC, DUPLICATE_ID.
 * Nhập lại cùng một file là an toàn: câu có {@code ID} được cập nhật tại chỗ (hoặc bỏ qua nếu không đổi),
 * câu không có ID bị bỏ qua nếu trùng nội dung với câu đã có trong cùng môn.
 */
public final class QuestionService {
    /**
     * @param imported số câu mới được thêm
     * @param updated  số câu có ID đã tồn tại và được cập nhật
     * @param skipped  số câu bị bỏ qua vì không đổi hoặc trùng nội dung
     * @param ids      id của các câu được thêm hoặc cập nhật (rỗng khi {@code dryRun})
     * @param dryRun   true nếu chỉ kiểm tra, không ghi DB
     */
    public record ImportReport(int imported, int updated, int skipped, List<Long> ids,
                               List<ImportError> errors, List<ImportError> warnings, boolean dryRun,
                               List<PreviewItem> preview, int previewTotal) {
        public ImportReport(int imported, int updated, int skipped, List<Long> ids,
                            List<ImportError> errors, List<ImportError> warnings, boolean dryRun) {
            this(imported, updated, skipped, ids, errors, warnings, dryRun, List.of(), 0);
        }
    }

    /**
     * Một câu (một block của file) khi kiểm tra trước, để người nhập xem nội dung trước khi ghi.
     *
     * @param status   NEW (sẽ thêm), UPDATE (ghi đè câu cũ), SKIP (không đổi hoặc trùng nội dung) hoặc ERROR (bị bỏ vì lỗi)
     * @param question câu đã đọc được từ file (null nếu block không đọc được, khi đó xem {@code raw})
     * @param existing câu đang có trong ngân hàng mà câu này ghi đè hoặc trùng (null nếu không có), để so sánh trước/sau
     * @param raw      nội dung gốc của block trong file JSON khi block không đọc được
     */
    public record PreviewItem(int block, int line, String status, Question question, String courseCode, String topicName,
                              Long existingId, Question existing, String existingTopicName, String raw,
                              List<ImportError> errors, List<ImportError> warnings) {}

    /** Số block tối đa đưa vào bản xem trước của một file, để phản hồi không quá lớn. */
    public static final int PREVIEW_LIMIT = 500;

    private static final class Slot {
        String status = "ERROR";
        Question question;
        String courseCode, topicName, existingTopicName;
        Question existing;
    }

    private final QuestionDao questions;
    private final TopicDao topics;
    private final CourseDao courses;
    private final TagDao tags;
    private final ExtractorFactory extractors;

    public QuestionService(QuestionDao questions, TopicDao topics, CourseDao courses, TagDao tags, ExtractorFactory extractors) {
        this.questions = questions;
        this.topics = topics;
        this.courses = courses;
        this.tags = tags;
        this.extractors = extractors;
    }

    public ImportReport importContent(String filename, String content) { return run(filename, content, false); }

    /** Chạy đúng quy trình nhập nhưng không ghi DB. */
    public ImportReport preview(String filename, String content) { return run(filename, content, true); }

    private ImportReport run(String filename, String content, boolean dryRun) {
        DocumentExtractor extractor = filename == null ? extractors.forContent(content) : extractors.forFilename(filename);
        ExtractionResult extracted = extractor.extract(content);
        List<ImportError> errors = new ArrayList<>(extracted.errors());
        List<ImportError> warnings = new ArrayList<>(extracted.warnings());
        Set<String> knownTags = tags.findAll().stream().map(Tag::name).collect(Collectors.toSet());
        Set<String> announcedTags = new HashSet<>();
        Map<String, Course> courseCache = new HashMap<>();
        Set<String> seenIds = new HashSet<>();
        Set<String> seenHashes = new HashSet<>();
        List<Question> creates = new ArrayList<>();
        Map<Long, Question> updates = new LinkedHashMap<>();
        Map<Integer, Slot> slots = new java.util.TreeMap<>();
        int skipped = 0;

        for (QuestionDraft draft : extracted.questions()) {
            Slot slot = new Slot();
            slots.put(draft.block(), slot);
            slot.courseCode = draft.course();
            slot.topicName = draft.topic();
            try { slot.question = toQuestion(draft, 0, "PENDING"); } catch (RuntimeException ignored) { /* câu hiển thị thiếu */ }
            try {
                Course course = resolveCourse(draft.course(), courseCache);
                slot.courseCode = course.code();
                Topic topic = topics.findByCourseAndName(course.id(), draft.topic())
                    .orElseThrow(() -> unknownTopic(course, draft.topic()));
                Question question = toQuestion(draft, topic.id(), "PENDING");
                slot.question = question;
                String hash = QuestionFingerprint.identity(question);
                String hashKey = course.id() + "/" + hash;
                for (String tag : draft.tags()) {
                    if (!knownTags.contains(tag) && announcedTags.add(tag)) {
                        warnings.add(new ImportError(draft.block(), draft.line(), "NEW_TAG", "tag mới sẽ được tạo: " + tag));
                    }
                }
                if (draft.externalId() != null) {
                    if (!seenIds.add(course.id() + "/" + draft.externalId())) {
                        throw new ImportException("DUPLICATE_ID", "ID '" + draft.externalId() + "' xuất hiện nhiều lần trong file");
                    }
                    Optional<Question> existing = questions.findByExternalId(course.id(), draft.externalId());
                    if (existing.isPresent()) {
                        Question old = existing.get();
                        seenHashes.add(hashKey);
                        slot.existing = old;
                        slot.existingTopicName = topicName(old);
                        if (QuestionFingerprint.full(old).equals(QuestionFingerprint.full(toQuestion(draft, topic.id(), old.getStatus())))) {
                            skipped++;
                            slot.status = "SKIP";
                        } else {
                            slot.status = "UPDATE";
                            if ("APPROVED".equals(old.getStatus())) {
                                warnings.add(new ImportError(draft.block(), draft.line(), "REAPPROVAL",
                                    "câu #" + old.getId() + " (ID " + draft.externalId() + ") đã thay đổi nên trở lại PENDING để duyệt lại"));
                            }
                            updates.put(old.getId(), question);
                        }
                        continue;
                    }
                }
                Optional<Question> duplicate = questions.findByIdentity(course.id(), hash);
                if (duplicate.isPresent()) {
                    skipped++;
                    slot.status = "SKIP";
                    slot.existing = duplicate.get();
                    slot.existingTopicName = topicName(duplicate.get());
                    warnings.add(new ImportError(draft.block(), draft.line(), "DUPLICATE_CONTENT", "bỏ qua: trùng nội dung với câu #" + duplicate.get().getId() + " đã có"));
                } else if (!seenHashes.add(hashKey)) {
                    skipped++;
                    slot.status = "SKIP";
                    warnings.add(new ImportError(draft.block(), draft.line(), "DUPLICATE_CONTENT", "bỏ qua: trùng nội dung với một block trước trong cùng file"));
                } else {
                    creates.add(question);
                    slot.status = "NEW";
                }
            } catch (ImportException exception) {
                errors.add(new ImportError(draft.block(), draft.line(), exception.code(), exception.getMessage()));
            } catch (IllegalArgumentException exception) {
                errors.add(new ImportError(draft.block(), draft.line(), "INVALID", exception.getMessage()));
            }
        }

        List<Long> ids = new ArrayList<>();
        if (!dryRun && (!creates.isEmpty() || !updates.isEmpty())) {
            ids.addAll(updates.keySet());
            ids.addAll(questions.applyBatch(creates, updates));
        }
        List<PreviewItem> preview = List.of();
        int previewTotal = 0;
        if (dryRun) {
            java.util.SortedSet<Integer> blocks = new java.util.TreeSet<>(slots.keySet());
            errors.stream().map(ImportError::block).filter(block -> block > 0).forEach(blocks::add);
            previewTotal = blocks.size();
            Map<Integer, String> raws = null;
            List<PreviewItem> items = new ArrayList<>();
            for (int block : blocks) {
                if (items.size() >= PREVIEW_LIMIT) break;
                Slot slot = slots.get(block);
                List<ImportError> blockErrors = errors.stream().filter(issue -> issue.block() == block).toList();
                List<ImportError> blockWarnings = warnings.stream().filter(issue -> issue.block() == block).toList();
                int line = blockErrors.stream().mapToInt(ImportError::line).filter(value -> value > 0).findFirst()
                    .orElse(blockWarnings.stream().mapToInt(ImportError::line).filter(value -> value > 0).findFirst().orElse(0));
                if (slot == null) {
                    if (raws == null) raws = rawBlocks(filename, content);
                    items.add(new PreviewItem(block, line, "ERROR", null, null, null, null, null, null, raws.get(block), blockErrors, blockWarnings));
                    continue;
                }
                String status = blockErrors.isEmpty() ? slot.status : "ERROR";
                items.add(new PreviewItem(block, line, status, slot.question, slot.courseCode, slot.topicName,
                    slot.existing == null ? null : slot.existing.getId(), slot.existing, slot.existingTopicName, null, blockErrors, blockWarnings));
            }
            preview = items;
        }
        return new ImportReport(creates.size(), updates.size(), skipped, ids, errors, warnings, dryRun, preview, previewTotal);
    }

    private String topicName(Question question) {
        return topics.findById(question.getTopicId()).map(Topic::name).orElse(null);
    }

    /** Nội dung gốc của từng phần tử trong file JSON (khóa là số block, bắt đầu từ 1); rỗng với file không phải JSON. */
    private static Map<Integer, String> rawBlocks(String filename, String content) {
        Map<Integer, String> raws = new HashMap<>();
        if (filename != null && !filename.toLowerCase(Locale.ROOT).endsWith(".json")) return raws;
        try {
            String text = content.startsWith("\uFEFF") ? content.substring(1) : content;
            com.google.gson.JsonElement parsed = com.google.gson.JsonParser.parseString(text);
            com.google.gson.JsonArray items = parsed.isJsonArray() ? parsed.getAsJsonArray()
                : parsed.isJsonObject() && parsed.getAsJsonObject().has("questions") ? parsed.getAsJsonObject().getAsJsonArray("questions") : null;
            if (items == null) return raws;
            com.google.gson.Gson pretty = new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
            for (int i = 0; i < items.size(); i++) {
                String raw = pretty.toJson(items.get(i));
                raws.put(i + 1, raw.length() > 6000 ? raw.substring(0, 6000) + "…" : raw);
            }
        } catch (RuntimeException ignored) { /* file không đọc được: báo lỗi ở mức file */ }
        return raws;
    }

    /**
     * Thống kê các câu đã duyệt của một môn theo bộ lọc tạo đề, để giao diện cho biết còn bao nhiêu câu phù hợp.
     * Chủ đề trống nghĩa là mọi chủ đề của môn; tag là các tag mà câu phải có đủ. Số theo chủ đề tính theo tag và độ khó đã chọn,
     * số theo tag tính theo chủ đề, độ khó và các tag đã chọn (thêm tag đó vào), nên con số luôn là kết quả nếu bấm chọn tiếp.
     */
    public Map<String, Object> availability(long courseId, List<Long> topicIds, List<String> tagNames, int minDifficulty, int maxDifficulty) {
        List<Topic> courseTopics = topics.findByCourse(courseId);
        if (courseTopics.isEmpty()) throw new IllegalArgumentException("Môn học không tồn tại hoặc chưa có chủ đề");
        int min = minDifficulty <= 0 ? 1 : minDifficulty, max = maxDifficulty <= 0 ? 10 : maxDifficulty;
        Set<Long> courseTopicIds = courseTopics.stream().map(Topic::id).collect(Collectors.toSet());
        Set<Long> chosenTopics = new HashSet<>();
        for (Long id : topicIds == null ? List.<Long>of() : topicIds) {
            if (!courseTopicIds.contains(id)) throw new IllegalArgumentException("Chủ đề " + id + " không thuộc môn đã chọn");
            chosenTopics.add(id);
        }
        List<String> selected = (tagNames == null ? List.<String>of() : tagNames).stream().map(tag -> tag.toLowerCase(Locale.ROOT)).distinct().toList();
        Map<String, String> tagType = tags.findAll().stream().collect(Collectors.toMap(Tag::name, Tag::type, (a, b) -> a));
        List<QuestionDao.Fact> facts = questions.approvedFacts(courseId).stream().filter(f -> f.difficulty() >= min && f.difficulty() <= max).toList();
        List<QuestionDao.Fact> byTags = facts.stream().filter(f -> f.tags().containsAll(selected)).toList();
        List<QuestionDao.Fact> matching = byTags.stream().filter(f -> chosenTopics.isEmpty() || chosenTopics.contains(f.topicId())).toList();

        Map<Long, Long> perTopic = byTags.stream().collect(Collectors.groupingBy(QuestionDao.Fact::topicId, Collectors.counting()));
        List<Map<String, Object>> topicRows = new ArrayList<>();
        for (Topic topic : courseTopics) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", topic.id()); row.put("name", topic.name()); row.put("orderIndex", topic.orderIndex());
            row.put("count", perTopic.getOrDefault(topic.id(), 0L));
            topicRows.add(row);
        }
        Map<String, Long> perTag = new java.util.TreeMap<>();
        for (QuestionDao.Fact fact : byTags) {
            if (!chosenTopics.isEmpty() && !chosenTopics.contains(fact.topicId())) continue;
            for (String tag : fact.tags()) perTag.merge(tag, 1L, Long::sum);
        }
        // Với mỗi tag chưa chọn: số câu còn lại nếu chọn thêm tag đó = số câu trong "matching" có tag này (đã tính ở perTag).
        List<Map<String, Object>> tagRows = new ArrayList<>();
        for (Map.Entry<String, Long> entry : perTag.entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", entry.getKey()); row.put("type", tagType.getOrDefault(entry.getKey(), "SKILL"));
            row.put("count", entry.getValue()); row.put("selected", selected.contains(entry.getKey()));
            tagRows.add(row);
        }
        for (String tag : selected) {
            if (perTag.containsKey(tag)) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", tag); row.put("type", tagType.getOrDefault(tag, "SKILL")); row.put("count", 0L); row.put("selected", true);
            tagRows.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("courseId", courseId);
        result.put("topics", topicRows);
        result.put("tags", tagRows);
        result.put("total", matching.size());
        result.put("mcq", matching.stream().filter(f -> f.qtype().equals("MCQ")).count());
        result.put("tf", matching.stream().filter(f -> f.qtype().equals("TF")).count());
        result.put("easy", matching.stream().filter(f -> f.difficulty() <= 3).count());
        result.put("medium", matching.stream().filter(f -> f.difficulty() >= 4 && f.difficulty() <= 5).count());
        result.put("hard", matching.stream().filter(f -> f.difficulty() >= 6).count());
        return result;
    }

    public List<Question> search(Long topicId, String status, String type, String tag) { return questions.search(topicId, status, type, tag); }

    public void approve(long id) { questions.setStatus(id, "APPROVED"); }

    /** Duyệt nhiều câu cùng lúc (một transaction). Trả về số câu đang chờ duyệt đã được duyệt. */
    public int approveAll(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new IllegalArgumentException("Chưa chọn câu hỏi nào");
        if (ids.size() > 5000) throw new IllegalArgumentException("Tối đa 5000 câu mỗi lần duyệt");
        return questions.approvePending(ids.stream().distinct().toList());
    }

    /** Xóa nhiều câu của ngân hàng cùng lúc. Các đề giữ bản sao riêng nên không bị ảnh hưởng. Trả về số câu đã xóa. */
    public int deleteAll(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new IllegalArgumentException("Chưa chọn câu hỏi nào");
        if (ids.size() > 5000) throw new IllegalArgumentException("Tối đa 5000 câu mỗi lần xóa");
        return questions.deleteBank(ids.stream().distinct().toList());
    }

    public void update(long id, String json) {
        Question current = questions.findById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy câu hỏi"));
        if (current.isExamCopy()) throw new IllegalArgumentException("Câu này là bản sao thuộc một đề, hãy sửa trong đề");
        questions.replace(id, rebuild(current, json, true));
    }

    /**
     * Dựng câu hỏi đã sửa từ JSON của trình sửa (kiểm tra như khi nhập). {@code checkExternalId} bật kiểm tra ID nhập không trùng
     * câu khác trong ngân hàng; bản sao trong đề không cần kiểm tra này. Giữ nguyên trạng thái của câu hiện tại.
     */
    public Question rebuild(Question current, String json, boolean checkExternalId) {
        Topic currentTopic = topics.findById(current.getTopicId()).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy topic của câu hỏi"));
        ExtractionResult result = new JsonExtractor().extract("{\"questions\":[" + json + "]}");
        if (result.questions().size() != 1) {
            String reason = result.errors().isEmpty() ? "Dữ liệu câu hỏi không hợp lệ" : result.errors().get(0).reason();
            throw new IllegalArgumentException(reason);
        }
        QuestionDraft draft = result.questions().get(0);
        Topic topic = topics.findByCourseAndName(currentTopic.courseId(), draft.topic())
            .orElseThrow(() -> new ImportException("UNKNOWN_TOPIC", "Topic không tồn tại trong môn này: " + draft.topic()));
        if (checkExternalId && draft.externalId() != null) {
            questions.findByExternalId(currentTopic.courseId(), draft.externalId()).filter(other -> other.getId() != current.getId()).ifPresent(other -> {
                throw new ImportException("DUPLICATE_ID", "ID '" + draft.externalId() + "' đã thuộc câu #" + other.getId());
            });
        }
        return toQuestion(draft, topic.id(), current.getStatus());
    }

    /** Xóa câu của ngân hàng. Các đề giữ bản sao riêng nên không bị ảnh hưởng. */
    public void delete(long id) {
        Question current = questions.findById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy câu hỏi"));
        if (current.isExamCopy()) throw new IllegalArgumentException("Câu này là bản sao thuộc một đề, hãy xóa trong đề");
        questions.delete(id);
    }
    public long pendingCount() { return questions.countByStatus("PENDING"); }
    public long approvedCount() { return questions.countByStatus("APPROVED"); }

    /** Không ghi #COURSE thì dùng môn duy nhất; có nhiều môn mà thiếu #COURSE là lỗi, không đoán. */
    private Course resolveCourse(String reference, Map<String, Course> cache) {
        String key = reference == null ? "" : reference.toLowerCase(Locale.ROOT);
        Course cached = cache.get(key);
        if (cached != null) return cached;
        Course found;
        List<Course> all = courses.findAll();
        if (reference == null || reference.isBlank()) {
            if (all.size() == 1) found = all.get(0);
            else if (all.isEmpty()) throw new ImportException("UNKNOWN_COURSE", "chưa có môn học nào, hãy tạo môn trước khi nhập");
            else throw new ImportException("AMBIGUOUS_COURSE", "hệ thống có " + all.size() + " môn (" + listCodes(all) + "), cần thêm dòng #COURSE: <mã môn>");
        } else {
            found = courses.findByCode(reference).or(() -> courses.findByName(reference))
                .orElseThrow(() -> new ImportException("UNKNOWN_COURSE", "môn '" + reference + "' không tồn tại. Các môn có sẵn: " + listCodes(all)));
        }
        cache.put(key, found);
        return found;
    }

    private String listCodes(List<Course> all) {
        return all.stream().map(Course::code).collect(Collectors.joining(", "));
    }

    private ImportException unknownTopic(Course course, String name) {
        List<String> names = topics.findByCourse(course.id()).stream().map(Topic::name).toList();
        List<String> close = closest(name, names);
        String hint = close.isEmpty() ? "" : ". Có phải: " + String.join(", ", close) + "?";
        return new ImportException("UNKNOWN_TOPIC", "topic '" + name + "' không tồn tại trong môn " + course.code() + hint);
    }

    /** Gợi ý tối đa 3 topic gần nhất theo khoảng cách chỉnh sửa hoặc chứa nhau. */
    static List<String> closest(String name, List<String> candidates) {
        String lower = name.toLowerCase(Locale.ROOT);
        return candidates.stream()
            .map(candidate -> Map.entry(candidate, distance(lower, candidate.toLowerCase(Locale.ROOT))))
            .filter(entry -> entry.getValue() <= Math.max(4, name.length() / 3)
                || entry.getKey().toLowerCase(Locale.ROOT).contains(lower) || lower.contains(entry.getKey().toLowerCase(Locale.ROOT)))
            .sorted(Map.Entry.comparingByValue())
            .limit(3).map(Map.Entry::getKey).toList();
    }

    private static int distance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] row = new int[b.length() + 1];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                row[j] = Math.min(Math.min(row[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            previous = row;
        }
        return previous[b.length()];
    }

    private Question toQuestion(QuestionDraft draft, long topicId, String status) {
        if ("MCQ".equals(draft.type())) {
            List<MultipleChoiceQuestion.Option> values = draft.options().stream()
                .map(v -> new MultipleChoiceQuestion.Option(v.text(), v.correct(), v.explanation())).toList();
            return new MultipleChoiceQuestion(0, topicId, draft.content(), draft.difficulty(), status, draft.tags(),
                draft.analysis(), draft.hint(), draft.reasoning(), draft.solution(), values).withProvenance(draft.externalId(), draft.source());
        }
        List<TrueFalseQuestion.Statement> values = draft.options().stream()
            .map(v -> new TrueFalseQuestion.Statement(v.text(), v.correct(), v.explanation())).toList();
        return new TrueFalseQuestion(0, topicId, draft.content(), draft.difficulty(), status, draft.tags(),
            draft.analysis(), draft.hint(), draft.reasoning(), draft.solution(), values).withProvenance(draft.externalId(), draft.source());
    }
}
