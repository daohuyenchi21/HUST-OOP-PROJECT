# SmartExam

Website quản lý và làm đề thi OOP (IT3100). Backend Java 17, `HttpServer`, SQLite, Gson; frontend HTML/CSS/JavaScript thuần.

## 📂 Tài liệu dự án (thư mục `docs/`)

Tất cả file mô tả, tổng hợp và hướng dẫn đã được gom vào thư mục [`docs/`](./docs):

| File | Nội dung |
|------|----------|
| [`README.md`](./docs/README.md) | Hướng dẫn chạy dự án, phân quyền, yêu cầu, API chính |
| [`PROJECT_SUMMARY.md`](./docs/PROJECT_SUMMARY.md) | Tổng hợp thông tin dự án (cấu trúc, tính năng, API, OOP) |
| [`plan.md`](./docs/plan.md) | Đặc tả và kiến trúc chi tiết |
| [`txt_format.md`](./docs/txt_format.md) | Quy chuẩn JSON v2 (định dạng khuyến nghị để nhập câu hỏi) và bảng mã lỗi |
| [`sample-architecture-structure.md`](./docs/sample-architecture-structure.md) | Đề xuất thiết kế OOP cho BTL (4 trụ cột, design pattern, refactoring) |

## 🚀 Chạy nhanh

```bash
mvn clean test
mvn exec:java
```
Mở trình duyệt tại `http://localhost:8080`.

Tài khoản mặc định: `admin` / `admin123` (Admin), `student` / `student123` (Student).

Xem chi tiết tại [`docs/README.md`](./docs/README.md).