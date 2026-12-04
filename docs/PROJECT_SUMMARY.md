# 📋 TỔNG HỢP THÔNG TIN DỰ ÁN – SMARTEXAM

**Tên dự án:** SmartExam
**Mục đích:** Website luyện thi và làm đề trắc nghiệm môn Lập trình Hướng Đối tượng (IT3100, HUST); có thêm ngân hàng Mạng máy tính (IT3080).
**Bản đang chạy:** <https://hust-oop-project.onrender.com/> (Render Free + Neon Postgres, Singapore)
**Nhánh phát triển hiện tại:** `03-12-2026`
**Trạng thái:** Đã deploy. Có chế độ Ôn tập/Thi, tập "Câu hỏi cần làm lại", 10 đề cuối kỳ OOP, độ khó thang 1–10.

---

## 1. THÔNG TIN CHUNG

| Mục | Chi tiết |
|-----|----------|
| **Ngôn ngữ chính** | Java 17 (backend), HTML/CSS/JavaScript thuần (frontend) |
| **Backend** | `com.sun.net.httpserver.HttpServer`, Gson, JDBC + HikariCP |
| **Cơ sở dữ liệu** | SQLite (chạy trên máy, mặc định) hoặc **Postgres/Neon** (khi có `DATABASE_URL`) |
| **Công cụ build** | Apache Maven 3.9+ (`pom.xml`, `exec-maven-plugin`) |
| **Kiểm thử** | JUnit 5: unit, luồng đầu-cuối, hai người dùng (service + HTTP), Postgres nhúng (zonky), bộ test "vàng" giao thức nhập |
| **Triển khai** | `Dockerfile` → Render Web Service (Free); dữ liệu ở Neon |
| **Cổng mặc định** | `8080` (`SMARTEXAM_PORT` hoặc `PORT`) |

---

## 2. PHÂN QUYỀN

| Chức năng | Admin | Student |
|-----------|:-----:|:-------:|
| Quản lý môn học, topic, tag | ✅ | Chỉ xem |
| Nhập, sửa, duyệt ngân hàng câu hỏi (kể cả sửa độ khó) | ✅ | ❌ |
| Tạo và phát hành đề | ✅ | ❌ |
| Xem trước đề | ✅ | — |
| Ôn tập (không tính giờ), thi (tính giờ và điểm), xem kết quả | ❌ | ✅ |
| Đánh dấu câu, tập "Câu hỏi cần làm lại" | ❌ | ✅ |

Học viên tự đăng ký (tên đăng nhập không phân biệt hoa/thường). Tài khoản `admin` được tạo khi DB còn trống, mật khẩu lấy từ
`SMARTEXAM_ADMIN_PASSWORD` (mặc định `admin123` chỉ dành cho SQLite chạy local; với Postgres app từ chối mật khẩu yếu khi seed).
Dữ liệu cá nhân (điểm, tập làm lại) tách theo từng tài khoản; sai quyền trả `403`, chưa đăng nhập trả `401`.

---

## 3. CẤU TRÚC THƯ MỤC

```
src/main/java/com/smartexam/
  Main.java      Điểm vào: đọc biến môi trường, chọn SQLite/Postgres
  model/         User (Admin/Student), Question (MCQ/TF), Exam, Attempt, AttemptState...
  dao/           Database (hai dialect), *Dao, SessionDao, ReviewDao
  service/       Nhập câu hỏi, sinh đề (Random/Topic/Balanced/Weakness), BlueprintExamSelector, GradingService, ReviewService
  web/           HttpServer, Router, session cookie, handler
  util/          JSON, hash mật khẩu, validation
  tools/         MakeExams (nạp ngân hàng + tạo đề hàng loạt), CheckBank
src/main/resources/   schema.sql (SQLite), schema-postgres.sql
src/test/java/        Unit, luồng đầu-cuối, hai người dùng, độ khó, Postgres nhúng
public/               Giao diện web (HTML/CSS/JS thuần)
data/banks/           Ngân hàng câu hỏi JSON theo môn (IT3100-oop, IT3080)
data/samples/         Dữ liệu mẫu cũ
tools/                run.cmd, make_exams.cmd/.sh, check_bank.cmd/.sh, load_env.cmd
docs/                 Tài liệu
Dockerfile            Image cho Render
neon.env              Biến môi trường cục bộ (đã .gitignore, không commit)
smartexam.db          Database SQLite mẫu
```

---

## 4. TÍNH NĂNG CHÍNH

