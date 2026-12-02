# SmartExam

Website quản lý và làm đề thi OOP (IT3100). Backend Java 17, `HttpServer`, SQLite, Gson; frontend HTML/CSS/JavaScript thuần.

## 📂 Tài liệu dự án (thư mục `docs/`)

Tất cả file mô tả, tổng hợp và hướng dẫn đã được gom vào thư mục [`docs/`](./docs):

| File | Nội dung |
|------|----------|
| [`README.md`](./docs/README.md) | Hướng dẫn chạy dự án, phân quyền, yêu cầu, API chính |
| [`PROJECT_SUMMARY.md`](./docs/PROJECT_SUMMARY.md) | Tổng hợp thông tin dự án (cấu trúc, tính năng, API, OOP) |
| [`plan.md`](./docs/plan.md) | Đặc tả và kiến trúc chi tiết |
| [`txt_format.md`](./docs/txt_format.md) | Quy chuẩn TXT/JSON và bảng mã lỗi nhập câu hỏi |
| [`sample-architecture-structure.md`](./docs/sample-architecture-structure.md) | Đề xuất thiết kế OOP cho BTL (4 trụ cột, design pattern, refactoring) |

## 🚀 Chạy nhanh

```bash
mvn clean test
mvn exec:java
```
Mở trình duyệt tại `http://localhost:8080`.

Tài khoản mặc định: `admin` / `admin123` (Admin), `student` / `student123` (Student).

Xem chi tiết tại [`docs/README.md`](./docs/README.md).

## 🛠️ Cập nhật mới: sửa lỗi Phần A (12/2026)

Bản cập nhật sửa các lỗi trong **Phần A — Mã nguồn** của báo cáo kiểm tra dự án, chia làm 3 bước.

### Bước 1 — Hết lỗi 500 khi gửi dữ liệu sai

- Gửi thiếu trường, ví dụ đăng nhập mà quên `password`: trước đây server báo `500 Lỗi máy chủ`. Giờ trả `400 "Thiếu trường bắt buộc: password"`.
- Mở `/api/exams/abc`: trước đây hiện câu lỗi của Java (`For input string…`). Giờ trả `400 "ID không hợp lệ"`.
- Các lớp ngoại lệ đã có `serialVersionUID`, khi biên dịch không còn cảnh báo `[serial]`.

### Bước 2 — Xoá dữ liệu an toàn, đề thi đúng môn

- **Xoá câu hỏi, topic hoặc môn học đang được đề thi dùng** giờ nhận `409` kèm lý do rõ ràng, ví dụ *"Câu hỏi đang nằm trong 2 đề, không thể xoá"*. Trước đây server báo lỗi 500. Dữ liệu chưa được đề nào dùng vẫn xoá bình thường.
- **Mỗi đề chỉ thuộc một môn.** Trang *Tạo đề* có thêm ô **Môn học**, danh sách chủ đề chỉ hiện chủ đề của môn đã chọn. Trước đây đề có thể trộn câu OOP với câu Mạng máy tính.

### Bước 3 — Quy trình làm bài chặt chẽ hơn

- **Server tự tính giờ.** Khi sinh viên bấm làm bài, trang gọi `POST /api/exams/:id/start` để server ghi giờ bắt đầu và tính hạn chót. Nộp sau hạn chót (cho phép trễ 30 giây) thì bị từ chối với `"Đã hết giờ làm bài"`. Tải lại trang không làm đồng hồ chạy lại từ đầu.
- **Luật làm bài theo loại đề** (mẫu Strategy `AttemptPolicy`):

  | Loại đề | Số lượt | Xem đáp án sau khi nộp | Điểm ở danh sách đề |
  |---|---|---|---|
  | Ôn tập (`MIXED`) – luyện tập | Không giới hạn | Có | Điểm cao nhất |
  | Giữa kỳ / Cuối kỳ (`MIDTERM`/`FINAL`) – thi | **1 lượt** | Không, chỉ thấy điểm | Điểm của lượt đó |

- **Không sửa được câu hỏi đã có sinh viên làm** (`409`), để trang xem lại bài không lệch với điểm đã chấm.

### Ghi chú cho người dùng API

- **Phải gọi `start` trước khi nộp.** Gọi `POST /api/attempts` khi chưa bắt đầu làm bài sẽ nhận `400`.
- Thêm 3 ngoại lệ, đều trả `409`: `ResourceInUseException`, `ExamTimeExpiredException`, `AttemptLimitException`.
- Bộ test tăng từ 70 lên **83 ca, tất cả đều đạt**. Hai lớp test mới là `ExamLifecycleTest` (quy trình làm bài) và `ApiErrorHandlingTest` (gọi HTTP thật).