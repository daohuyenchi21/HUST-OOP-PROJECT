# Kiến trúc và đặc tả SmartExam

Tài liệu mô tả **hệ thống hiện tại**: kiến trúc, mô hình dữ liệu và các quy tắc nghiệp vụ đã chốt.
Cách dùng xem [`../guides/`](../guides/); API xem [`../reference/api.md`](../reference/api.md);
tiến độ và việc còn lại xem [`../project-status.md`](../project-status.md).

## Mục lục

1. [Công nghệ và ràng buộc](#1-công-nghệ-và-ràng-buộc)
2. [Kiến trúc phân lớp](#2-kiến-trúc-phân-lớp)
3. [Phân quyền](#3-phân-quyền)
4. [Mô hình miền](#4-mô-hình-miền)
5. [Cơ sở dữ liệu](#5-cơ-sở-dữ-liệu)
6. [Quy tắc nghiệp vụ](#6-quy-tắc-nghiệp-vụ)
7. [Quyết định thiết kế](#7-quyết-định-thiết-kế)
8. [Cấu trúc mã nguồn](#8-cấu-trúc-mã-nguồn)
9. [Kiểm thử](#9-kiểm-thử)

## 1. Công nghệ và ràng buộc

| Mục | Chi tiết |
|---|---|
| Ngôn ngữ | Java 17 (backend); HTML/CSS/JavaScript thuần (frontend, không framework) |
| Backend | `com.sun.net.httpserver.HttpServer` (không Spring), Gson, JDBC + HikariCP |
| CSDL | SQLite (chạy trên máy, mặc định) hoặc **Postgres/Neon** khi có `DATABASE_URL` |
| Build | Maven 3.9+ (`pom.xml`, `exec-maven-plugin`) |
| Kiểm thử | JUnit 5; Postgres nhúng (zonky) nên không cần tài khoản Neon |
| Triển khai | `Dockerfile` → Render Web Service Free; dữ liệu ở Neon (Singapore) |

Ràng buộc đã chốt từ đầu: Java thuần, chi phí 0 đồng, không AI/OCR (chỉ nhập file chuẩn `.json`, hoặc `.txt` cũ),
frontend gọi JSON API của cùng server. Bản công khai: <https://hust-oop-project.onrender.com/>.

## 2. Kiến trúc phân lớp

```text
Browser (public/*.html + app.js, fetch JSON)
  → web      Server, Router, *Handler, SessionStore          (chỉ parse request, gọi service)
  → service  AuthService, QuestionService, ExamService, ExamGenerator, GradingService, ReviewService
  → dao      Database (hai dialect) + *Dao                    (chỉ truy cập dữ liệu)
  → SQLite smartexam.db  hoặc  Postgres/Neon (DATABASE_URL)
```

Production là **một** dịch vụ Java phục vụ cả API lẫn `public/` (cùng origin, không cần CORS).

Luồng dữ liệu câu hỏi:

```text
JSON (hoặc TXT cũ) → tools/check_bank → JsonExtractor/TxtExtractor + BankValidator
  → QuestionService (môn/topic, ID, chống trùng) → DB (PENDING) → Admin duyệt (APPROVED)
  → Admin tạo đề → Student làm bài → tutorial 4 nấc sau khi nộp
```

## 3. Phân quyền

| Chức năng | Admin | Student |
|---|:---:|:---:|
| Quản lý môn học, topic, tag | Có | Chỉ xem |
| Nhập, sửa, duyệt ngân hàng câu hỏi (kể cả độ khó) | Có | Không |
| Tạo và phát hành đề, xem trước đề | Có | Không |
| Xem danh sách đề đã phát hành | Có | Có |
| Thi, nộp bài, xem kết quả, làm lại tập "Cần làm lại" | Không | Có |
| Đánh dấu câu (lúc thi) | Không | Có |
| Tải và xóa tóm tắt lý thuyết (markdown) của chương; xem tóm tắt | Tải/xóa và xem | Chỉ xem |

- Đề do Admin tạo (`created_by` trỏ tới một Admin) được **phát hành ngay** và hiện cho mọi Student.
  `GET /api/exams` trả cùng danh sách, kèm trạng thái làm bài riêng của người đang đăng nhập.
- Chưa đăng nhập trả `401`, sai quyền trả `403`. Admin không nộp bài.
- Mọi trạng thái cá nhân khóa theo `user_id` lấy từ phiên, không bao giờ từ body hoặc URL của request.

## 4. Mô hình miền

```text
User {id, username, passwordHash, role} <|-- Student, Admin
Course 1─* Topic 1─* Question          Topic 1─* LearningMaterial

Question {id, topicId, qtype, content, difficulty 1–10, status PENDING/APPROVED,
          tags[], analysis?, hint?, reasoning?, solution?}
  + validateAnswer(), calculateScore()   (abstract)
  <|-- MultipleChoiceQuestion {options[4], correctIndex}          điểm 0/1
  <|-- TrueFalseQuestion {statements[4] {text, correctBool}}       điểm theo số ý đúng k: 4→1,0 · 3→0,5 · 2→0,25 · 1→0,1 · 0→0

Tag {name, type EXAM/SKILL} *─* Question          (lọc chương dùng topicId, không dùng tag)
Exam {title, examType MIDTERM/FINAL/MIXED, createdBy, timeLimitSec} 1─* ExamQuestion {order} ─> Question (BẢN SAO của đề, exam_id ≠ null)
Question bản sao: chép đầy đủ từ câu ngân hàng lúc tạo đề, nhớ nguồn (sourceQuestionId, có thể null nếu câu nguồn đã bị xóa)
Attempt {examId, studentId, status, startedAt, expiresAt, submittedAt, score, maxScore} 1─* Answer {questionId (bản sao), selected, score}
```

Mẫu thiết kế dùng trong mã: Strategy (`ExamGenerator`: Random/Topic/Balanced/Weakness), Factory (`ExtractorFactory`),
DAO, Service. Phân tích OOP chi tiết xem [`oop-design.md`](oop-design.md).

## 5. Cơ sở dữ liệu

Hai file schema: [`schema.sql`](../../src/main/resources/schema.sql) (SQLite) và
[`schema-postgres.sql`](../../src/main/resources/schema-postgres.sql) (Postgres: `AUTOINCREMENT` → `GENERATED ... AS IDENTITY`).
`INSERT OR IGNORE` được thay bằng `ON CONFLICT DO NOTHING` nên cùng mã chạy được cả hai.

| Bảng | Vai trò |
|---|---|
| `users`, `sessions` | Tài khoản (tên đăng nhập duy nhất theo `lower(username)`); phiên lưu băm SHA-256 của token, hạn 12 giờ |
| `courses`, `topics`, `materials` | Môn học (có `code`), chủ đề (kèm `summary`, tóm tắt lý thuyết markdown), nguồn nạp |
| `questions`, `options`, `tags`, `question_tags` | **Cả ngân hàng lẫn bản sao của đề.** Câu ngân hàng có `exam_id` null; bản sao có `exam_id` (khóa ngoại tới `exams`, `ON DELETE CASCADE`) và `source_question_id` (câu nguồn, `ON DELETE SET NULL`). `external_id` là ID trong file nhập, `content_hash` chống trùng, `source` ghi nguồn |
| `exams`, `exam_questions` | Đề đã phát hành, `exams.course_id` là môn của đề (một đề chỉ thuộc một môn); `exam_questions` trỏ vào **bản sao** của đề, kèm thứ tự câu |
| `attempts`, `answers` | Lượt thi (`kind` `EXAM`/`REVIEW`, `status` `IN_PROGRESS`/`SUBMITTED`/`EXPIRED`, `expires_at`, `max_score` là số câu lúc nộp) và câu trả lời (trỏ vào bản sao đã làm) |
| `user_question_state` | Tập "Cần làm lại": `(user_id, question_id, flagged, wrong_pending, updated_at)`, `question_id` là một bản sao trong một đề |

- Mọi truy vấn của **ngân hàng** (danh sách, đếm, tạo đề, dò trùng khi nhập, duyệt hàng loạt) thêm điều kiện `exam_id IS NULL`, nên bản sao không lẫn vào ngân hàng.
- `questions.difficulty` có ràng buộc `CHECK 1..10`. DB cũ (thang 1–3) được nới tự động khi khởi động:
  SQLite sửa `sqlite_master` kèm tăng `schema_version` (`user_version = 4`), Postgres thay constraint `questions_difficulty_check`.
- Câu trả lời MCQ lưu `"0".."3"`; TF lưu mảng JSON `"[1,0,1,0]"`.
- Chi tiết code truy cập database (pool, giao dịch, migration, DAO): [`neon-access.md`](neon-access.md).
- Postgres dùng pool HikariCP (~5 kết nối, chuỗi `-pooler`, `sslmode=require`) và đợi Neon thức dậy từ scale-to-zero (truy vấn đầu 0,5–2 giây).
  SQLite giữ một kết nối tuần tự hóa.
- Không có công cụ sao chép dữ liệu giữa hai loại DB: dựng DB mới, seed admin, nhập lại `data/banks/**/*.json` rồi duyệt.
- Dung lượng và cách theo dõi bản Neon: [`../operations/database.md`](../operations/database.md).

## 6. Quy tắc nghiệp vụ

### 6.1 Nhập câu hỏi

Đặc tả file và mã lỗi: [`../reference/question-format.md`](../reference/question-format.md). Điểm chính:
câu mới luôn `PENDING`, chỉ câu `APPROVED` được tạo đề; câu có `id` được cập nhật tại chỗ khi nhập lại,
câu không có `id` bị bỏ qua nếu trùng nội dung; một câu lỗi không làm mất các câu đúng trong cùng file.
Kiểm tra trước (`QuestionService.preview`, chạy đúng quy trình nhập nhưng không ghi DB) trả thêm `preview`: mỗi block là `NEW`/`UPDATE`/`SKIP`/`ERROR` kèm câu đã đọc, câu đang có (để so sánh trước/sau) và JSON gốc khi block không đọc được; tối đa 500 block mỗi file.

### 6.2 Chủ đề

- **OOP (`IT3100`):** mã topic theo slide `OOP23/Slide/Bai 01..12`: `OOP-01-TongQuan`, `OOP-02-JavaUML`, `OOP-03-TruuTuongDongGoi`, `OOP-04-KhoiTaoDT`,
`OOP-05-XayDungLop`, `OOP-06-KetTapKeThua`, `OOP-07-KyThuatKeThua`, `OOP-08-DaHinh`, `OOP-09-Generic`, `OOP-10-Exception`,
`OOP-11-JavaFX`, `OOP-12-ClassDiagram`. Tag mẫu: loại đề `midterm`/`final`, kỹ năng `ly-thuyet`/`code-tracing`/`code-writing`.
`examType` chỉ là nhãn gợi ý (giữa kỳ: chủ đề 01–07, cuối kỳ: 07–12); việc lọc chương dùng `topicIds`.
- **Mạng máy tính (`IT3080`):** 6 chủ đề theo thứ tự 6 slide trong `data/summaries/IT3080/`: `NET-01-TongQuan` (Chương 1),
`NET-02-TangVatLy` (Chương 2), `NET-03-TangLienKet` (Chương 3), `NET-04-TangMang` (Chương 4),
`NET-05-TangGiaoVan` (Chương 5), `NET-06-TangUngDung` (Chương 6). *(Lưu ý: ngân hàng JSON hiện có trong `data/banks/IT3080/` vẫn đang dùng mã cũ ngược chiều 02↔06, 03↔05.)*

### 6.3 Sinh đề

- Một đề chỉ lấy câu của **một môn** (`GenerationRequest.courseId`; thiếu thì suy ra từ chủ đề đã chọn hoặc môn duy nhất). `topicIds` trống là mọi chủ đề của môn; chủ đề không thuộc môn bị từ chối.
  `tags` là các tag mà câu phải có **đủ** (`QuestionDao.approvedCandidates` dùng `GROUP BY … HAVING COUNT(DISTINCT tag)`). `GET /api/exams/availability` (`QuestionService.availability`) cho trang Tạo đề biết số câu phù hợp và số câu theo từng chủ đề/tag.
- Mặc định 65% MCQ và 35% Đúng/Sai, tùy số câu đã duyệt đáp ứng bộ lọc.
- Bốn chiến lược: **RANDOM**; **TOPIC** (chia đều số câu cho các chủ đề đã chọn bằng cách xoay vòng, chênh tối đa 1 câu);
  **BALANCED** (`BlueprintExamSelector`: rải đều chủ đề, bám tỷ lệ dễ/vừa/khó 35/50/15); **WEAKNESS** (ưu tiên phần yếu của người dùng).
- Lọc khoảng độ khó `minDifficulty..maxDifficulty` (mặc định 1..10); không đủ câu thì báo `Ngân hàng chỉ có N câu phù hợp, cần M`.
  Thang và rubric: [`../reference/difficulty.md`](../reference/difficulty.md).
- Tên đề tùy chọn (`title`, tối đa 120 ký tự, cắt khoảng trắng hai đầu); để trống thì tự đặt, ví dụ "Ôn tập · 20 câu".
- **10 đề cuối kỳ OOP** tạo bằng `tools/make_exams` (cùng `BlueprintExamSelector`): mặc định 30 câu (20 MCQ + 10 TF) / 45 phút,
  ưu tiên câu ít được dùng nhất để giảm trùng giữa các đề. Trên Neon (87 câu IT3100): mỗi đề phủ 8–10 chủ đề, mỗi câu dùng 2–5 lần,
  hai đề trùng nhau trung bình 8,8 câu. Muốn các đề khác nhau hơn thì chỉnh trọng số trong `BlueprintExamSelector`.

### 6.4 Thi và làm lại tập

Chỉ còn hai kiểu làm bài (chế độ "ôn tập" chấm từng câu đã bỏ), cả hai đều là **lượt nộp có thống kê** (`attempts.kind`: `EXAM` hoặc `REVIEW`).

| | Thi (`EXAM`) | Làm lại tập (`REVIEW`) |
|---|---|---|
| Câu hỏi | Các câu của một đề | Các câu đang trong tập "Cần làm lại" của học viên |
| Giờ | `POST /api/attempts/start` tạo lượt `IN_PROGRESS`; server giữ `expires_at` | Không tính giờ |
| Trong lúc làm | Có nút đánh dấu; không có đáp án | Không có đáp án, giải thích hay đánh dấu |
| Nộp | `POST /api/attempts` | `POST /api/review/submit` |
| Sau khi nộp | Điểm và tutorial 4 nấc | Điểm, tutorial 4 nấc và **báo cáo ngắn** (§6.5) |
| Tập "Cần làm lại" | Câu sai vào tập; câu đúng **không** đổi gì | Câu đúng rời tập, câu sai ở lại |
| Lưu ở | `attempts.exam_id` = đề thi | `attempts.exam_id` = đề **chứa riêng** của học viên (`created_by` là học viên nên không bao giờ hiện ở danh sách đề) |

- Thi: bắt đầu lại khi lượt cũ còn hạn thì **tiếp tục lượt cũ**; nộp trễ quá 30 giây → `409`, lượt `EXPIRED`; nộp khi chưa `start` → `400`.
- Bảng đề của học viên có cột **Điểm** (`score`/`maxScore` của lượt thi `EXAM` nộp gần nhất).
- `GET /api/exams/:id` không trả đáp án; đáp án và lời giải chỉ trả sau khi nộp.

### 6.5 Tập "Câu hỏi cần làm lại"

- Tập tách **theo môn** (môn của câu qua `topics.course_id`): `GET /api/review-set?courseId=` và `POST /api/review/submit` nhận `courseId`; một lần làm lại chỉ gồm câu của một môn, được lưu trong đề chứa ẩn của (học viên, môn) (`ExamDao.reviewContainer(userId, courseId)`, có `exams.course_id`). Lượt làm lại cũ nằm trong đề chứa chưa có môn vẫn được tính theo môn của câu đầu tiên; "lần làm lại trước" và `remaining` chỉ tính trong cùng môn.
- Một dòng `user_question_state` là một câu trong tập. `flagged`: học viên tự đánh dấu **lúc thi** (bật/tắt). `wrong_pending`: tự động bật khi làm sai trong một lần **thi**.
  Câu thuộc tập khi `flagged OR wrong_pending`; bỏ đánh dấu một câu không còn sai thì dòng bị xóa.
- **Đúng** = điểm đầy đủ 1,0 (TF đúng 3/4 = 0,5 vẫn là sai). Bỏ trống hoặc hết giờ = sai.
- **Làm lại tập** (s0 là tập hiện tại, s1 là tập tạm sau khi nộp, ban đầu s1 = s0): câu đúng bị loại khỏi s1, câu sai giữ nguyên (không câu nào bị thêm); sau khi nộp s0 = s1.
  Lượt nộp gồm đúng các câu đã gửi lên; câu được thêm vào tập trong lúc đang làm không bị đụng tới. Nộp câu không còn trong tập hoặc nộp rỗng → `400`.
- Mục trong tập trỏ vào **bản sao** trong một đề, nên cùng một câu ngân hàng có thể xuất hiện nhiều lần (mỗi đề một lần, kèm tên đề); làm đúng ở bản sao nào chỉ loại mục của bản sao đó.
- Xóa đề hoặc xóa bản sao thì mục tương ứng rời tập (khóa ngoại cascade), kể cả các câu trả lời của những lần làm lại liên quan; lượt làm lại nào hết câu trả lời cũng bị xóa. Sửa hay xóa câu ngân hàng không ảnh hưởng tập.
- **Báo cáo ngắn** của một lần làm lại (`report` trong `GET /api/attempts/:id` và kết quả nộp): `correct`/`total`/`percent`, `remaining` (số câu còn trong tập), `previous` (lần làm lại trước, nếu có),
  `byTopic` (sai/tổng theo chủ đề, kèm `hasSummary` để gợi ý ôn lý thuyết) và `wrongItems` (câu còn sai: đề rút gọn, tên đề, độ khó, `timesWrong` = số lần đã sai tính cả các bản sao cùng câu nguồn).

### 6.6 Tutorial 4 nấc sau khi nộp

Dữ liệu: `questions.analysis/hint/reasoning/solution` và `options.explanation`. Chỉ `solution` bắt buộc.
Trang kết quả che cả bốn thẻ; người học mở tuần tự **Phân tích → Hint → Suy nghĩ (kèm giải thích từng ý) → Lời giải**.

### 6.7 Tóm tắt lý thuyết theo chương

`topics.summary` lưu nội dung markdown (tối đa 200.000 ký tự) do Admin tải lên từ file `.md`; chỉ cột có/không (`hasSummary`) đi kèm danh sách chủ đề, nội dung lấy riêng qua
`GET /api/topics/:id/summary`. Trình duyệt tự dựng bản xem trước: bộ hiển thị markdown trong `app.js` thoát mọi HTML (không chèn thẻ thô), chỉ cho liên kết `http(s)`/nội bộ.

### 6.8 Tiến độ theo môn (Tổng quan của học viên)

`ProgressService` (qua `GET /api/progress/:studentId[/courses/:courseId]`) tính theo **môn → chủ đề → tag**:

- **Thành thạo** = điểm trung bình của **lần trả lời gần nhất** của từng câu đã gặp, gồm cả lượt thi và lượt làm lại. Các bản sao của một câu nguồn trong nhiều đề tính là **một câu** (khóa là `COALESCE(source_question_id, id)`).
- **Độ phủ** = số câu đã gặp / số câu đã duyệt của ngân hàng. Chủ đề hoặc tag chỉ được xếp "yếu nhất" khi đã gặp ít nhất 3 câu.
- Lượt thi tính vào môn theo `exams.course_id`; lượt làm lại nằm trong đề ẩn nên tính theo môn của câu đầu tiên trong lượt. Tập "cần làm lại" tách theo môn (mục 6.5).
- Trang Tổng quan của Admin giữ giao diện cũ (`GET /api/stats/:studentId`).

### 6.9 Phiên đăng nhập và mật khẩu

- Tên đăng nhập chuẩn hóa chữ thường; đăng ký trùng (kể cả đồng thời) trả `400`.
- Phiên lưu DB, hạn 12 giờ, nên restart hoặc Render ngủ/thức không bắt đăng nhập lại; không lưu token thô.
- Với Postgres, app **từ chối khởi động** nếu `SMARTEXAM_ADMIN_PASSWORD` thiếu, ngắn hơn 8 ký tự hoặc là `admin123`.

## 7. Quyết định thiết kế

| Quyết định | Lý do |
|---|---|
| Phiên đăng nhập lưu bảng `sessions`, không lưu RAM | Render Free ngủ/restart sẽ làm mất phiên trong RAM |
| Server giữ hạn giờ thi (`attempts.expires_at`) | Giờ ở trình duyệt có thể bị sửa; trước đây `started_at == submitted_at` |
| Java server phục vụ luôn frontend, không tách sang GitHub Pages | Tách ra thì cookie thành cross-site (`SameSite=None` + CORS), nhiều trình duyệt chặn |
| Bắt buộc đặt mật khẩu admin cho Postgres | Bản công khai không được để `admin123` |
| `data/materials/` chỉ là bản sao tham khảo | Đĩa Render Free là tạm; câu hỏi đã nằm trong DB ngay khi nhập |
| Handler chỉ parse JSON và gọi Service | Không viết SQL hay nghiệp vụ trong handler |
| Mỗi câu nhập có `id` ổn định | Cho phép nhập lại để sửa nội dung/độ khó mà không tạo bản trùng |
| **Đề giữ bản sao câu hỏi, không trỏ vào ngân hàng** | Sửa/xóa/nhập lại ngân hàng (kể cả câu về `PENDING`) không làm đổi đề đã phát hành, kết quả cũ hay tập "Cần làm lại"; xóa câu ngân hàng không còn bị khóa ngoại chặn |
| Kết quả của lượt đã nộp dựng từ chính các `answers` của lượt đó, điểm tối đa lưu ở `attempts.max_score` | Sửa hoặc xóa câu trong đề về sau không đổi kết quả cũ |
| Sửa bản sao đã có người làm: chép bản cũ thành hàng lịch sử, chuyển `answers` sang đó, rồi sửa tại chỗ bản hiện hành (id không đổi) | Kết quả cũ giữ nguyên; bài đang làm dở, `exam_questions` và tập "cần làm lại" vẫn trỏ đúng id; chỉ tốn thêm một hàng khi thật sự có sửa |
| Xóa đề xóa luôn lượt làm (`attempts`) trong cùng transaction | Khóa ngoại `attempts.exam_id` và `answers.question_id` không cascade, nên phải xóa tường minh; người dùng được cảnh báo số liệu sẽ mất trước khi xóa |
| SQLite dùng một kết nối tuần tự hóa | Tránh khóa file khi nhiều request |

Ý tưởng ban đầu: bản thu gọn của Moodle (ôn tập từ tài liệu có sẵn → sinh đề cá nhân hóa) cho nội dung OOP HUST.

## 8. Cấu trúc mã nguồn

```text
src/main/java/com/smartexam/
  Main.java        Điểm vào: đọc biến môi trường, chọn SQLite/Postgres
  model/           User (abstract) → Admin, Student; Question (abstract) → MultipleChoiceQuestion, TrueFalseQuestion;
                   Course, Topic, Tag, Exam, ExamQuestion, Attempt, Answer...
  dao/             Database (hai dialect), UserDao, CourseDao, TopicDao, QuestionDao, TagDao, ExamDao, AttemptDao, SessionDao, ReviewDao...
  service/         AuthService, QuestionService, ExtractorFactory + JsonExtractor/TxtExtractor, BankValidator,
                   ExamService, ExamGenerator (4 strategy), BlueprintExamSelector, GradingService, ReviewService, RecommendationService
  web/             Server, Router, SessionStore, các *Handler
  util/            JsonUtil, Password (SHA-256 + salt), Validator
  tools/           MakeExams (nhập ngân hàng + tạo đề hàng loạt), CheckBank (kiểm tra, không ghi DB)
src/main/resources/ schema.sql, schema-postgres.sql
src/test/           Unit, đầu-cuối, hai người dùng, Postgres nhúng, bộ test "vàng" của giao thức nhập
public/             9 màn hình web: index, dashboard, courses, bank, exams, exam-new, exam-manage, exam-take, result
data/banks/         Ngân hàng câu hỏi JSON theo môn (IT3100-oop, IT3080)
data/summaries/     Tóm tắt lý thuyết markdown theo chương (nạp bằng tools/import_summaries)
data/samples/       Dữ liệu mẫu cũ; tools/build_oop_bank.js tái tạo bộ 60 câu
tools/              run.cmd, load_env.cmd, make_exams.cmd/.sh, check_bank.cmd/.sh, import_summaries.cmd/.sh
```

## 9. Kiểm thử

`mvn test` chạy 88 test trên SQLite và Postgres nhúng:

- Bộ test "vàng" của giao thức nhập (`src/test/resources/bank/`: mỗi file mẫu có kết quả mong đợi trong `bank_tests.json`).
- Luồng đầu-cuối và bộ chọn đề (`BlueprintExamSelector`).
- Hai người dùng ở tầng service và HTTP (`MultiUserFlowTest`, `MultiUserHttpTest`): điểm và lượt làm tách biệt, đánh dấu/làm sai của người này
  không đổi tập của người kia, đọc dữ liệu người khác trả `403`, hết giờ trả `409`, tên trùng khác hoa/thường bị từ chối, phiên còn nguyên sau khi tạo lại `SessionStore`.
- `ExamCopyTest` (SQLite và Postgres nhúng): đề chứa bản sao đủ nội dung/phương án/tag, ngân hàng không lẫn bản sao, sửa/xóa ngân hàng không đổi đề, kết quả cũ dựng từ câu trả lời, tạo lại đề không để bản sao mồ côi, chuyển dữ liệu cũ (kể cả DB chưa có cột mới) và chạy lại không đổi gì.
- `ExamAdminTest` (SQLite và Postgres nhúng): sửa bản sao (tại chỗ và có giữ lịch sử), gỡ/thêm câu, đồng bộ từ ngân hàng, xóa đề cùng lượt làm; kết quả cũ không đổi.
- `ReviewRunTest` (SQLite và Postgres nhúng): làm lại tập (đúng rời tập, sai/bỏ trống ở lại), báo cáo, so với lần trước, xóa đề kéo theo câu trả lời làm lại, không tạo lại được đề đã có người làm lại; `MultiUserFlowTest`/`MultiUserHttpTest` cũng kiểm tra quy tắc thi/làm lại và tóm tắt lý thuyết.
- `ProgressServiceTest` (SQLite và Postgres nhúng): thành thạo theo lần trả lời gần nhất, bản sao cùng câu tính một lần, tag, ngưỡng 3 câu cho "yếu nhất", tách theo môn, môn của đề và `ExamCourseBackfill`.
- `ExamCourseFilterTest` (SQLite và Postgres nhúng): tạo đề theo môn (không lẫn môn, từ chối chủ đề khác môn, chủ đề trống là cả môn), tag phải có đủ, và thống kê `availability` theo chủ đề/tag/độ khó.
- `ImportPreviewTest`: kiểm tra trước trả từng câu với trạng thái đúng (mới, cập nhật kèm câu cũ, bỏ qua, lỗi kèm JSON gốc), không ghi DB, giới hạn 500 block.
- `ImportSummariesTest`: nạp tóm tắt theo tên chủ đề, `--check` không ghi, báo tên chủ đề lạ và file quá dài.
- `DifficultyAndTopicGenerationTest`: chia đều theo chủ đề, tỷ lệ MCQ/TF, lọc độ khó trên cả bốn chiến lược, từ chối khoảng sai hoặc không đủ câu,
  tên đề, duyệt hàng loạt, migration DB cũ trên cả SQLite và Postgres nhúng.