1. **Ngân hàng câu hỏi:** nhập `.json` (khuyến nghị) hoặc `.txt` cũ, ≤ 2 MB; trạng thái `PENDING` → `APPROVED`; hỗ trợ khối mã lệnh; trùng nội dung bị bỏ qua; nhập lại cập nhật theo `id`; có chế độ kiểm tra trước. Nhãn và bộ lọc **độ khó 1–10**.
2. **Tạo đề:** loại đề, số câu, thời gian; chiến lược **Ngẫu nhiên**, **Theo chương** (chọn nhiều chủ đề, chia đều), **Cân bằng độ khó** (35% dễ / 50% vừa / 15% khó) và **Phần yếu**; lọc khoảng độ khó; tag. Tạo hàng loạt bằng `make_exams`.
3. **Chế độ Ôn tập:** không tính giờ, **Kiểm tra** từng câu, hiện đúng/sai và lời giải ngay; không ghi điểm.
4. **Chế độ Thi:** đồng hồ do server giữ (tải lại trang không reset; nộp trễ quá 30 giây trả `409`); chấm điểm khi nộp; mở khóa lời giải theo bước Phân tích → Hint → Suy nghĩ → Lời giải.
5. **Đánh dấu làm lại (★)** ở mọi chế độ và mục **Cần làm lại**: câu làm sai hoặc đã đánh dấu vào tập; làm đúng (đủ 1,0 điểm) mà không còn đánh dấu thì rời tập.
6. **10 đề cuối kỳ OOP:** 87 câu IT3100, mỗi đề 30 câu (20 MCQ + 10 Đúng/Sai) / 45 phút.
7. **Bảo mật:** phiên đăng nhập lưu băm token trong DB (hạn 12 giờ); đáp án và lời giải chỉ trả sau khi nộp hoặc kiểm tra từng câu; Postgres bắt buộc mật khẩu admin ≥ 8 ký tự.

---

## 5. API CHÍNH

| Method | Endpoint | Quyền | Chức năng |
|--------|----------|-------|-----------|
| `POST` | `/api/register`, `/api/login`, `/api/logout` | Guest/User | Xác thực |
| `GET` | `/api/me` | User | Người dùng hiện tại |
| `GET` | `/api/exams`, `/api/exams/:id` | User | Danh sách đề; chi tiết đề không kèm đáp án |
| `POST` | `/api/exams/generate` | Admin | Tạo và phát hành đề (`strategy`, `topicIds`, `minDifficulty`, `maxDifficulty`, `title`...) |
| `PUT` | `/api/exams/:id/regenerate` | Admin sở hữu | Tạo lại câu của đề chưa có lượt nộp |
| `POST` | `/api/attempts/start` | Student | Bắt đầu hoặc tiếp tục lượt thi, trả hạn nộp |
| `POST` | `/api/attempts` | Student | Nộp và chấm bài |
| `GET` | `/api/attempts/:id` | Student | Kết quả một lượt đã nộp |
| `POST` | `/api/practice/check` | Student | Chấm một câu ở chế độ ôn tập |
| `GET` / `PUT` | `/api/review-set`, `/api/review-set/:questionId` | Student | Tập cần làm lại; bật/tắt đánh dấu |
| `GET` | `/api/questions` | Admin | Quản lý ngân hàng câu hỏi |
| `POST` | `/api/questions/import`, `/api/questions/validate`, `/api/materials/upload` | Admin | Nhập và kiểm tra (`?dryRun=true` để chỉ kiểm tra) |
| `POST` | `/api/questions/approve` | Admin | Duyệt hàng loạt `{"ids":[...]}` |
| `GET/POST/PUT/DELETE` | `/api/courses`, `/api/topics`, `/api/tags` | Admin ghi, User xem | Danh mục |

---

## 6. CÁCH CHẠY

```bash
java -version      # JDK 17+
mvn -version       # Maven 3.9+
mvn test           # toàn bộ test (SQLite + Postgres nhúng)
mvn exec:java      # chạy web → http://localhost:8080
```

Trên Windows: `tools\run.cmd` đọc `neon.env` và in ra đang dùng Neon hay SQLite.

**Biến môi trường:**

