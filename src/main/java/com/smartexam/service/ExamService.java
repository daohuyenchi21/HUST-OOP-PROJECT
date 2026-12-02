package com.smartexam.service;

import com.smartexam.dao.ExamDao;
import com.smartexam.dao.TopicDao;
import com.smartexam.dao.UserDao;
import com.smartexam.exception.ExamAccessDeniedException;
import com.smartexam.exception.InvalidRequestException;
import com.smartexam.exception.NotEnoughDataException;
import com.smartexam.exception.NotEnoughQuestionsException;
import com.smartexam.model.Exam;
import com.smartexam.model.ExamAudience;
import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.PrivateAudience;
import com.smartexam.model.PublicAudience;
import com.smartexam.model.Question;
import com.smartexam.model.Student;
import com.smartexam.model.Topic;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.model.User;
import com.smartexam.util.Validator;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ExamService {
    public record ExamView(Exam exam, List<Map<String, Object>> questions) {}
    /**
     * Một dòng trong danh sách đề. {@code attemptId} là lượt nộp gần nhất (để xem lại),
     * {@code score} là điểm theo luật làm bài, {@code mode} là {@code PRACTICE} hoặc {@code EXAM}.
     */
    public record ExamListItem(long id, String title, String examType, int timeLimitSec, String createdAt,
                               int questionCount, Long attemptId, Double score,
                               Long targetStudentId, String audienceLabel, String mode) {}
    private record PreparedExam(String title, String type, int timeLimitSec, ExamAudience audience,
                                List<Question> questions) {}

    private final ExamDao exams;
    private final TopicDao topics;
    private final UserDao users;
    private final Map<String, ExamGenerator> generators;

    public ExamService(ExamDao exams, TopicDao topics, UserDao users,
                       ExamGenerator random, ExamGenerator topic, ExamGenerator weakness) {
        this.exams = exams;
        this.topics = topics;
        this.users = users;
        this.generators = Map.of("RANDOM", random, "TOPIC", topic, "WEAKNESS", weakness);
    }

    /**
     * Tạo và phát hành đề. {@code adminId} chỉ dùng làm người tạo đề ({@code created_by});
     * đề dành cho ai được quyết định bởi {@code raw.targetStudentId()}.
     */
    public long generate(GenerationRequest raw, long adminId)
            throws InvalidRequestException, NotEnoughDataException, NotEnoughQuestionsException {
        ExamAudience audience = resolveAudience(raw.targetStudentId());
        PreparedExam prepared = prepare(raw, audience);
        return exams.create(prepared.title(), prepared.type(), prepared.timeLimitSec(), adminId,
                prepared.audience(), prepared.questions());
    }

    /**
     * Thay câu của đề chưa có lượt nộp, giữ nguyên ID và đối tượng nhận đề.
     * {@code targetStudentId} client gửi lên bị bỏ qua.
     */
    public void regenerate(long id, GenerationRequest raw, long adminId)
            throws ExamAccessDeniedException, InvalidRequestException, NotEnoughDataException, NotEnoughQuestionsException {
        Exam exam = exams.findById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề"));
        if (exam.createdBy() != adminId || !exams.isPublished(id)) {
            throw new ExamAccessDeniedException("Bạn không có quyền sửa đề này", "examId=" + id + ", adminId=" + adminId);
        }
        PreparedExam prepared = prepare(raw, exam.audience());
        exams.replace(id, prepared.title(), prepared.type(), prepared.timeLimitSec(), prepared.questions());
    }

    /** Không có sinh viên đích → đề chung; có → phải là tài khoản {@link Student} tồn tại. */
    private ExamAudience resolveAudience(Long targetStudentId) throws InvalidRequestException {
        if (targetStudentId == null) return new PublicAudience();
        User user = users.findById(targetStudentId).orElseThrow(() ->
                new InvalidRequestException("Sinh viên không tồn tại", "targetStudentId=" + targetStudentId));
        if (!(user instanceof Student student)) {
            throw new InvalidRequestException("Chỉ giao đề riêng cho tài khoản sinh viên", "userId=" + user.getId());
        }
        return new PrivateAudience(student);
    }

    private PreparedExam prepare(GenerationRequest raw, ExamAudience audience) {
        int count = Validator.between(raw.count(), 1, 100, "Số câu");
        String type = Validator.oneOf(raw.examType(), "Loại đề", "MIDTERM", "FINAL", "MIXED");
        String strategy = Validator.oneOf(raw.strategy(), "Chiến lược", "RANDOM", "TOPIC", "WEAKNESS");
        if (strategy.equals("WEAKNESS") && !(audience instanceof PrivateAudience)) {
            throw new InvalidRequestException("Chọn sinh viên cho đề theo phần yếu", "strategy=WEAKNESS");
        }
        List<Long> topicIds = raw.topicIds() == null ? List.of() : raw.topicIds();
        long courseId = resolveCourse(raw.courseId(), topicIds);
        if (topicIds.isEmpty()) topicIds = defaultTopics(courseId, type);
        else requireTopicsBelongTo(courseId, topicIds);
        List<String> tags = raw.tags() == null ? List.of()
                : raw.tags().stream().map(v -> v.toLowerCase(Locale.ROOT)).toList();
        int time = raw.timeLimitSec() <= 0 ? count * 90 : Validator.between(raw.timeLimitSec(), 60, 10800, "Thời gian");

        GenerationRequest request = raw.normalized(count, courseId, topicIds, tags, type, strategy, time, audience);
        List<Question> selected = generators.get(strategy).generate(request);
        return new PreparedExam(title(type, strategy, count, audience), type, time, audience, selected);
    }

    /** Ví dụ: "Giữa kỳ · 20 câu", "Phần yếu · Riêng · student01 · 20 câu". */
    private String title(String type, String strategy, int count, ExamAudience audience) {
        String prefix = strategy.equals("WEAKNESS") ? "Phần yếu"
                : type.equals("MIDTERM") ? "Giữa kỳ" : type.equals("FINAL") ? "Cuối kỳ" : "Ôn tập";
        String target = audience instanceof PrivateAudience ? " · " + audience.label() : "";
        return prefix + target + " · " + count + " câu";
    }

    /** Đề không trả đáp án và lời giải. Người không thuộc đối tượng nhận đề bị từ chối. */
    public ExamView get(long id, User user) throws ExamAccessDeniedException {
        Exam exam = exams.findById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề"));
        requireAccess(exam, user);
        return new ExamView(exam, exams.questions(id).stream().map(this::publicQuestion).toList());
    }

    /** Kiểm tra quyền với một đề: phải là đề đã phát hành và {@code audience.canAccess(user)}. */
    public void requireAccess(Exam exam, User user) throws ExamAccessDeniedException {
        boolean published = user.canManageExams() || exams.isPublished(exam.id());
        if (!published || !exam.audience().canAccess(user)) {
            throw new ExamAccessDeniedException("Bạn không có quyền với đề này",
                    "examId=" + exam.id() + ", userId=" + user.getId());
        }
    }

    public List<ExamListItem> list(User user) {
        return exams.findVisible(user.getId(), user.canManageExams()).stream()
                .map(item -> {
                    Exam exam = item.exam();
                    AttemptPolicy policy = AttemptPolicies.forExam(exam);
                    // Điểm hiển thị do luật làm bài quyết định: luyện tập lấy điểm cao nhất, thi lấy lượt duy nhất.
                    Double score = item.attemptId() == null ? null
                            : policy.displayedScore(exams.submittedAttempts(exam.id(), user.getId()));
                    return new ExamListItem(exam.id(), exam.title(), exam.examType(), exam.timeLimitSec(),
                            exam.createdAt(), item.questionCount(), item.attemptId(), score,
                            exam.audience().targetStudentId(), exam.audience().label(), policy.mode());
                })
                .toList();
    }

    /**
     * Mỗi đề thuộc đúng một môn. Thứ tự xác định môn:
     * client gửi {@code courseId} → dùng môn đó; chọn topic → môn của các topic (phải cùng một môn);
     * không chọn gì → môn duy nhất trong hệ thống, có nhiều môn thì bắt chọn.
     */
    private long resolveCourse(Long requested, List<Long> topicIds) throws InvalidRequestException {
        List<Topic> all = topics.findAll();
        Set<Long> courseIds = new LinkedHashSet<>();
        for (Topic topic : all) courseIds.add(topic.courseId());
        if (requested != null) {
            if (!courseIds.contains(requested)) {
                throw new InvalidRequestException("Môn học không tồn tại hoặc chưa có topic", "courseId=" + requested);
            }
            return requested;
        }
        if (!topicIds.isEmpty()) {
            Set<Long> chosen = new LinkedHashSet<>();
            for (long id : topicIds) chosen.add(courseOf(all, id));
            if (chosen.size() > 1) {
                throw new InvalidRequestException("Các topic đã chọn thuộc nhiều môn khác nhau, mỗi đề chỉ được một môn",
                        "topicIds=" + topicIds);
            }
            return chosen.iterator().next();
        }
        if (courseIds.isEmpty()) throw new InvalidRequestException("Chưa có môn học hoặc topic nào", "courseId=null");
        if (courseIds.size() > 1) throw new InvalidRequestException("Chọn môn học cho đề", "courseIds=" + courseIds);
        return courseIds.iterator().next();
    }

    /** Chặn gửi topic của môn khác (hoặc topic không tồn tại) vào đề của một môn. */
    private void requireTopicsBelongTo(long courseId, List<Long> topicIds) throws InvalidRequestException {
        List<Topic> all = topics.findAll();
        for (long id : topicIds) {
            if (courseOf(all, id) != courseId) {
                throw new InvalidRequestException("Topic không thuộc môn học đã chọn", "topicId=" + id + ", courseId=" + courseId);
            }
        }
    }

    private long courseOf(List<Topic> all, long topicId) throws InvalidRequestException {
        return all.stream().filter(t -> t.id() == topicId).map(Topic::courseId).findFirst()
                .orElseThrow(() -> new InvalidRequestException("Topic không tồn tại", "topicId=" + topicId));
    }

    /** Topic mặc định theo loại đề, chỉ trong môn {@code courseId} (order_index đánh số riêng từng môn). */
    private List<Long> defaultTopics(long courseId, String type) {
        List<Topic> inCourse = topics.findByCourse(courseId);
        if (type.equals("MIDTERM")) return inCourse.stream().filter(t -> t.orderIndex() <= 7).map(Topic::id).toList();
        if (type.equals("FINAL")) return inCourse.stream().filter(t -> t.orderIndex() >= 7).map(Topic::id).toList();
        return inCourse.stream().map(Topic::id).toList();
    }

    private Map<String, Object> publicQuestion(Question question) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", question.getId());
        value.put("topicId", question.getTopicId());
        value.put("qtype", question.getQtype());
        value.put("content", question.getContent());
        value.put("difficulty", question.getDifficulty());
        value.put("tags", question.getTags());
        if (question instanceof MultipleChoiceQuestion mcq) {
            value.put("options", mcq.getOptions().stream().map(MultipleChoiceQuestion.Option::text).toList());
        } else if (question instanceof TrueFalseQuestion tf) {
            value.put("statements", tf.getStatements().stream().map(TrueFalseQuestion.Statement::text).toList());
        }
        return value;
    }
}
