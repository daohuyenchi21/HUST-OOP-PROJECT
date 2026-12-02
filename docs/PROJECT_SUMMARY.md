# 📋 TỔNG HỢP THÔNG TIN DỰ ÁN – SMARTEXAM

**Thư mục:** `D:\Documents\hust-details\term-2026.1\OOP\PROJECT\`  
**Tên dự án:** SmartExam  
**Mục đích:** Website quản lý và làm đề thi môn Lập trình Hướng Đối tượng (IT3100)  
**Trạng thái:** Hoàn chỉnh cơ bản, đã có dữ liệu mẫu & kiểm thử

---

## 1. THÔNG TIN CHUNG

| Mục | Chi tiết |
|-----|----------|
| **Ngôn ngữ chính** | Java 17 (backend), HTML/CSS/JavaScript thuần (frontend) |
| **Công nghệ backend** | `com.sun.net.httpserver.HttpServer`, SQLite (JDBC), Gson (JSON) |
| **Công cụ build** | Apache Maven 3.9+ (`pom.xml`, `exec-maven-plugin`) |
| **Kiểm thử** | JUnit (unit + integration + bộ test "vàng" giao thức nhập) |
| **Cổng mặc định** | `8080` (tùy chỉnh qua `SMARTEXAM_PORT`) |
| **Truy cập** | `http://localhost:8080` |

---

## 2. PHÂN QUYỀN

| Chức năng | Admin | Student |
|-----------|:-----:|:-------:|
| Quản lý môn học, topic, tag | ✅ | Chỉ xem |
| Nhập, sửa, duyệt ngân hàng câu hỏi | ✅ | ❌ |
| Tạo và phát hành đề | ✅ | ❌ |
| Xem danh sách đề đã phát hành | ✅ | ✅ |
| Làm bài, nộp bài, xem kết quả | ❌ | ✅ |

**Tài khoản mặc định:** `admin` / `admin123`; `student` / `student123`

---

## 3. CẤU TRÚC THƯ MỤC

```
src/main/java/com/smartexam/
  model/      User, Question, Exam, Attempt, Answer...
  dao/        Truy cập SQLite (Transaction, PreparedStatement)
  service/    Import câu hỏi, Strategy sinh đề, Chấm điểm, Gợi ý
  web/        HttpServer, Router, Session cookie, Handler
  util/       JSON, Hash mật khẩu, Validation
src/main/resources/schema.sql          Khởi tạo/nâng cấp CSDL
src/main/java/com/smartexam/tools/     CheckBank.java (lệnh kiểm tra ngân hàng)
src/test/java/                         Unit, integration, test "vàng" giao thức nhập
src/test/resources/bank/               Mẫu TXT/JSON đúng/sai + bank_tests.json
public/                                8 màn hình web (HTML/CSS/JS)
tools/                                 check_bank.sh/.cmd, build_oop_bank.js
data/materials/                        Bản sao file Admin upload
data/samples/                          Dữ liệu mẫu TXT/JSON
smartexam.db                           SQLite đang chạy (tự chép từ data/demo/smartexam.sample.db, không commit)
```

---

## 4. TÍNH NĂNG CHÍNH

1. **Quản lý ngân hàng câu hỏi:** Nhập file `.txt`/`.json` (TXT v2, JSON v2, ≤ 2MB), trạng thái `PENDING` → `APPROVED`/`REJECTED`, hỗ trợ khối mã lệnh (```code```), trùng nội dung bị bỏ qua, cập nhật theo ID.
2. **Tạo đề:** Chọn **môn học** (mỗi đề chỉ thuộc một môn, danh sách topic lọc theo môn), rồi chọn loại đề, số câu, thời gian, chiến lược, topic & tag; tỷ lệ mặc định 65% MCQ / 35% Đúng/Sai.
3. **Làm bài:** Đồng hồ đếm ngược, mở khóa تدريجي (Phân tích → Hint → Suy nghĩ → Lời giải), nộp bài, chấm điểm tự động.
4. **Xem kết quả:** Xem điểm, làm lại đề từ danh sách đã nộp.
5. **Bảo mật:** Backend trả `403` cho thao tác không đúng quyền; đáp án & tutorial chỉ trả sau khi nộp bài hoặc xem kết quả riêng.

---

## 5. API CHÍNH

| Method | Endpoint | Quyền | Chức năng |
|--------|----------|-------|-----------|
| `POST` | `/api/login`, `/api/register`, `/api/logout` | Guest/User | Xác thực |
| `GET` | `/api/exams` | User | Danh sách đề đã phát hành |
| `POST` | `/api/exams/generate` | Admin | Tạo & phát hành đề (`courseId` chọn môn) |
| `PUT` | `/api/exams/:id/regenerate` | Admin sở hữu | Tạo lại câu của đề chưa nộp |
| `GET` | `/api/exams/:id` | User | Lấy đề (không đáp án) |
| `POST` | `/api/attempts` | Student | Nộp & chấm bài |
| `GET` | `/api/questions` | Admin | Quản lý ngân hàng câu hỏi |
| `POST` | `/api/materials/upload` | Admin | Upload & import TXT/JSON (`?dryRun=true` để kiểm tra) |
| `POST` | `/api/questions/validate` | Admin | Kiểm tra nội dung dán vào, không ghi DB |