| Biến | Mặc định | Ý nghĩa |
|------|----------|---------|
| `DATABASE_URL` | (trống) | Chuỗi kết nối Postgres/Neon; có biến này thì không dùng SQLite |
| `SMARTEXAM_DB` | `smartexam.db` | Đường dẫn SQLite (khi không có `DATABASE_URL`) |
| `SMARTEXAM_ADMIN_PASSWORD` | `admin123` | Mật khẩu `admin` khi DB tạo lần đầu; Postgres bắt buộc ≥ 8 ký tự, khác `admin123` |
| `SMARTEXAM_PORT` / `PORT` | `8080` | Cổng HTTP (`SMARTEXAM_PORT` ưu tiên) |
| `SMARTEXAM_DB_POOL` | `5` | Số kết nối tối đa tới Postgres |

---

## 7. LƯU TRỮ DỮ LIỆU

- **Postgres/Neon (bản đang chạy):** tài khoản, phiên đăng nhập, môn học, câu hỏi, đề, lượt làm, điểm và tập "Cần làm lại". Render khởi động lại không mất dữ liệu.
- **`smartexam.db` (SQLite, local):** cùng cấu trúc, dùng khi không có `DATABASE_URL`; tự nâng cấp schema khi khởi động.
- **Phiên đăng nhập:** bảng `sessions` (băm SHA-256 của token, hạn 12 giờ).
- **Hạn giờ làm bài:** `attempts.expires_at` do server giữ.
- **`data/materials/`:** bản sao file Admin upload; trên Render là đĩa tạm (mất khi restart) nhưng câu hỏi đã nằm trong DB.

---

## 8. DỮ LIỆU MẪU VÀ NGÂN HÀNG

| File | Số câu | Ghi chú |
|------|--------|---------|
| `data/banks/IT3100-oop/IT3100-oop.json` | 87 (51 MCQ + 36 TF) | Ngân hàng chính; nguồn của 10 đề cuối kỳ |
| `data/banks/IT3100-oop/04-12.json` | 19 | Bổ sung từ đề 20241/20232/bài tập tổng hợp; đã nhập Neon, chờ duyệt ([`import-04-12.md`](import-04-12.md)) |
| `data/banks/IT3080/*.json` | 234 | Mạng máy tính (cuối kỳ 20241, ngân hàng 1–3) |
| `data/samples/*.json` | 20 + 60 | Dữ liệu mẫu cũ |

Độ khó của toàn bộ 321 câu trong `data/banks/` đã được chấm lại (xem [`difficulty.md`](difficulty.md)).

---

## 9. THIẾT KẾ HƯỚNG ĐỐI TƯỢNG (OOP) – TÓM TẮT

- **Kế thừa và đa hình:** `User → Admin/Student`; `Question → MultipleChoiceQuestion / TrueFalseQuestion` (mỗi loại tự chấm điểm theo cách riêng).
- **Đóng gói:** trường nhạy cảm (`passwordHash`, điểm, trạng thái) `private`, truy xuất qua getter.
- **Strategy:** `ExamGenerator` với `RandomExamGenerator`, `TopicExamGenerator`, `BalancedExamGenerator`, `WeaknessExamGenerator`.
- **Factory:** `ExtractorFactory` chọn `JsonExtractor` hoặc `TxtExtractor` theo loại file.
- **DAO + Service:** DAO chỉ truy cập dữ liệu, Service giữ nghiệp vụ, Handler chỉ parse request và gọi Service.

Phân tích và đề xuất chi tiết xem [`sample-architecture-structure.md`](sample-architecture-structure.md).

---

## 10. FILE THAM KHẢO LIÊN QUAN

| File | Nội dung |
|------|----------|
| [`../README.md`](../README.md) | Tổng quan, chạy nhanh, triển khai Neon → Render |
| [`README.md`](README.md) | Hướng dẫn chi tiết cho người dùng và quản trị |
| [`deploy.md`](deploy.md) | Triển khai Render + Neon, cập nhật dữ liệu, xử lý sự cố |
| [`difficulty.md`](difficulty.md), [`difficulty_ratings.csv`](difficulty_ratings.csv) | Thang độ khó 1–10, rubric, kết quả chấm lại |
| [`import-04-12.md`](import-04-12.md) | Báo cáo rà soát và làm lại file trích `04-12.json` |
| [`plan.md`](plan.md) | Đặc tả và kiến trúc (mục 12–13: giai đoạn 2) |
| [`txt_format.md`](txt_format.md) | Quy chuẩn JSON v2 và bảng mã lỗi |
| [`sample-architecture-structure.md`](sample-architecture-structure.md) | Đề xuất thiết kế OOP cho BTL |
| `pom.xml` | Cấu hình Maven và dependency |
