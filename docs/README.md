# Tài liệu SmartExam

SmartExam là website luyện thi và làm đề trắc nghiệm môn Lập trình hướng đối tượng (IT3100, HUST).
Tổng quan, chạy nhanh và bản đang chạy: [`../README.md`](../README.md).

## Bắt đầu từ đâu

| Bạn là | Đọc |
|---|---|
| Học viên | [`guides/student-guide.md`](guides/student-guide.md) |
| Admin (nhập, duyệt câu hỏi, tạo đề) | [`guides/admin-guide.md`](guides/admin-guide.md) → [`reference/question-format.md`](reference/question-format.md) |
| Người triển khai, vận hành | [`operations/deploy.md`](operations/deploy.md) → [`operations/database.md`](operations/database.md) |
| Lập trình viên | [`design/architecture.md`](design/architecture.md) → [`design/neon-access.md`](design/neon-access.md) → [`reference/api.md`](reference/api.md) → [`reference/configuration.md`](reference/configuration.md) |
| Chấm bài tập lớn OOP | [`design/oop-design.md`](design/oop-design.md) |

## Mục lục

### `guides/`: hướng dẫn sử dụng

| File | Nội dung |
|---|---|
| [`student-guide.md`](guides/student-guide.md) | Thi, đánh dấu, làm lại tập "Cần làm lại" và đọc tóm tắt lý thuyết |
| [`admin-guide.md`](guides/admin-guide.md) | Nhập câu hỏi (có xem trước từng câu), duyệt hàng loạt, tạo đề, quản lý nội dung từng đề, tóm tắt lý thuyết, dữ liệu có sẵn |

### `reference/`: tra cứu

| File | Nội dung |
|---|---|
| [`api.md`](reference/api.md) | Toàn bộ endpoint, quyền và mã lỗi HTTP |
| [`configuration.md`](reference/configuration.md) | Biến môi trường, tài khoản, nơi lưu dữ liệu, build và chạy |
| [`question-format.md`](reference/question-format.md) | Đặc tả file câu hỏi JSON v2, mã lỗi, `check_bank`, xem trước khi nhập; phụ lục TXT cũ |
| [`difficulty.md`](reference/difficulty.md) | Thang độ khó 1–10, rubric, kết quả chấm; lý do từng câu ở [`difficulty-ratings.csv`](reference/difficulty-ratings.csv) |

### `design/`: thiết kế

| File | Nội dung |
|---|---|
| [`architecture.md`](design/architecture.md) | Kiến trúc, phân quyền, mô hình dữ liệu, quy tắc nghiệp vụ, quyết định thiết kế |
| [`neon-access.md`](design/neon-access.md) | Code truy cập Neon/Postgres: chuỗi kết nối, pool, giao dịch, schema, migration, DAO, khác biệt với SQLite |
| [`oop-design.md`](design/oop-design.md) | 4 trụ cột OOP, design pattern, lộ trình refactor, checklist BTL |

### `operations/`: vận hành

| File | Nội dung |
|---|---|
| [`deploy.md`](operations/deploy.md) | Neon + Render từ đầu đến cuối, cập nhật dữ liệu, xử lý sự cố |
| [`database.md`](operations/database.md) | Truy vấn xem dung lượng và cập nhật của Neon, số liệu mới nhất |

### `reports/`: báo cáo một lần

| File | Nội dung |
|---|---|
| [`import-04-12.md`](reports/import-04-12.md) | Rà soát và làm lại file câu hỏi bổ sung `04-12.json` (93 → 33 câu) |
| [`review-quang-khai.md`](reports/review-quang-khai.md) | Rà soát đề giữa kỳ 20251 trong `data/OOP Tests/quang-khai` (80 → 67 câu, sửa đáp án, gắn tag và độ khó) |

### Gốc `docs/`

| File | Nội dung |
|---|---|
| [`project-status.md`](project-status.md) | Lịch sử giai đoạn, việc đã làm và việc còn lại |

## Quy ước

- **Một nguồn cho mỗi sự thật:** API chỉ ở `reference/api.md`, biến môi trường chỉ ở `reference/configuration.md`, các tài liệu khác link về đó.
- Tên file `kebab-case` bằng chữ thường không dấu; thư mục theo mục đích (hướng dẫn / tra cứu / thiết kế / vận hành / báo cáo).
- Link trong tài liệu là đường dẫn tương đối, bắt đầu từ thư mục của file chứa link.
- Báo cáo ở `reports/` ghi lại một lần xử lý và không được cập nhật liên tục; số liệu hiện hành xem `project-status.md` và `operations/database.md`.
