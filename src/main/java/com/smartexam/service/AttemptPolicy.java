package com.smartexam.service;

import com.smartexam.exception.AttemptLimitException;
import com.smartexam.model.Attempt;
import com.smartexam.model.Exam;

import java.util.List;

/**
 * Luật làm bài (mẫu Strategy, giống {@link ExamGenerator}): được làm mấy lần,
 * khi nào được xem đáp án, điểm nào hiện ở danh sách đề.
 * <p>
 * {@link GradingService} và {@link ExamService} chỉ gọi qua interface này; thêm luật mới
 * (vd "được làm 3 lần") chỉ cần viết thêm một lớp, không sửa mã cũ.
 */
public interface AttemptPolicy {
    /** Tên luật gửi cho giao diện: {@code PRACTICE} hoặc {@code EXAM}. */
    String mode();

    /**
     * Kiểm tra sinh viên còn được bắt đầu lượt mới không.
     * @param previous mọi lượt trước đó của sinh viên với đề này (đã nộp hoặc đã bị đóng vì hết giờ)
     */
    void checkCanStart(Exam exam, List<Attempt> previous) throws AttemptLimitException;

    /** Có trả đáp án, giải thích và lời giải cho sinh viên khi nộp và xem lại bài không. */
    boolean revealAnswers(Exam exam);

    /** Điểm hiện ở danh sách đề; {@code null} khi chưa có lượt nộp. */
    Double displayedScore(List<Attempt> submitted);
}
