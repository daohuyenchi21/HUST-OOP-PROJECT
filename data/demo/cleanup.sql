-- Dọn CSDL mẫu data/demo/smartexam.sample.db (Phần B, idea.md).
-- Chạy bằng: com.smartexam.tools.BuildSampleDb (tách câu lệnh theo dấu chấm phẩy,
-- nên KHÔNG viết dấu chấm phẩy bên trong chuỗi hay chú thích).
-- Mọi câu lệnh đều chạy lại nhiều lần vẫn an toàn.

-- B5. Đề do tài khoản không phải Admin tạo thì không bao giờ được phát hành (ExamDao.isPublished)
-- nên là dữ liệu rác. Xoá đề, câu trong đề, lượt làm và câu trả lời đi kèm (bảng con trước).
DELETE FROM answers
WHERE attempt_id IN (
    SELECT a.id FROM attempts a
    JOIN exams e ON e.id = a.exam_id
    JOIN users u ON u.id = e.created_by
    WHERE u.role <> 'ADMIN'
);

DELETE FROM attempts
WHERE exam_id IN (
    SELECT e.id FROM exams e JOIN users u ON u.id = e.created_by WHERE u.role <> 'ADMIN'
);

DELETE FROM exam_questions
WHERE exam_id IN (
    SELECT e.id FROM exams e JOIN users u ON u.id = e.created_by WHERE u.role <> 'ADMIN'
);

DELETE FROM exams
WHERE created_by IN (SELECT id FROM users WHERE role <> 'ADMIN');

-- B4. Hai file gốc đã có trong repo ở data/samples (nội dung khớp 80/80 câu),
-- còn data/materials bị .gitignore bỏ qua. Trỏ lại đường dẫn tới file có thật.
UPDATE materials
SET file_path = 'data/samples/' || title
WHERE file_path LIKE 'data/materials/%'
  AND title IN ('oop_midterm_20.json', 'oop_source_bank_60.json');
