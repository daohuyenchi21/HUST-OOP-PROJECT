package com.smartexam.service;

import com.smartexam.model.ExamAudience;
import com.smartexam.model.PublicAudience;

import java.util.List;

/**
 * Yêu cầu sinh đề.
 * <ul>
 *   <li>{@code targetStudentId}: ID sinh viên đích do client gửi lên (có thể {@code null}).</li>
 *   <li>{@code audience}: đối tượng nhận đề đã được {@link ExamService} kiểm tra và tạo;
 *       các {@link ExamGenerator} chỉ đọc trường này.</li>
 *   <li>{@code courseId}: môn học của đề. Mỗi đề chỉ lấy câu hỏi của đúng một môn;
 *       {@code null} thì {@link ExamService} tự suy ra (môn duy nhất, hoặc môn của các topic đã chọn).</li>
 * </ul>
 */
public record GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                                String examType, String strategy, int timeLimitSec,
                                Long targetStudentId, ExamAudience audience, Long courseId) {

    /** Nạp chồng constructor: yêu cầu từ client, có chọn môn. */
    public GenerationRequest(int count, Long courseId, List<Long> topicIds, List<String> tags,
                             String examType, String strategy, int timeLimitSec, Long targetStudentId) {
        this(count, topicIds, tags, examType, strategy, timeLimitSec, targetStudentId, null, courseId);
    }

    /** Nạp chồng constructor: yêu cầu từ client, chưa có audience, chưa chọn môn. */
    public GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                             String examType, String strategy, int timeLimitSec, Long targetStudentId) {
        this(count, topicIds, tags, examType, strategy, timeLimitSec, targetStudentId, null, null);
    }

    /** Nạp chồng constructor: đề chung. */
    public GenerationRequest(int count, List<Long> topicIds, List<String> tags,
                             String examType, String strategy, int timeLimitSec) {
        this(count, topicIds, tags, examType, strategy, timeLimitSec, null, new PublicAudience(), null);
    }

    /** Bản sao đã chuẩn hóa, gắn audience đã kiểm tra và môn học đã xác định. */
    public GenerationRequest normalized(int count, long courseId, List<Long> topicIds, List<String> tags,
                                        String examType, String strategy, int timeLimitSec, ExamAudience audience) {
        return new GenerationRequest(count, topicIds, tags, examType, strategy, timeLimitSec,
                audience.targetStudentId(), audience, courseId);
    }
}
