package com.smartexam.dao;

import com.smartexam.model.MultipleChoiceQuestion;
import com.smartexam.model.Question;
import com.smartexam.model.TrueFalseQuestion;
import com.smartexam.util.QuestionFingerprint;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

public final class QuestionDao implements GenericDao<Question> {
    private final Database database;
    private final TagDao tagDao;

    public QuestionDao(Database database, TagDao tagDao) {
        this.database = database;
        this.tagDao = tagDao;
    }

    @Override
    public Optional<Question> findById(long id) {
        return database.use(connection -> findById(connection, id));
    }

    public List<Question> findByIds(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        return database.use(connection -> {
            List<Question> values = new ArrayList<>();
            for (Long id : ids) findById(connection, id).ifPresent(values::add);
            return values;
        });
    }

    @Override
    public List<Question> findAll() {
        return search(null, null, null, null);
    }

    public List<Question> search(Long topicId, String status, String qtype, String tag) {
        return database.use(connection -> {
            StringBuilder sql = new StringBuilder("SELECT DISTINCT q.* FROM questions q ");
            List<Object> parameters = new ArrayList<>();
            if (tag != null && !tag.isBlank()) {
                sql.append("JOIN question_tags qt ON qt.question_id=q.id JOIN tags t ON t.id=qt.tag_id ");
            }
            sql.append("WHERE q.exam_id IS NULL ");
            if (topicId != null) { sql.append("AND q.topic_id=? "); parameters.add(topicId); }
            if (status != null && !status.isBlank()) { sql.append("AND q.status=? "); parameters.add(status.toUpperCase(Locale.ROOT)); }
            if (qtype != null && !qtype.isBlank()) { sql.append("AND q.qtype=? "); parameters.add(qtype.toUpperCase(Locale.ROOT)); }
            if (tag != null && !tag.isBlank()) { sql.append("AND t.name=? "); parameters.add(tag.toLowerCase(Locale.ROOT)); }
            sql.append("ORDER BY q.id DESC");
            List<Question> values = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                bind(statement, parameters);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) values.add(map(connection, result));
                }
            }
            return values;
        });
    }

    public List<Question> approvedCandidates(List<Long> topicIds, List<String> tags, String qtype) {
        return approvedCandidates(topicIds, tags, qtype, 1, 10);
    }

    public List<Question> approvedCandidates(List<Long> topicIds, List<String> tags, String qtype, int minDifficulty, int maxDifficulty) {
        return database.use(connection -> {
            StringBuilder sql = new StringBuilder("SELECT q.* FROM questions q ");
            List<Object> parameters = new ArrayList<>();
            List<String> wanted = tags.stream().map(tag -> tag.toLowerCase(Locale.ROOT)).distinct().toList();
            sql.append("WHERE q.exam_id IS NULL AND q.status='APPROVED' AND q.qtype=? ");
            parameters.add(qtype);
            sql.append("AND q.difficulty BETWEEN ? AND ? ");
            parameters.add(minDifficulty);
            parameters.add(maxDifficulty);
            if (!topicIds.isEmpty()) {
                sql.append("AND q.topic_id IN (").append(placeholders(topicIds.size())).append(") ");
                parameters.addAll(topicIds);
            }
            if (!wanted.isEmpty()) {
                // Câu phải có đủ mọi tag đã chọn (có thêm tag khác vẫn được).
                sql.append("AND q.id IN (SELECT qt.question_id FROM question_tags qt JOIN tags t ON t.id=qt.tag_id WHERE t.name IN (")
                    .append(placeholders(wanted.size())).append(") GROUP BY qt.question_id HAVING COUNT(DISTINCT t.name)=?) ");
                parameters.addAll(wanted);
                parameters.add(wanted.size());
            }
            List<Question> values = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                bind(statement, parameters);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) values.add(map(connection, result));
                }
            }
            return values;
        });
    }

    /** Thông tin gọn của một câu đã duyệt trong ngân hàng, để thống kê khi chọn bộ lọc tạo đề. */
    public record Fact(long id, long topicId, String qtype, int difficulty, List<String> tags) {}

    /** Mọi câu đã duyệt của ngân hàng thuộc một môn, kèm tag (hai truy vấn, không đọc nội dung câu). */
    public List<Fact> approvedFacts(long courseId) {
        return database.use(connection -> {
            Map<Long, Fact> facts = new LinkedHashMap<>();
            Map<Long, List<String>> tagsOf = new HashMap<>();
            try (PreparedStatement statement = connection.prepareStatement(
                "SELECT q.id, q.topic_id, q.qtype, q.difficulty FROM questions q JOIN topics t ON t.id=q.topic_id "
                    + "WHERE q.exam_id IS NULL AND q.status='APPROVED' AND t.course_id=? ORDER BY q.id")) {
                statement.setLong(1, courseId);
                try (ResultSet r = statement.executeQuery()) {
                    while (r.next()) {
                        List<String> list = new ArrayList<>();
                        tagsOf.put(r.getLong(1), list);
                        facts.put(r.getLong(1), new Fact(r.getLong(1), r.getLong(2), r.getString(3), r.getInt(4), list));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                "SELECT qt.question_id, g.name FROM question_tags qt JOIN tags g ON g.id=qt.tag_id "
                    + "JOIN questions q ON q.id=qt.question_id JOIN topics t ON t.id=q.topic_id "
                    + "WHERE q.exam_id IS NULL AND q.status='APPROVED' AND t.course_id=?")) {
                statement.setLong(1, courseId);
                try (ResultSet r = statement.executeQuery()) {
                    while (r.next()) { List<String> list = tagsOf.get(r.getLong(1)); if (list != null) list.add(r.getString(2)); }
                }
            }
            return new ArrayList<>(facts.values());
        });
    }

    @Override
    public long create(Question question) {
        return database.transaction(connection -> insert(connection, question));
    }

    public List<Long> createAll(List<Question> questions) {
        return database.transaction(connection -> {
            List<Long> ids = new ArrayList<>();
            for (Question question : questions) ids.add(insert(connection, question));
            return ids;
        });
    }

    public void setStatus(long id, String status) {
        database.use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("UPDATE questions SET status=? WHERE id=?")) {
                statement.setString(1, status.toUpperCase(Locale.ROOT));
                statement.setLong(2, id);
                if (statement.executeUpdate() == 0) throw new IllegalArgumentException("Không tìm thấy câu hỏi");
                return null;
            }
        });
    }

    /** Duyệt hàng loạt: chỉ đổi các câu đang PENDING trong danh sách; trả về số câu thực sự được duyệt. */
    public int approvePending(List<Long> ids) {
        if (ids.isEmpty()) return 0;
        return database.transaction(connection -> {
            int changed = 0;
            for (int from = 0; from < ids.size(); from += 500) {
                List<Long> chunk = ids.subList(from, Math.min(ids.size(), from + 500));
                String marks = String.join(",", java.util.Collections.nCopies(chunk.size(), "?"));
                try (PreparedStatement statement = connection.prepareStatement("UPDATE questions SET status='APPROVED' WHERE exam_id IS NULL AND status='PENDING' AND id IN (" + marks + ")")) {
                    for (int i = 0; i < chunk.size(); i++) statement.setLong(i + 1, chunk.get(i));
                    changed += statement.executeUpdate();
                }
            }
            return changed;
        });
    }

    /** Xóa hàng loạt câu của ngân hàng (một transaction). Bản sao thuộc đề không bị chọn tới; trả về số câu đã xóa. */
    public int deleteBank(List<Long> ids) {
        if (ids.isEmpty()) return 0;
        return database.transaction(connection -> {
            int deleted = 0;
            for (int from = 0; from < ids.size(); from += 500) {
                List<Long> chunk = ids.subList(from, Math.min(ids.size(), from + 500));
                String marks = String.join(",", java.util.Collections.nCopies(chunk.size(), "?"));
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM questions WHERE exam_id IS NULL AND id IN (" + marks + ")")) {
                    for (int i = 0; i < chunk.size(); i++) statement.setLong(i + 1, chunk.get(i));
                    deleted += statement.executeUpdate();
                }
            }
            return deleted;
        });
    }

    public void replace(long id, Question question) {
        database.transaction(connection -> { replace(connection, id, question); return null; });
    }

    /**
     * Áp dụng cả lô nhập trong một transaction: thêm câu mới và cập nhật câu đã có.
     * Lỗi ở bất kỳ câu nào sẽ hoàn tác toàn bộ lô.
     */
    public List<Long> applyBatch(List<Question> creates, java.util.Map<Long, Question> updates) {
        return database.transaction(connection -> {
            for (var entry : updates.entrySet()) replace(connection, entry.getKey(), entry.getValue());
            List<Long> ids = new ArrayList<>();
            for (Question question : creates) ids.add(insert(connection, question));
            return ids;
        });
    }

    /** Câu hỏi của một môn có cùng ID nhập (khóa ổn định trong file TXT/JSON). */
    public Optional<Question> findByExternalId(long courseId, String externalId) {
        return database.use(connection -> findOne(connection,
            "SELECT q.* FROM questions q JOIN topics t ON t.id=q.topic_id WHERE q.exam_id IS NULL AND t.course_id=? AND q.external_id=? ORDER BY q.id LIMIT 1",
            courseId, externalId));
    }

    /** Câu hỏi của một môn có cùng nội dung định danh (loại, đề, lựa chọn, đáp án). */
    public Optional<Question> findByIdentity(long courseId, String contentHash) {
        return database.use(connection -> findOne(connection,
            "SELECT q.* FROM questions q JOIN topics t ON t.id=q.topic_id WHERE q.exam_id IS NULL AND t.course_id=? AND q.content_hash=? ORDER BY q.id LIMIT 1",
            courseId, contentHash));
    }

    private Optional<Question> findOne(Connection connection, String sql, Object... parameters) throws java.sql.SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, List.of(parameters));
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(map(connection, result)) : Optional.empty();
            }
        }
    }

    void replace(Connection connection, long id, Question question) throws java.sql.SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "UPDATE questions SET topic_id=?,qtype=?,content=?,difficulty=?,status=?,analysis=?,hint=?,reasoning=?,solution=?,external_id=?,source=?,content_hash=? WHERE id=?")) {
            bindQuestion(statement, question);
            statement.setLong(13, id);
            if (statement.executeUpdate() == 0) throw new IllegalArgumentException("Không tìm thấy câu hỏi");
        }
        try (PreparedStatement s = connection.prepareStatement("DELETE FROM options WHERE question_id=?")) { s.setLong(1, id); s.executeUpdate(); }
        try (PreparedStatement s = connection.prepareStatement("DELETE FROM question_tags WHERE question_id=?")) { s.setLong(1, id); s.executeUpdate(); }
        insertOptions(connection, id, question);
        insertTags(connection, id, question.getTags());
    }

    @Override
    public void delete(long id) {
        database.use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM questions WHERE id=?")) {
                statement.setLong(1, id);
                statement.executeUpdate();
                return null;
            }
        });
    }

    public long countByStatus(String status) {
        return database.use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM questions WHERE exam_id IS NULL AND status=?")) {
                statement.setString(1, status);
                try (ResultSet result = statement.executeQuery()) { result.next(); return result.getLong(1); }
            }
        });
    }

    /**
     * Chép một câu (kèm phương án và tag) thành bản sao thuộc đề {@code examId}; bản sao nhớ câu nguồn trong
     * {@code source_question_id}. Dùng chung cho tạo đề, đồng bộ và chuyển dữ liệu cũ nên chỉ dùng SQL chuẩn cho cả SQLite lẫn Postgres.
     */
    static long cloneForExam(Connection connection, long sourceId, long examId) throws java.sql.SQLException {
        return cloneRow(connection, sourceId, examId, sourceId);
    }

    /** Chép một hàng câu hỏi (kèm phương án, tag) thành hàng mới thuộc đề {@code examId}, ghi {@code newSourceId} làm câu nguồn (có thể null). */
    static long cloneRow(Connection connection, long fromId, long examId, Long newSourceId) throws java.sql.SQLException {
        long id;
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO questions(topic_id,qtype,content,difficulty,status,analysis,hint,reasoning,solution,external_id,source,content_hash,exam_id,source_question_id) "
                + "SELECT topic_id,qtype,content,difficulty,status,analysis,hint,reasoning,solution,external_id,source,content_hash,CAST(? AS BIGINT),CAST(? AS BIGINT) FROM questions WHERE id=?",
            Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, examId);
            if (newSourceId == null) statement.setNull(2, java.sql.Types.BIGINT); else statement.setLong(2, newSourceId);
            statement.setLong(3, fromId);
            if (statement.executeUpdate() == 0) throw new IllegalArgumentException("Không tìm thấy câu hỏi để chép");
            try (ResultSet keys = statement.getGeneratedKeys()) { keys.next(); id = keys.getLong(1); }
        }
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO options(question_id,idx,text,is_correct,explanation) SELECT CAST(? AS BIGINT),idx,text,is_correct,explanation FROM options WHERE question_id=?")) {
            statement.setLong(1, id);
            statement.setLong(2, fromId);
            statement.executeUpdate();
        }
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO question_tags(question_id,tag_id) SELECT CAST(? AS BIGINT),tag_id FROM question_tags WHERE question_id=?")) {
            statement.setLong(1, id);
            statement.setLong(2, fromId);
            statement.executeUpdate();
        }
        return id;
    }

    private long insert(Connection connection, Question question) throws java.sql.SQLException {
        long id;
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO questions(topic_id,qtype,content,difficulty,status,analysis,hint,reasoning,solution,external_id,source,content_hash) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
            Statement.RETURN_GENERATED_KEYS)) {
            bindQuestion(statement, question);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) { keys.next(); id = keys.getLong(1); }
        }
        insertOptions(connection, id, question);
        insertTags(connection, id, question.getTags());
        return id;
    }

    private void bindQuestion(PreparedStatement statement, Question question) throws java.sql.SQLException {
        statement.setLong(1, question.getTopicId());
        statement.setString(2, question.getQtype());
        statement.setString(3, question.getContent());
        statement.setInt(4, question.getDifficulty());
        statement.setString(5, question.getStatus());
        statement.setString(6, question.getAnalysis());
        statement.setString(7, question.getHint());
        statement.setString(8, question.getReasoning());
        statement.setString(9, question.getSolution());
        statement.setString(10, question.getExternalId());
        statement.setString(11, question.getSource());
        statement.setString(12, QuestionFingerprint.identity(question));
    }

    private void insertOptions(Connection connection, long questionId, Question question) throws java.sql.SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO options(question_id,idx,text,is_correct,explanation) VALUES(?,?,?,?,?)")) {
            if (question instanceof MultipleChoiceQuestion mcq) {
                for (int i = 0; i < mcq.getOptions().size(); i++) {
                    MultipleChoiceQuestion.Option option = mcq.getOptions().get(i);
                    bindOption(statement, questionId, i, option.text(), option.correct(), option.explanation());
                }
            } else if (question instanceof TrueFalseQuestion tf) {
                for (int i = 0; i < tf.getStatements().size(); i++) {
                    TrueFalseQuestion.Statement value = tf.getStatements().get(i);
                    bindOption(statement, questionId, i, value.text(), value.answer(), value.explanation());
                }
            }
            statement.executeBatch();
        }
    }

    private void bindOption(PreparedStatement statement, long questionId, int index, String text,
                            boolean correct, String explanation) throws java.sql.SQLException {
        statement.setLong(1, questionId);
        statement.setInt(2, index);
        statement.setString(3, text);
        statement.setInt(4, correct ? 1 : 0);
        statement.setString(5, explanation);
        statement.addBatch();
    }

    private void insertTags(Connection connection, long questionId, List<String> tags) throws java.sql.SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO question_tags(question_id,tag_id) VALUES(?,?) ON CONFLICT DO NOTHING")) {
            for (String tag : tags) {
                String type = tag.equalsIgnoreCase("midterm") || tag.equalsIgnoreCase("final") ? "EXAM" : "SKILL";
                statement.setLong(1, questionId);
                statement.setLong(2, tagDao.ensure(connection, tag, type));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private Optional<Question> findById(Connection connection, long id) throws java.sql.SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM questions WHERE id=?")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(map(connection, result)) : Optional.empty();
            }
        }
    }

    private Question map(Connection connection, ResultSet result) throws java.sql.SQLException {
        long id = result.getLong("id");
        Long examId = result.getObject("exam_id") == null ? null : result.getLong("exam_id");
        Long sourceId = result.getObject("source_question_id") == null ? null : result.getLong("source_question_id");
        List<String> tags = loadTags(connection, id);
        if ("MCQ".equals(result.getString("qtype"))) {
            List<MultipleChoiceQuestion.Option> options = new ArrayList<>();
            try (PreparedStatement s = connection.prepareStatement("SELECT * FROM options WHERE question_id=? ORDER BY idx")) {
                s.setLong(1,id); try(ResultSet r=s.executeQuery()){while(r.next())options.add(new MultipleChoiceQuestion.Option(r.getString("text"),r.getInt("is_correct")==1,r.getString("explanation")));}
            }
            return new MultipleChoiceQuestion(id,result.getLong("topic_id"),result.getString("content"),result.getInt("difficulty"),result.getString("status"),tags,result.getString("analysis"),result.getString("hint"),result.getString("reasoning"),result.getString("solution"),options).withProvenance(result.getString("external_id"),result.getString("source")).withOrigin(examId,sourceId);
        }
        List<TrueFalseQuestion.Statement> statements = new ArrayList<>();
        try (PreparedStatement s = connection.prepareStatement("SELECT * FROM options WHERE question_id=? ORDER BY idx")) {
            s.setLong(1,id); try(ResultSet r=s.executeQuery()){while(r.next())statements.add(new TrueFalseQuestion.Statement(r.getString("text"),r.getInt("is_correct")==1,r.getString("explanation")));}
        }
        return new TrueFalseQuestion(id,result.getLong("topic_id"),result.getString("content"),result.getInt("difficulty"),result.getString("status"),tags,result.getString("analysis"),result.getString("hint"),result.getString("reasoning"),result.getString("solution"),statements).withProvenance(result.getString("external_id"),result.getString("source")).withOrigin(examId,sourceId);
    }

    private List<String> loadTags(Connection connection, long questionId) throws java.sql.SQLException {
        List<String> tags = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT t.name FROM tags t JOIN question_tags qt ON qt.tag_id=t.id WHERE qt.question_id=? ORDER BY t.name")) {
            statement.setLong(1, questionId);
            try (ResultSet result = statement.executeQuery()) { while (result.next()) tags.add(result.getString(1)); }
        }
        return tags;
    }

    private void bind(PreparedStatement statement, List<Object> parameters) throws java.sql.SQLException {
        for (int i = 0; i < parameters.size(); i++) statement.setObject(i + 1, parameters.get(i));
    }

    private String placeholders(int count) {
        StringJoiner joiner = new StringJoiner(",");
        for (int i = 0; i < count; i++) joiner.add("?");
        return joiner.toString();
    }
}
