# Cấu hình, tài khoản và lưu trữ

Nơi duy nhất mô tả biến môi trường, tài khoản mặc định và chỗ lưu dữ liệu. Triển khai thật: [`../operations/deploy.md`](../operations/deploy.md).

## Biến môi trường

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `DATABASE_URL` | (trống) | Chuỗi kết nối Postgres/Neon. Có biến này thì dùng Postgres, không có thì dùng SQLite |
| `SMARTEXAM_DB` | `smartexam.db` | Đường dẫn file SQLite (khi không có `DATABASE_URL`) |
| `SMARTEXAM_ADMIN_PASSWORD` | `admin123` | Mật khẩu `admin` khi tạo DB lần đầu; với Postgres bắt buộc ≥ 8 ký tự và khác `admin123` |
| `SMARTEXAM_PORT` / `PORT` | `8080` | Cổng HTTP (`SMARTEXAM_PORT` được ưu tiên; Render cấp `PORT`) |
| `SMARTEXAM_DB_POOL` | `5` | Số kết nối tối đa tới Postgres |

Ví dụ chạy ở cổng khác với DB riêng:

```bash
SMARTEXAM_PORT=9090 SMARTEXAM_DB=data/demo.db mvn exec:java
```

Trên Windows, `tools\run.cmd`, `tools\make_exams.cmd` và `tools\import_summaries.cmd` tự đọc `neon.env` ở thư mục gốc (đã `.gitignore`) qua `tools\load_env.cmd`.
Khi file này có `DATABASE_URL`, các lệnh này **ghi vào Neon thật**. Không commit file này và không dán chuỗi kết nối vào chat hay tài liệu.

## Tài khoản

- **Admin:** `admin`, tạo khi bảng người dùng còn trống. Với SQLite local mật khẩu mặc định là `admin123`; với Postgres app **từ chối khởi động**
  nếu `SMARTEXAM_ADMIN_PASSWORD` thiếu, ngắn hơn 8 ký tự hoặc là `admin123`.
- `SMARTEXAM_ADMIN_PASSWORD` chỉ có tác dụng ở lần tạo DB đầu. Đổi biến này **không** đổi mật khẩu của tài khoản đã có; muốn đổi phải cập nhật trực tiếp trong bảng `users`.
- **Student:** tự đăng ký ở trang đăng nhập. Tên đăng nhập không phân biệt hoa/thường. Muốn thử hai người dùng độc lập, mở thêm cửa sổ ẩn danh.

## Nơi lưu dữ liệu

| Dữ liệu | SQLite (máy bạn) | Postgres/Neon (bản thật) |
|---|---|---|
| Tài khoản, môn học, câu hỏi, đề, lượt làm, điểm | `smartexam.db` | Neon |
| Phiên đăng nhập (`sessions`, băm SHA-256, hạn 12 giờ) | `smartexam.db` | Neon |
| Hạn giờ làm bài (`attempts.expires_at`) | `smartexam.db` | Neon |
| Tập "Cần làm lại" (`user_question_state`) | `smartexam.db` | Neon |
| Bản sao file Admin upload | `data/materials/` | Đĩa tạm của Render, mất khi restart (câu hỏi đã nằm trong DB) |

- Khi khởi động, app tự nâng cấp DB cũ (mã môn, ID/nguồn/hash câu hỏi, topic duy nhất theo môn, thang độ khó 1–10) mà không mất dữ liệu.
  Nên sao lưu `smartexam.db` trước lần chạy đầu sau khi cập nhật.
- Sao lưu SQLite: dừng server rồi sao chép `smartexam.db` cùng `data/materials/`.
- Kiểm tra dung lượng và cập nhật của Neon: [`../operations/database.md`](../operations/database.md).

## Build và chạy

Cần JDK 17+, Maven 3.9+ và cổng `8080` còn trống.

```bash
mvn clean test       # toàn bộ test (SQLite + Postgres nhúng)
mvn package          # target/smartexam-1.0.0.jar
mvn exec:java        # chạy web tại http://localhost:8080
```
