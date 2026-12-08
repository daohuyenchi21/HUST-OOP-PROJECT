# SmartExam

Website luyện thi và làm đề trắc nghiệm môn **Lập trình hướng đối tượng (IT3100, HUST)**. Admin nhập ngân hàng câu hỏi và tạo đề;
học viên thi tính giờ có điểm rồi làm lại tập **"Câu hỏi cần làm lại"** (câu sai hoặc đã đánh dấu) riêng cho từng người, và đọc tóm tắt lý thuyết từng chương.

- **Bản đang chạy:** <https://hust-oop-project.onrender.com/> (Render Free tự ngủ khi không có người dùng, lần mở đầu có thể chờ 30–60 giây).
- **Công nghệ:** Java 17 (`com.sun.net.httpserver`), Gson, HikariCP, JDBC; frontend HTML/CSS/JavaScript thuần (không framework).
- **Dữ liệu:** SQLite khi chạy trên máy, **Postgres (Neon)** khi triển khai thật. Cùng một mã nguồn, chọn bằng biến môi trường.

## Mục lục

1. [Tính năng](#tính-năng)
2. [Chạy trên máy](#chạy-trên-máy)
3. [Triển khai](#triển-khai)
4. [Cấu trúc dự án](#cấu-trúc-dự-án)
5. [Kiểm thử](#kiểm-thử)
6. [Tài liệu](#tài-liệu)

## Tính năng

**Admin**
- Nhập câu hỏi từ file JSON (khuyến nghị) hoặc TXT cũ, có chế độ kiểm tra trước (không ghi DB): báo lỗi kèm vị trí, mã lỗi và **bảng xem trước từng câu** (mới / cập nhật / bỏ qua / lỗi, lọc và tìm, so sánh trước/sau với câu đang có).
- Duyệt câu hỏi từng câu hoặc **hàng loạt** (chọn nhiều, hoặc "Chọn tất cả câu chờ duyệt"); chỉ câu `APPROVED` mới dùng để tạo đề.
- Quản lý môn học, topic, tag; tải **file markdown tóm tắt lý thuyết** cho từng chương.
- Quản lý nội dung từng đề (mỗi đề giữ bản sao câu hỏi riêng): sửa, gỡ, thêm câu, đồng bộ từ ngân hàng, xóa đề.
- Tạo đề theo thứ tự **môn học → chủ đề (trống là cả môn) → tag (câu phải có đủ tag đã chọn)**, có số câu phù hợp cập nhật ngay khi chọn; **tên tùy chọn** và bốn chiến lược: **Ngẫu nhiên**, **Theo chương** (chia đều số câu), **Cân bằng độ khó** (tỷ lệ 35/50/15), **Phần yếu**;
  lọc theo **khoảng độ khó 1–10**. Tạo hàng loạt bằng công cụ `make_exams`.
- Mỗi câu có **độ khó thang 1–10**, hiển thị nhãn và có bộ lọc ([`docs/reference/difficulty.md`](docs/reference/difficulty.md)).

**Học viên**
- **Thi:** tính giờ do server giữ, chấm điểm khi nộp, xem lời giải theo từng bước (Phân tích → Hint → Suy nghĩ → Lời giải). Bảng đề có cột **Điểm** của từng đề.
- **Đánh dấu làm lại (★)** lúc thi; câu làm sai khi thi tự vào tập **Cần làm lại**.
- **Làm lại tập (theo từng môn):** một lượt nộp bài có thống kê (không đáp án trong lúc làm); câu đúng rời tập, câu sai ở lại; sau khi nộp có **báo cáo ngắn** (sai theo chủ đề, câu còn sai).
- **Môn học:** xem tóm tắt lý thuyết (markdown) của từng chương.
- **Tổng quan theo môn:** chọn môn → xem tiến độ từng chủ đề → tag (thành thạo theo lần trả lời gần nhất của từng câu, độ phủ, chủ đề/tag yếu nhất); trang **Đề thi** gom đề theo môn.

Phân quyền và quy tắc chi tiết: [`docs/design/architecture.md`](docs/design/architecture.md). Hướng dẫn từng vai trò:
[Admin](docs/guides/admin-guide.md), [học viên](docs/guides/student-guide.md).

## Chạy trên máy

Cần JDK 17+ và Maven 3.9+.

```bash
mvn test            # chạy toàn bộ test
mvn exec:java       # chạy web
```

Mở <http://localhost:8080>. Mặc định app dùng file `smartexam.db` (SQLite) đã có sẵn 87 câu IT3100 và 10 đề.

- Admin: `admin` / `admin123` (chỉ dùng được với SQLite ở máy bạn).
- Học viên: bấm **Đăng ký** trên trang đăng nhập. Muốn thử hai người dùng độc lập, mở thêm cửa sổ ẩn danh.
- Trên Windows có thể dùng `tools\run.cmd` (tự đọc `neon.env`, tức nối vào Neon thật nếu file đó có `DATABASE_URL`).

Biến môi trường (`DATABASE_URL`, `SMARTEXAM_DB`, `SMARTEXAM_ADMIN_PASSWORD`, `PORT`...), tài khoản và chỗ lưu dữ liệu:
[`docs/reference/configuration.md`](docs/reference/configuration.md).

## Triển khai

Bản công khai chạy trên **Neon** (giữ dữ liệu) và **Render** (chạy server Java trong Docker). Ba bước:

1. Tạo database trên Neon, lấy chuỗi kết nối pooled và lưu vào `neon.env` (đã `.gitignore`, **không commit, không gửi lên chat**).
2. Nạp ngân hàng và tạo 10 đề: `tools\make_exams.cmd --import data\banks\IT3100-oop\IT3100-oop.json --approve-imported --exams 10 --count 30 --minutes 45`.
3. Tạo Web Service trên Render (Runtime Docker), đặt `DATABASE_URL` và `SMARTEXAM_ADMIN_PASSWORD`.

Từng bước chi tiết, cập nhật dữ liệu sau khi deploy và xử lý sự cố: [`docs/operations/deploy.md`](docs/operations/deploy.md).
Theo dõi dung lượng Neon: [`docs/operations/database.md`](docs/operations/database.md).

> `tools\run.cmd` và `tools\make_exams.cmd` luôn đọc `neon.env`, tức là ghi vào Neon thật.

## Cấu trúc dự án

```text
src/main/java/com/smartexam/
  model/ dao/ service/ web/ util/   Mô hình, truy cập DB, nghiệp vụ, HTTP, tiện ích
  tools/                            MakeExams (tạo đề hàng loạt), CheckBank (kiểm tra ngân hàng)
src/main/resources/ schema.sql (SQLite), schema-postgres.sql (Postgres)
src/test/java/      Unit, luồng đầu-cuối, hai người dùng, Postgres nhúng
public/             Giao diện web (HTML/CSS/JS thuần)
data/banks/         Ngân hàng câu hỏi (JSON) theo môn
data/summaries/     Tóm tắt lý thuyết (markdown) từng chương
tools/              run.cmd, make_exams.cmd/.sh, check_bank.cmd/.sh, import_summaries.cmd/.sh
docs/               Tài liệu
Dockerfile          Image cho Render
smartexam.db        Database SQLite mẫu (87 câu IT3100, 10 đề)
```

Cây đầy đủ và vai trò từng lớp: [`docs/design/architecture.md`](docs/design/architecture.md) §8.
Áp dụng OOP (lớp trừu tượng `User`/`Question`, Strategy sinh đề, Factory, DAO/Service): [`docs/design/oop-design.md`](docs/design/oop-design.md).

## Kiểm thử

```bash
mvn test
```

88 test, chạy trên **SQLite và Postgres nhúng** (không cần tài khoản Neon): bộ test "vàng" của giao thức nhập câu hỏi, luồng đầu-cuối, bộ chọn đề,
hai người dùng khác nhau (cô lập dữ liệu, `401/403/409`), tạo đề theo chủ đề/độ khó, duyệt hàng loạt và migration thang độ khó.
Danh sách nhóm test: [`docs/design/architecture.md`](docs/design/architecture.md) §9.

## Tài liệu

Mục lục đầy đủ: [`docs/README.md`](docs/README.md).

| Cần | Xem |
|---|---|
| Làm đề, làm lại tập câu sai, đọc tóm tắt | [`docs/guides/student-guide.md`](docs/guides/student-guide.md) |
| Nhập, duyệt câu hỏi, tạo đề | [`docs/guides/admin-guide.md`](docs/guides/admin-guide.md) |
| API | [`docs/reference/api.md`](docs/reference/api.md) |
| Biến môi trường, tài khoản, lưu trữ | [`docs/reference/configuration.md`](docs/reference/configuration.md) |
| Định dạng file câu hỏi và mã lỗi | [`docs/reference/question-format.md`](docs/reference/question-format.md) |
| Thang độ khó 1–10 | [`docs/reference/difficulty.md`](docs/reference/difficulty.md) |
| Kiến trúc và quy tắc nghiệp vụ | [`docs/design/architecture.md`](docs/design/architecture.md) |
| Code truy cập Neon/Postgres (pool, giao dịch, migration, DAO) | [`docs/design/neon-access.md`](docs/design/neon-access.md) |
| Triển khai Neon + Render | [`docs/operations/deploy.md`](docs/operations/deploy.md) |
| Tiến độ, việc còn lại | [`docs/project-status.md`](docs/project-status.md) |
