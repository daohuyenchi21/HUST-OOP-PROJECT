# SmartExam – Hệ thống ôn tập cá nhân hóa

## 1. Tổng quan

**SmartExam** là ứng dụng web hỗ trợ sinh viên ôn thi từ các nguồn học liệu sẵn có như đề thi, bài tập, slide và tài liệu học tập. Người dùng có thể tải tài liệu lên hệ thống; hệ thống trích xuất nội dung, tổ chức thành ngân hàng câu hỏi và tạo các đề ôn tập phù hợp với năng lực, lịch sử làm bài và mục tiêu học tập của từng sinh viên.

Đề tài phù hợp với môn Lập trình hướng đối tượng vì bài toán có nhiều thực thể nghiệp vụ rõ ràng và các quan hệ kế thừa/đa hình tự nhiên.

## 2. Mục tiêu

- Quản lý tài liệu học tập và đề thi theo môn học, chủ đề.
- Trích xuất câu hỏi, đáp án và mức độ khó từ tài liệu (bản đầu có thể cho phép người dùng kiểm duyệt/chỉnh sửa thủ công).
- Xây dựng ngân hàng câu hỏi có thể tái sử dụng.
- Tạo đề ôn tập theo cấu hình: số câu, thời gian, chủ đề, độ khó.
- Cá nhân hóa đề dựa trên các câu làm sai, chủ đề còn yếu và mức độ thành thạo.
- Lưu lịch sử làm bài, chấm điểm và hiển thị tiến độ học tập.

## 3. Đối tượng sử dụng

- **Sinh viên:** tải tài liệu, làm đề, xem kết quả và nhận đề gợi ý.
- **Giảng viên/Quản trị viên:** quản lý môn học, duyệt tài liệu và chỉnh sửa ngân hàng câu hỏi.

## 4. Chức năng chính

1. Đăng ký, đăng nhập và phân quyền người dùng.
2. Quản lý môn học, chủ đề và tài liệu.
3. Tải lên PDF/DOCX/TXT; trích xuất văn bản từ tài liệu.
4. Tạo, sửa, duyệt câu hỏi trắc nghiệm/tự luận trong ngân hàng câu hỏi.
5. Sinh đề ôn tập ngẫu nhiên hoặc cá nhân hóa theo hồ sơ học tập.
6. Làm bài, chấm tự động với câu trắc nghiệm và lưu đáp án.
7. Thống kê điểm số, tỉ lệ đúng và các chủ đề cần cải thiện.

## 5. Mô hình đối tượng gợi ý

```text
User
├── Student
└── Admin

Course ──> Topic ──> LearningMaterial
                     └── ExtractedQuestion

Question (abstract)
├── MultipleChoiceQuestion
└── EssayQuestion

Exam ──> ExamQuestion ──> Question
Attempt ──> Answer
StudentProfile ──> LearningProgress
```

Một số ý tưởng OOP có thể áp dụng:

- `Question` là lớp trừu tượng; mỗi dạng câu hỏi tự cài đặt `validateAnswer()` và `calculateScore()`.
- Dùng đa hình để chấm điểm và hiển thị các loại câu hỏi khác nhau.
- `ExamGenerator` áp dụng Strategy Pattern cho các chiến lược sinh đề: ngẫu nhiên, theo chủ đề, theo điểm yếu.
- `DocumentExtractor` áp dụng Factory Pattern để chọn bộ trích xuất phù hợp với từng định dạng tệp.
- `RecommendationService` tính độ thành thạo theo chủ đề và đề xuất câu hỏi tiếp theo.

## 6. Luồng hoạt động cơ bản

```text
Tài liệu/đề thi → Trích xuất nội dung → Duyệt & chuẩn hóa câu hỏi
→ Ngân hàng câu hỏi → Sinh đề theo hồ sơ sinh viên
→ Làm bài & chấm điểm → Cập nhật tiến độ → Đề xuất đề tiếp theo
```

## 7. Phạm vi triển khai đề xuất

Để phù hợp thời gian làm bài tập lớn, phiên bản đầu tiên nên tập trung vào câu hỏi trắc nghiệm, nhập tài liệu TXT/PDF và cho phép quản trị viên xác nhận câu hỏi sau khi trích xuất. Phần AI/OCR có thể được mô phỏng bằng luật tách câu hỏi hoặc coi là hướng mở rộng; trọng tâm của đồ án vẫn là thiết kế OOP, quản lý dữ liệu và thuật toán cá nhân hóa.

## 8. Công nghệ dự kiến

- **Backend:** Java (Spring Boot) hoặc Java thuần theo yêu cầu môn học.
- **Frontend:** HTML/CSS/JavaScript, JavaFX hoặc React.
- **Cơ sở dữ liệu:** MySQL/PostgreSQL; có thể dùng file JSON ở giai đoạn đầu.
- **Xử lý tài liệu:** Apache PDFBox, Apache POI (nếu dùng Java).

## 9. Hướng phát triển

- OCR cho ảnh đề thi viết tay hoặc bản scan.
- Sinh câu hỏi từ nội dung tài liệu bằng AI, kèm bước kiểm duyệt.
- Lập kế hoạch ôn tập theo ngày thi và mục tiêu điểm số.
- Chia sẻ ngân hàng câu hỏi giữa các lớp học, có cơ chế đánh giá chất lượng câu hỏi.

## 10. Chi phí tối thiểu cần thiết

Phiên bản bài tập lớn có thể hoàn thành với **chi phí bắt buộc là 0 VNĐ** nếu chạy trên máy cá nhân hoặc máy chủ của trường. Các thành phần chính đều có lựa chọn miễn phí:

| Hạng mục | Phương án tối giản | Chi phí bắt buộc |
| --- | --- | ---: |
| Lập trình | JDK, IntelliJ IDEA Community/Eclipse, Git | 0 VNĐ |
| Backend và giao diện | Java/Spring Boot hoặc JavaFX; HTML/CSS/JS | 0 VNĐ |
| Cơ sở dữ liệu | MySQL/PostgreSQL cài trên máy hoặc SQLite | 0 VNĐ |
| Trích xuất tài liệu | Apache PDFBox, Apache POI, Tesseract OCR (nếu cần) | 0 VNĐ |
| Lưu trữ tài liệu | Lưu trên máy chạy ứng dụng | 0 VNĐ |
| Triển khai demo | Chạy `localhost` hoặc máy trong mạng nội bộ | 0 VNĐ |

Các khoản dưới đây chỉ phát sinh khi muốn đưa hệ thống lên Internet:

| Hạng mục tùy chọn | Mục đích | Ước tính |
| --- | --- | --- |
| Tên miền | Có đường dẫn riêng cho sản phẩm | khoảng 250.000–400.000 VNĐ/năm |
| VPS/cloud | Cho người khác dùng trực tuyến ổn định | khoảng 100.000–300.000 VNĐ/tháng |
| Dịch vụ AI | Tự động tạo/trích xuất câu hỏi chất lượng cao | có thể dùng gói miễn phí; trả phí theo mức sử dụng |

> Khuyến nghị cho đồ án: không cần mua tên miền, VPS hay API AI. Nhóm có thể demo trên `localhost`, dùng dữ liệu mẫu và luật trích xuất đơn giản; như vậy chi phí thực tế là **0 VNĐ**.