---

## 6. CÁCH CHẠY

```bash
# Kiểm tra môi trường
java -version      # JDK 17 (dự án biên dịch cho Java 17)
mvn -version       # Maven 3.9+, phải báo "Java version: 17..."

# Build & kiểm thử
mvn clean test
mvn package

# Chạy ứng dụng
mvn exec:java
# → Mở http://localhost:8080
```

> ⚠️ **Dự án dùng JDK 17.** `pom.xml` biên dịch cho Java 17 (`maven.compiler.source/target = 17`). Nếu VS Code (tiện ích *Java upgrade / App Modernization* của GitHub Copilot) hỏi **"Upgrade Java"** hoặc đề nghị nâng lên Java 21/25, hãy **bỏ qua**: tiện ích sẽ tự sửa `pom.xml` và tài liệu sang bản mới, trong khi máy của nhóm chỉ có JDK 17 nên dự án sẽ không biên dịch được. Nếu lỡ bấm, khôi phục bằng `git checkout -- pom.xml README.md docs/`.

**Biến môi trường:**

| Biến | Mặc định | Ý nghĩa |
|------|----------|---------|
| `SMARTEXAM_PORT` | `8080` | Cổng HTTP |
| `SMARTEXAM_DB` | `smartexam.db` | Đường dẫn SQLite đang chạy |
| `SMARTEXAM_SAMPLE_DB` | `data/demo/smartexam.sample.db` | DB mẫu, chép ra khi chưa có DB đang chạy |
| `SMARTEXAM_ADMIN_PASSWORD` | `admin123` | Mật khẩu Admin khi DB tạo lần đầu |

**Ví dụ:** `SMARTEXAM_PORT=9090 SMARTEXAM_DB=data/demo.db mvn exec:java`

---

## 7. LƯU TRỮ DỮ LIỆU

- **`smartexam.db`**: SQLite lưu tài khoản, môn học, topic, tag, câu hỏi, đáp án, đề đã phát hành, lượt làm và điểm. Tự nâng cấp schema khi khởi động (không mất dữ liệu).
- **`data/materials/`**: Bản sao nguyên liệu TXT/JSON do Admin upload.
- **Session**: Lưu trong RAM tiến trình Java, hết khi restart server hoặc sau 12 giờ.
- **Hạn giờ làm bài**: Server lưu giờ bắt đầu của lượt làm trong bảng `attempts` và từ chối bài nộp quá hạn (cho trễ 30 giây).

> **Lưu ý:** Restart không làm mất SQLite và file upload, nhưng người dùng phải đăng nhập lại. Trước khi cập nhật, nên sao lưu `smartexam.db` và `data/materials/`.

---

## 8. DỮ LIỆU MẪU

| File | Số câu | Ghi chú |
|------|--------|---------|
| `data/samples/oop_midterm_20.json` | 20 | Câu ban đầu |
| `data/samples/oop_source_bank_60.json` | 60 | Chuẩn hóa từ DOCX/PDF trong `data/OOP Tests/` |
| `tools/build_oop_bank.js` | — | Script tái tạo, kiểm tra đủ 60 câu |

---

## 9. THIẾT KẾ HƯỚNG ĐỐI TƯỢNG (OOP) – TÓM TẮT

Dự án đã áp dụng phân tầng cơ bản (Model – DAO – Service – Web). Để đạt chuẩn BTL OOP, có thể mở rộng thêm:

- **Kế thừa:** `Person → User → Admin/Student`; `Question → MultipleChoiceQuestion / TrueFalseQuestion`.
- **Đóng gói:** Trường nhạy cảm (`passwordHash`, `score`, `status`) để `private`, truy xuất qua getter/setter có validation.
- **Đa hình:** `Question.calculateScore()` triển khai khác nhau theo loại câu hỏi; `QuestionImporter` hỗ trợ TXT và JSON.
- **Trừu tượng:** Interface `QuestionDao`, `ExamGenerationStrategy`, `PasswordEncoder`.
- **Design Pattern:** DAO, Strategy, Factory, Singleton, Observer, Command.

Tài liệu chi tiết xem tại `sample-architecture-structure.md` trong cùng thư mục.

---

## 10. FILE THAM KHẢO LIÊN QUAN

| File | Nội dung |
|------|----------|
| `README.md` | Hướng dẫn người dùng & chạy dự án (file này tóm tắt lại) |
| `plan.md` | Đặc tả và kiến trúc chi tiết |
| `txt_format.md` | Quy chuẩn TXT/JSON và bảng mã lỗi nhập câu hỏi |
| `sample-architecture-structure.md` | Đề xuất thiết kế OOP cho BTL |
| `pom.xml` | Cấu hình Maven & dependency |
