# SmartExam – Plan chi tiết (bản chốt mới nhất)

> **Trạng thái (2026-12-04):** đã triển khai tại <https://hust-oop-project.onrender.com/> (Render + Neon Postgres, Singapore).
> Mục 1–11 là đặc tả gốc (giai đoạn 1); các phần đã thay đổi ở giai đoạn 2 được đánh dấu *(cập nhật)* và mô tả đầy đủ ở
> **mục 12** (Neon, chế độ ôn tập/thi, tập "cần làm lại", 10 đề), **mục 13** (độ khó 1–10, tạo đề nâng cao) và
> **mục 14** (tiến độ và việc còn lại).

> Nguồn ý tưởng: `moodle/moodle` README – Open Source Learning Platform, tạo môi trường học cá nhân hóa trên 1 hệ thống robust, secure, integrated cho educator / admin / learner.
> SmartExam là bản thu gọn: ôn tập từ tài liệu sẵn có -> sinh đề cá nhân hóa, nội dung OOP HUST để ôn giữa kì / cuối kì.

## 1. Ràng buộc đã chốt

1. **Java thuần:** không Spring Boot. JDK 17+ + `com.sun.net.httpserver.HttpServer` built-in.
2. **DB:** SQLite file `smartexam.db` cho dev/test; production dùng Postgres (Neon) – xem mục 12.
3. **Thời gian:** 5-6 tuần, demo `http://localhost:8080`. *(cập nhật)* Bản công khai: Render Free + Neon (mục 12, 14).
4. **AI/OCR:** không làm. Chỉ feed file chuẩn `.json` (khuyến nghị) hoặc `.txt` cũ (MCQ 4 đáp án + TF cụm 4 ý a-d).
5. **App:** website, frontend HTML/CSS/JS thuần gọi JSON API Java.

Lib ngoài tối thiểu: `sqlite-jdbc-3.x.jar`, `gson-2.x.jar`. Build Maven. Chi phí **0 VNĐ**.
*(cập nhật)* Giai đoạn 2 thêm `postgresql` (JDBC), `HikariCP`, `slf4j-simple`; test dùng `zonky embedded-postgres`.

## 2. Kiến trúc tổng thể

```text
Browser (public/*.html + app.js, fetch JSON)
  -> Web (Server.java:8080, Router.java, *Handler.java, SessionStore.java)
  -> Service (AuthService, CourseService, QuestionService, ExamGenerator, GradingService, RecommendationService)
  -> DAO (Database.java + *Dao.java via JDBC)
  -> SQLite smartexam.db (local) hoặc Postgres/Neon (DATABASE_URL) + data/materials/*.{txt,json} (Admin copy file vào project)
```

*(cập nhật)* Production: một dịch vụ Java trên Render (Docker) phục vụ cả API lẫn `public/`, kết nối Neon qua `DATABASE_URL`.

Luồng dữ liệu: `JSON (soạn tay, khuyến nghị) hoặc TXT cũ -> tools/check_bank (kiểm tra cả thư mục) -> JsonExtractor/TxtExtractor + BankValidator (Java) -> QuestionService (môn/topic, ID, chống trùng) -> DB questions/options -> Admin duyệt -> Admin tạo đề -> Student làm bài -> tutorial sau nộp`.

### Phân quyền đã chốt

- **Admin:** quản lý danh mục và ngân hàng câu hỏi, duyệt câu, tạo/phát hành đề,
  xem trước đề. Admin không nộp bài thi.
- **Student:** xem môn học, dashboard và toàn bộ đề do Admin phát hành; làm lại đề,
  nộp bài và xem kết quả cá nhân. Student không được xem ngân hàng hay tạo đề.
- Mọi đề có `created_by` trỏ tới một Admin mới được coi là đề đã phát hành.
  `GET /api/exams` trả cùng danh sách đề phát hành nhưng gắn trạng thái làm bài
  riêng của người đang đăng nhập.

## 3. Cấu trúc thư mục (thực tế)

```text
PROJECT/
├── docs/ (plan.md = file này, README.md, PROJECT_SUMMARY.md, deploy.md, difficulty.md + difficulty_ratings.csv,
│   txt_format.md [spec JSON v2, định dạng khuyến nghị; TXT v2 cũ tương thích ngược xem §6.2], sample-architecture-structure.md)
├── README.md (tổng quan + triển khai), Dockerfile, neon.env (cục bộ, .gitignore)
├── pom.xml
├── src/main/resources/schema.sql (SQLite), schema-postgres.sql  (cập nhật)
├── data/banks/ (IT3100-oop, IT3080: ngân hàng JSON theo môn)  (cập nhật)
├── tools/check_bank.sh, check_bank.cmd (gọi com.smartexam.tools.CheckBank: kiểm tra + xuất JSON)
├── tools/make_exams.cmd/.sh (com.smartexam.tools.MakeExams: nhập ngân hàng + tạo đề hàng loạt), run.cmd, load_env.cmd  (cập nhật)
├── data/materials/ (file TXT/JSON do Admin bỏ vào project)
├── data/samples/sample_mixed.txt (1 MCQ + 1 TF mẫu), sample_code.txt (câu có khối code)
├── data/samples/oop_midterm_20.json (bộ chuẩn hóa ban đầu)
├── data/samples/oop_source_bank_60.json (60 câu từ nguồn OOP Tests)
├── tools/build_oop_bank.js (tái tạo/kiểm tra bộ 60 câu)
├── smartexam.db (tạo tự động)
├── src/main/java/com/smartexam/
│   ├── Main.java
│   ├── model/ (User abstract, Student, Admin, Course, Topic, LearningMaterial,
│   │   Question abstract [qtype MCQ/TF], MultipleChoiceQuestion, TrueFalseQuestion,
│   │   Tag [EXAM/SKILL], StudentProfile, Exam [MIDTERM/FINAL/MIXED],
│   │   ExamQuestion, Attempt, Answer, LearningProgress)
│   ├── dao/ (Database [SQLite + Postgres], GenericDao, UserDao, CourseDao, TopicDao, MaterialDao,
│   │   QuestionDao, TagDao, ExamDao, AttemptDao, SessionDao, ReviewDao)
│   ├── service/ (AuthService, CourseService, DocumentExtractor interface,
│   │   ExtractorFactory, TxtExtractor, JsonExtractor, QuestionService,
│   │   ExamGenerator Strategy [Random/Topic/Balanced/Weakness], BlueprintExamSelector, GradingService,
│   │   ReviewService, RecommendationService)
│   ├── web/ (Server, Router, SessionStore, AuthHandler, CourseHandler,
│   │   MaterialHandler, QuestionHandler, TagHandler, ExamHandler, StatsHandler)
│   └── util/ (JsonUtil, Password SHA-256+salt, Validator)
└── public/ (index, dashboard, courses, bank, exams, exam-new, exam-take, result)
```

## 4. Mô hình OOP chi tiết

```text
User {id, username, passwordHash, role} <|-- Student
                                     <|-- Admin
Course {id, name} 1-* Topic {id, courseId, name, order_index}
Topic 1-* LearningMaterial {id, topicId, title, filePath}
Topic 1-* Question

Question {id, topicId, qtype, content, difficulty 1-10 (cập nhật; trước đây 1-3), status PENDING/APPROVED,
  tags[], analysis?, hint?, reasoning?, solution?}
  + boolean validateAnswer(AnswerInput a) {abstract}
  + double calculateScore(AnswerInput a) {abstract}
  <|-- MultipleChoiceQuestion {options[4], correctIndex} (input int 0-3, score 0/1)
  <|-- TrueFalseQuestion {statements[4] {text, correctBool}} (input boolean[4],
       score k=4:1.0, k=3:0.5, k=2:0.25, k=1:0.1, k=0:0)

Tag {id, name, type EXAM/SKILL} *-* Question (question_tags).
Lọc chương dùng topicId, không dùng tag CHAPTER.
Exam {id, title, examType MIDTERM/FINAL/MIXED, createdBy(Admin), timeLimitSec, createdAt}
Exam 1-* ExamQuestion {examId, questionId, order}
Attempt {id, examId, studentId, startedAt, submittedAt, score}
Attempt 1-* Answer {attemptId, questionId, selected TEXT, score}
```

Pattern báo cáo: Strategy (`ExamGenerator`), Factory (`ExtractorFactory`), DAO
(`UserDao`, `QuestionDao`, `ExamDao`...).

## 5. Thiết kế DB (SQLite, cú pháp đã fix)

```sql
CREATE TABLE users(id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE NOT NULL, password_hash TEXT NOT NULL, role TEXT NOT NULL);
CREATE TABLE courses(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, code TEXT);  -- code: mã môn cho #COURSE
CREATE TABLE topics(id INTEGER PRIMARY KEY AUTOINCREMENT, course_id INTEGER NOT NULL REFERENCES courses(id), name TEXT NOT NULL, order_index INTEGER NOT NULL DEFAULT 0, UNIQUE(course_id, name));
CREATE TABLE materials(id INTEGER PRIMARY KEY AUTOINCREMENT, topic_id INTEGER NOT NULL REFERENCES topics(id), title TEXT NOT NULL, file_path TEXT NOT NULL);
CREATE TABLE questions(id INTEGER PRIMARY KEY AUTOINCREMENT, topic_id INTEGER NOT NULL REFERENCES topics(id), qtype TEXT NOT NULL, content TEXT NOT NULL, difficulty INTEGER NOT NULL DEFAULT 1, status TEXT NOT NULL DEFAULT 'PENDING', analysis TEXT, hint TEXT, reasoning TEXT, solution TEXT, external_id TEXT, source TEXT, content_hash TEXT);  -- external_id: ID trong file nhập; content_hash: chống trùng
CREATE TABLE options(id INTEGER PRIMARY KEY AUTOINCREMENT, question_id INTEGER NOT NULL REFERENCES questions(id), idx INTEGER NOT NULL, text TEXT NOT NULL, is_correct INTEGER NOT NULL, explanation TEXT);
CREATE TABLE tags(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT UNIQUE NOT NULL, type TEXT NOT NULL);
CREATE TABLE question_tags(question_id INTEGER NOT NULL REFERENCES questions(id), tag_id INTEGER NOT NULL REFERENCES tags(id), PRIMARY KEY(question_id, tag_id));
CREATE TABLE exams(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, exam_type TEXT NOT NULL, time_limit_sec INTEGER NOT NULL, created_by INTEGER NOT NULL REFERENCES users(id), created_at TEXT NOT NULL);
CREATE TABLE exam_questions(exam_id INTEGER NOT NULL REFERENCES exams(id), question_id INTEGER NOT NULL REFERENCES questions(id), q_order INTEGER NOT NULL, PRIMARY KEY(exam_id, question_id));
CREATE TABLE attempts(id INTEGER PRIMARY KEY AUTOINCREMENT, exam_id INTEGER NOT NULL REFERENCES exams(id), student_id INTEGER NOT NULL REFERENCES users(id), score REAL NOT NULL DEFAULT 0, started_at TEXT NOT NULL, submitted_at TEXT);
CREATE TABLE answers(id INTEGER PRIMARY KEY AUTOINCREMENT, attempt_id INTEGER NOT NULL REFERENCES attempts(id), question_id INTEGER NOT NULL REFERENCES questions(id), selected TEXT NOT NULL, score REAL NOT NULL DEFAULT 0);
-- MCQ: selected "0".."3", score 0/1. TF: selected JSON "[1,0,1,0]", score 0/0.1/0.25/0.5/1.0
```

`mastery = SUM(answer.score)/SUM(max_score)` theo topic/tag (MCQ max 1, TF max 1.0).

### Chính sách lưu trữ

- Dữ liệu bền vững (users, danh mục, questions, exams, attempts, answers) nằm ở SQLite `smartexam.db` khi chạy local
  và ở **Postgres/Neon** khi có `DATABASE_URL` *(cập nhật)*.
- File Admin upload được sao chép vào `data/materials/`; DB lưu metadata và dữ
  liệu câu hỏi đã chuẩn hóa.
- *(cập nhật)* Session cookie ánh xạ tới bảng `sessions` trong DB (lưu băm SHA-256 của token), TTL 12 giờ; restart
  server hoặc Render ngủ/thức không bắt đăng nhập lại.
- *(cập nhật)* Hạn giờ làm bài do server giữ (`attempts.expires_at`); điểm và câu trả lời chỉ được ghi DB khi nộp bài.
  Chế độ ôn tập chấm từng câu và không tạo lượt làm.
- Backup local: dừng server, sao chép `smartexam.db` và `data/materials/`.

### 5.1 Thay đổi schema ở giai đoạn 2 *(cập nhật)*

| Thay đổi | Mục đích |
|---|---|
| Bảng `sessions(token_hash, user_id, expires_at)` | phiên đăng nhập bền vững |
| Chỉ mục duy nhất `lower(username)` | tên đăng nhập không phân biệt hoa/thường |
| `attempts.status`, `attempts.expires_at` | lượt thi do server giữ giờ (`IN_PROGRESS`/`SUBMITTED`/`EXPIRED`) |
| Bảng `user_question_state(user_id, question_id, flagged, wrong_pending, updated_at)` | tập "Câu hỏi cần làm lại" |
| `questions.difficulty` CHECK 1..10 | thang độ khó mới (mục 13) |

Schema có hai file: `schema.sql` (SQLite) và `schema-postgres.sql`. DB cũ được nâng cấp tự động khi khởi động
(`Database.migrate()` cho SQLite; Postgres chỉ cần nới ràng buộc độ khó).

## 6. Quy chuẩn file đầu vào (JSON khuyến nghị, TXT tương thích ngược -> DB)

### 6.1 JSON v2 (chuẩn khuyến nghị; spec đầy đủ và bảng mã lỗi ở `txt_format.md`; thêm `course`, `id`,
`source`, file JSON v1 vẫn đọc được)

```json
{
  "topic": "OOP-03-TruuTuongDongGoi",
  "tags": ["midterm", "ly-thuyet"],
  "questions": [
    {"type": "MCQ", "content": "...", "difficulty": 1, "tags": ["midterm", "code-tracing"],
     "options": ["...", "...", "...", "..."], "answer": 0,
     "hint": "...", "solution": "..."},
    {"type": "TF", "content": "...", "difficulty": 2, "tags": ["midterm"],
     "statements": [{"text": "...", "answer": true}, {"text": "...", "answer": false},
                    {"text": "...", "answer": true}, {"text": "...", "answer": false}],
     "hint": "...", "solution": "..."}
  ]
}
```

Validate chung với TXT (`BankValidator`): MCQ `options==4, answer 0-3`; TF `statements==4`; không trùng lựa chọn; giới hạn độ dài; tags tự tạo nếu chưa có (kèm cảnh báo `NEW_TAG`). Import xong `PENDING`, Admin duyệt `APPROVED` mới public.

### 6.2 TXT v2 (tương thích ngược — `TxtExtractor` vẫn đọc được, không còn spec riêng ở `txt_format.md`)

- `#COURSE` chọn môn (bỏ qua nếu hệ thống chỉ có một môn); `#TOPIC` bắt buộc trước block đầu, khớp mã §6.3
  và chỉ duy nhất trong một môn.
- `#TAGS` file + `TAGS:` block **merge union**, lower-case.
- Block kết thúc `---`. Header `[MCQ|D:1|ID:khóa-ổn-định]` / `[TF|D:2]`.
- MCQ: `Q/A/B/C/D/ANS(A-D)`. TF: `Q/a/b/c/d/ANS(D S D S)`. `SOLUTION` bắt buộc.
- Optional: `HINT/ANALYSIS/REASONING/EXPLAIN_A..D/SRC`. Dòng tiếp nối giữ xuống dòng; code đặt trong khối ```` ``` ````.
- Đọc chặt: dòng lạ, key lạ, chỉ thị lạ, tham số header lạ đều báo lỗi có số dòng và mã lỗi.
- Sai 1 block bỏ block đó, giữ block đúng + `errors[]` (mỗi lỗi có `block`, `line`, `code`, `reason`) và `warnings[]`.
- `ID` cho phép nhập lại an toàn (cập nhật tại chỗ); câu không có `ID` bị bỏ qua nếu trùng nội dung.

Ví dụ (khớp `data/samples/sample_mixed.txt`):

```text
#SCHEMA: 2
#COURSE: IT3100
#TOPIC: OOP-03-TruuTuongDongGoi
#TAGS: midterm, ly-thuyet
[MCQ|D:1|ID:sample-mcq-dong-goi]
TAGS: midterm, code-tracing
Q: Tính đóng gói là gì?
A. Che giấu dữ liệu bên trong đối tượng
B. Kế thừa từ lớp cha
C. Đa hình lúc runtime
D. Trừu tượng hóa giao diện
ANS: A
HINT: Nhớ 4 tính chất OOP.
SOLUTION: A đúng vì đóng gói là che giấu dữ liệu. B/C/D là tính chất khác.
---
#TOPIC: OOP-06-KetTapKeThua
[TF|D:2]
Q: Cho lớp Dog extends Animal, xét các nhận định:
a. Dog kế thừa thuộc tính của Animal
b. Java cho phép Dog extends 2 lớp
c. Có thể override phương thức của Animal
d. Mọi Animal đều là Dog
ANS: D S D S
HINT: Java đơn kế thừa lớp.
SOLUTION: a-Đúng, b-Sai, c-Đúng, d-Sai.
---
```

Kiểm tra / convert: `tools/check_bank.sh data/samples` và `tools/check_bank.sh --to-json out.json file.txt` (dùng đúng bộ đọc của ứng dụng, không còn script Python riêng).

### 6.3 Nội dung HUST (theo `OOP23/Slide/Bai 01..12`)

Course duy nhất: `IT3100 – OOP (HUST)`.

| Mã topic | Slide gốc | Gợi ý |
|---|---|---|
| OOP-01-TongQuan | Bai 01 - Tong quan OOP | midterm |
| OOP-02-JavaUML | Bai 02 - Co ban Java va UML | midterm |
| OOP-03-TruuTuongDongGoi | Bai 03 - Truu tuong hoa va Dong goi | midterm |
| OOP-04-KhoiTaoDT | Bai 04 - Khoi tao va su dung doi tuong | midterm |
| OOP-05-XayDungLop | Bai 05 - Ky thuat xay dung lop | midterm |
| OOP-06-KetTapKeThua | Bai 06 - Ket tap va ke thua | midterm |
| OOP-07-KyThuatKeThua | Bai 07 - Mot so ky thuat trong ke thua | midterm/final |
| OOP-08-DaHinh | Bai 08 - Da hinh | final |
| OOP-09-Generic | Bai 09 - Lap trinh tong quat | final |
| OOP-10-Exception | Bai 10 - Ngoai le | final |
| OOP-11-JavaFX | Bai 11 - JavaFX | final |
| OOP-12-ClassDiagram | Bai 12 - Bieu do lop | final |

Tags seed: EXAM `midterm/final`, SKILL `ly-thuyet/code-tracing/code-writing`.
Sinh đề **chỉ lọc chương liên quan** (topicIds + tags người tạo chọn). `examType` chỉ là nhãn + gợi ý (midterm 01-07, final 07-12). Tỉ lệ mặc định 65% MCQ + 35% TF.

### 6.4 Tutorial 4 nấc sau khi nộp

DB: `questions(analysis,hint,reasoning,solution)` + `options.explanation`.
MVP bắt buộc `solution`, 3 nấc còn lại optional.
`GET exam` không trả giải thích; `POST attempts` mới trả. `result.html` ban đầu
che nội dung của cả bốn card. Người học phải click tuần tự từ trái sang phải để
mở khóa `Phân tích -> Hint -> Suy nghĩ + giải thích từng ý -> Lời giải`.
`topics.order_index` gợi ý chương yếu tiếp theo.

## 7. Build và chạy

Yêu cầu JDK 17+ và Maven 3.9+. Tại thư mục `PROJECT`:

```bash
mvn clean test
mvn package
mvn exec:java
```

Ứng dụng mặc định chạy tại `http://localhost:8080` và tạo
`smartexam.db`. Có `DATABASE_URL` thì dùng Postgres/Neon (xem mục 12 và `deploy.md`). Có thể cấu hình bằng:

```bash
SMARTEXAM_PORT=9090 SMARTEXAM_DB=data/demo.db mvn exec:java
```

Admin mặc định là `admin/admin123` (chỉ với SQLite local). Mật khẩu seed có thể đổi bằng
`SMARTEXAM_ADMIN_PASSWORD` khi tạo database lần đầu; với Postgres biến này là bắt buộc (≥ 8 ký tự, khác `admin123`).

### Quy trình tạo đề

1. Admin đăng nhập và mở **Ngân hàng**.
2. Upload/dán JSON (khuyến nghị) hoặc TXT cũ; hệ thống import câu ở trạng thái `PENDING`.
3. Admin kiểm tra, sửa và duyệt câu thành `APPROVED`.
4. Admin mở **Tạo đề**, chọn số câu, thời gian, loại đề, strategy (Ngẫu nhiên / Theo chương / Cân bằng độ khó / Phần yếu),
   các chủ đề, khoảng độ khó 1–10 và tag *(cập nhật, mục 13)*.
5. Hệ thống lấy câu đã duyệt theo tỷ lệ mặc định 65% MCQ + 35% TF, lưu đề với
   `created_by` là Admin và phát hành ngay.
6. Đề xuất hiện trong mục **Đề thi** của Admin và mọi Student.
7. Student chọn **Ôn tập** (không giờ, kiểm tra từng câu) hoặc **Thi** (tính giờ, chấm điểm); sau khi nộp có thể **Xem kết quả**
   hoặc làm lại. Câu sai hoặc đã đánh dấu vào mục **Cần làm lại** *(cập nhật, mục 12)*.

## 8. API (`/api`)

| Method | Endpoint | Quyền | Mô tả |
|---|---|---|---|
| POST | /api/register, /api/login, /api/logout | guest | auth cookie SESSION |
| GET/POST | /api/courses, /api/topics?courseId= | all/admin | list (all) / tạo (admin) |
| POST | /api/materials/upload (.json khuyến nghị, .txt cũ <2MB) | admin | Admin bỏ file vào project, trả {imported, errors[]} |
| GET | /api/questions?topicId=&status=&qtype=&tag= | admin | lọc và quản trị MCQ/TF + tag |
| POST | /api/questions/import | admin | paste text/JSON |
| POST | /api/questions/validate | admin | kiểm tra, không ghi DB (`/api/materials/upload?dryRun=true` cho file) |
| GET/POST | /api/tags | all/admin | list / tạo tag |
| PUT/DELETE | /api/questions/:id | admin | duyệt/sửa/xóa + gán tag |
| POST | /api/questions/approve {ids} | admin | duyệt hàng loạt, trả về `{approved}` *(mới)* |
| GET | /api/exams | user | tất cả đề do Admin tạo + trạng thái làm bài cá nhân |
| POST | /api/exams/generate {count, topicIds, tags, examType, strategy, timeLimitSec, minDifficulty, maxDifficulty, title?} | admin | tạo/phát hành, mặc định 65/35; `strategy` = RANDOM/TOPIC/BALANCED/WEAKNESS *(cập nhật)* |
| PUT | /api/exams/:id/regenerate | admin sở hữu | thay câu đề chưa có lượt nộp, giữ nguyên ID |
| GET | /api/exams/:id | user | đề đã phát hành, chưa có solution |
| POST | /api/attempts/start {examId} | student | bắt đầu/tiếp tục lượt thi, server giữ hạn nộp *(mới, mục 12.5)* |
| POST | /api/attempts {examId, answers[]} | student | chấm + trả tutorial 4 nấc (yêu cầu đã start; nộp trễ >30s → 409) |
| POST | /api/practice/check {questionId, selected} | student | chấm 1 câu ở chế độ ôn tập *(mới)* |
| GET | /api/review-set; PUT /api/review-set/:questionId | student | tập "Câu hỏi cần làm lại"; bật/tắt đánh dấu *(mới)* |
| GET | /api/attempts/:id | owner/admin | xem lại kết quả |
| GET | /api/stats/:studentId | owner/admin | mastery SUM(score)/SUM(max) |

## 9. Tính năng MVP (P0)

**Sinh viên:** login, dashboard mastery, xem danh sách đề Admin đã phát hành, làm
bài countdown, làm lại, xem lịch sử + tutorial sau nộp. Không xem ngân hàng,
không upload và không tạo đề.

**Admin:** copy/upload TXT/JSON, import PENDING private -> duyệt APPROVED, CRUD
course/topic/tag, sửa đáp án + giải thích, tạo/phát hành đề, xem trước đề và stats
theo tag. Admin không nộp bài.

P1: tự luận, PDF/DOCX, OCR, forum, AI.
Nghiệm thu: Admin upload JSON (hoặc TXT cũ) 20 câu (13 MCQ + 7 TF) -> duyệt -> Admin
sinh đề 20 câu 65/35 <2s -> đề xuất hiện cho Student -> Student làm và được chấm
đúng THPT -> dashboard + tutorial hiện đủ.

## 10. Kế hoạch 5-6 tuần

- **W1:** Maven, schema.sql, Model, Auth + index.html.
- **W2:** Course/Topic/Tag + upload (admin) + courses.html.
- **W3:** Txt/JsonExtractor (MCQ+TF cụm 4 ý + tutorial fields) + bank.html duyệt.
- **W4:** ExamGenerator 65/35 + exam-new/take + GradingService THPT.
- **W5:** Stats mastery + dashboard/result (tutorial tuần tự) + 80 câu mẫu đã duyệt
  (53 MCQ + 27 TF) từ nguồn `data/OOP Tests`.
- **W6:** test full flow, UML + slide demo local.

## 11. Rủi ro

- HttpServer multipart thủ công -> giới hạn 2MB, chỉ json/txt, validate trước insert.
- SQLite lock -> 1 connection + synchronized DAO.
- Handler lẫn logic -> Handler chỉ parse JSON + gọi Service.
- Nhập tutorial 4 nấc tốn công -> MVP chỉ bắt buộc solution.

## 12. Giai đoạn 2 (nhánh `03-12-2026`): Neon, chế độ ôn tập/thi, tập "cần làm lại", 10 đề cuối kỳ

Giai đoạn này **mở rộng** các ràng buộc ở mục 1: DB production chuyển sang Postgres
(Neon), SQLite chỉ còn cho dev/test.

### 12.1 Phát hiện từ việc đọc code hiện tại

1. Phiên đăng nhập nằm trong RAM (`SessionStore`) → mất khi Render Free ngủ/restart. Chuyển sang bảng `sessions`.
2. Giờ làm bài chỉ tính ở trình duyệt, `started_at == submitted_at` → cần server giữ mốc hết hạn.
3. Không tách frontend sang GitHub Pages: cookie phải thành cross-site (`SameSite=None` + CORS), nhiều
   trình duyệt chặn. Java server phục vụ luôn frontend (cùng origin).
4. Mật khẩu admin mặc định `admin123` → khi chạy production bắt buộc đặt `SMARTEXAM_ADMIN_PASSWORD`
   khác mặc định, nếu không app từ chối khởi động.
5. `data/materials/` là đĩa tạm trên Render Free (mất khi restart). Câu hỏi đã được trích vào DB lúc upload nên không mất dữ liệu.

### 12.2 Chuyển sang Neon (Postgres)

- Hai dialect chọn bằng biến môi trường: `DATABASE_URL` (Postgres) hoặc `SMARTEXAM_DB` (SQLite, mặc định). Các test luồng chính chạy
  trên **cả SQLite lẫn Postgres nhúng** (zonky) nên không cần tài khoản Neon; hiện có 66 test.
- `Database`: Postgres dùng pool HikariCP (~5 kết nối, chuỗi `-pooler`, `sslmode=require`) + retry khi Neon
  thức dậy từ scale-to-zero (query đầu ~0.5–2 giây). SQLite giữ một connection tuần tự hóa.
- Schema tách `schema.sql` (SQLite) / `schema-postgres.sql` (`AUTOINCREMENT` → `GENERATED ... AS IDENTITY`).
  `INSERT OR IGNORE` → `ON CONFLICT DO NOTHING` (chạy được cả hai). `migrate()` (PRAGMA, `sqlite_master`) chỉ chạy với SQLite.
- Không viết tool copy dữ liệu: Postgres mới → seed admin → nhập lại `data/banks/**/*.json` (nguồn gốc) → duyệt.
- Deploy: `Dockerfile` nhiều tầng (Maven → JRE 17), Render Web Service Free, đọc `PORT` + `DATABASE_URL`, bind `0.0.0.0`.
- **Kết nối Neon chỉ cần connection string**, không cần API key: Neon Console → Connect → chọn *Pooled connection* →
  chép chuỗi dạng `postgresql://user:pass@ep-xxx-pooler.region.aws.neon.tech/neondb?sslmode=require`, đặt làm biến môi
  trường `DATABASE_URL` trên Render (và trong shell khi chạy local). Không commit chuỗi này vào git.

### 12.3 Định nghĩa user và cách ly dữ liệu

- Tên đăng nhập chuẩn hóa chữ thường (`Alice` = `alice`); đăng ký trùng (kể cả đồng thời) trả 400, không phải 500.
- Phiên lưu DB (`sessions`: hash token, `user_id`, `expires_at`); không lưu token thô.
- Mọi trạng thái cá nhân khóa theo `user_id` lấy từ phiên, không bao giờ từ body/URL của request.
- Đã đúng từ trước và giữ nguyên: stats/review chỉ chủ sở hữu hoặc admin; admin không nộp bài; đề chỉ xem được khi do admin tạo.

### 12.4 Tập "Câu hỏi cần làm lại" (logic đã chốt)

Bảng `user_question_state(user_id, question_id, flagged, wrong_pending, updated_at)`, khóa chính `(user_id, question_id)`.

- `flagged`: người dùng tự bấm nút đánh dấu (công tắc bật/tắt), **bám dính** cho tới khi tự bỏ đánh dấu.
- `wrong_pending`: tự động. Chấm sai → bật; chấm đúng → tắt.
- Câu thuộc tập khi `flagged OR wrong_pending`. Cả hai false → xóa dòng ("pop").
- **Đúng** = điểm đầy đủ 1.0 (câu TF đúng 3/4 = 0.5 vẫn tính là sai). Bỏ trống/hết giờ = sai.
- Quy tắc cập nhật áp dụng cho **mọi lần chấm ở mọi chế độ** (một quy tắc duy nhất).
- Làm đúng mà vẫn đang `flagged` → giữ trong tập. Làm đúng và không `flagged` → pop. Làm sai → giữ/thêm.
- Mỗi (user, câu) một dòng. Câu bị xóa → xóa khỏi tập (FK cascade). Câu không còn `APPROVED` → ẩn khỏi phiên làm lại.

### 12.5 Hai chế độ làm bài

| | Ôn tập (`practice`, và `review` cho tập cần làm lại) | Thi (`exam`) |
|---|---|---|
| Giờ | không | `POST /api/attempts/start` tạo lượt `IN_PROGRESS`, server giữ `expires_at`; nộp trễ quá 30 giây → 409, lượt `EXPIRED` |
| Phản hồi | chấm từng câu (`/api/practice/check`), hiện đáp án và lời giải ngay | chỉ chấm khi nộp |
| Điểm | không tạo lượt làm, không vào lịch sử điểm | tính điểm, vào lịch sử và thống kê chủ đề |
| Tập "cần làm lại" | cập nhật theo quy tắc 12.4 | cập nhật theo quy tắc 12.4 |

- Bắt đầu lại khi lượt cũ còn hạn thì **tiếp tục lượt cũ** (đồng hồ không bị reset khi tải lại trang).
- `POST /api/attempts` yêu cầu đã `start`; nộp mà chưa bắt đầu → 400.
- Chấm ôn tập chỉ cho câu `APPROVED` thuộc một đề đã phát hành hoặc đang nằm trong tập của chính user.
- Schema: `attempts.status` (`IN_PROGRESS`/`SUBMITTED`/`EXPIRED`), `attempts.expires_at`, bảng `user_question_state`, bảng `sessions`.

### 12.6 API bổ sung (đã làm)

| Method | Endpoint | Quyền | Mô tả |
|---|---|---|---|
| POST | /api/attempts/start {examId} | student | tạo/tiếp tục lượt thi, trả `attemptId`, `expiresAt`, `serverNow` |
| POST | /api/practice/check {questionId, selected} | student | chấm 1 câu + đáp án/lời giải, cập nhật tập |
| PUT | /api/review-set/:questionId {flagged} | student | bật/tắt đánh dấu |
| GET | /api/review-set | student | câu cần làm lại của chính mình (không kèm đáp án) |

### 12.7 10 đề cuối kỳ OOP

Ngân hàng OOP ~167 câu (87 trong `data/banks/IT3100-oop` + 80 trong `data/samples`); topic OOP-01 và OOP-12 chưa có câu.
Công cụ `tools/make_exams` (bộ chọn `BlueprintExamSelector`):  chia theo topic, cân bằng độ khó và 65/35 MCQ/TF, ưu tiên câu ít được dùng nhất để giảm trùng
giữa các đề. Mặc định 30 câu (20 MCQ + 10 TF) / 45 phút, dùng mọi topic có câu. Kết quả trên Neon (87 câu IT3100): mỗi đề phủ 8–10 topic,
mọi câu được dùng 2–5 lần, hai đề trùng nhau trung bình 8,8 câu (tối đa 15–18 câu tùy lần chạy). Con số "tối đa 8 câu" ghi trước đó là
của lần chạy trên SQLite; thứ tự id khác nhau nên kết quả khác. Nếu cần các đề khác nhau hơn thì chỉnh trọng số trong `BlueprintExamSelector`.
Các câu OOP được duyệt `APPROVED` hàng loạt bởi admin trước khi tạo đề. Từ mục 13, nhóm độ khó dùng thang 1–10 (dễ 1–3, vừa 4–5, khó 6–10).

### 12.8 Kiểm thử hai user (`MultiUserIsolationTest`)

alice/bob cùng làm một đề, nộp song song: điểm và lượt làm tách biệt. alice đánh dấu/làm sai không làm đổi tập của bob.
alice làm đúng câu chỉ `wrong_pending` → pop; câu đang `flagged` → vẫn giữ. bob đọc stats/review/tập của alice → 403.
Hết giờ → 409. Tên trùng khác hoa/thường bị từ chối. Phiên còn nguyên sau khi tạo lại `SessionStore`.

### 12.9 Triển khai

Xem `docs/deploy.md` (Render + Neon, chuỗi kết nối, biến môi trường, nạp ngân hàng và tạo đề lên Neon).

### 12.10 Thứ tự thực hiện

1. Commit thay đổi đang treo (`app.js` nhiều file, `pom.xml`, ngân hàng IT3100/IT3080, docs).
2. Trừu tượng hóa DB (HikariCP, dialect, schema Postgres), chạy lại 52 test.
3. Bảng `sessions`, chuẩn hóa user, siết khởi động admin.
4. Chế độ ôn tập/thi + `user_question_state` + API + UI.
5. Bộ chọn blueprint, tạo và duyệt 10 đề.
6. `MultiUserFlowTest`/`MultiUserHttpTest` (hai người dùng), Dockerfile, hướng dẫn deploy Render + Neon.

Cả sáu bước đã hoàn thành; xem mục 14.

## 13. Độ khó thang 1–10 và tạo đề nâng cao

13.1 **Thang độ khó.** `questions.difficulty` là số nguyên 1–10 (trước đây 1–3). Ràng buộc CHECK của DB cũ được nới tự động khi khởi
động (SQLite: sửa `sqlite_master` kèm tăng `schema_version`, `user_version = 4`; Postgres: thay constraint `questions_difficulty_check`).
Bộ kiểm tra nhập, trình đọc TXT (`D:`) và `CheckBank` cùng dùng thang mới. Ba nhóm: dễ 1–3, vừa 4–5, khó 6–10.

13.2 **Chấm lại toàn bộ 321 câu** trong `data/banks/` theo rubric ở [`difficulty.md`](./difficulty.md); lý do từng câu trong
[`difficulty_ratings.csv`](./difficulty_ratings.csv). Nhập lại file JSON cập nhật độ khó tại chỗ (theo `id`).

13.3 **Tạo đề.** `GenerationRequest` có thêm `minDifficulty`/`maxDifficulty` (mặc định 1..10; bản ghi cũ 6 tham số vẫn dùng được).
13.3b **Tên đề và duyệt hàng loạt.** `GenerationRequest.title` (tùy chọn, tối đa 120 ký tự; trống thì tự đặt kiểu "Ôn tập · 20 câu"); trang **Tạo đề** có ô "Tên đề". Trang **Ngân hàng** có checkbox cho câu chờ duyệt, nút "Chọn tất cả câu chờ duyệt" và "Duyệt N câu đã chọn" (gọi `POST /api/questions/approve`, một transaction).
Chiến lược **TOPIC** chia đều số câu cho các chủ đề đã chọn bằng cách xoay vòng từng câu (chênh lệch tối đa 1 câu, giữ tỷ lệ
65% MCQ / 35% TF). Chiến lược mới **BALANCED** dùng `BlueprintExamSelector` (rải đều chủ đề, bám tỷ lệ dễ/vừa/khó 35/50/15).
`ExamService` kiểm tra khoảng độ khó (1..10, min <= max).

13.4 **Giao diện.** Trang Ngân hàng: nhãn "Độ khó N/10" theo nhóm và bộ lọc theo khoảng. Trang Tạo đề: bốn chiến lược, ô độ khó từ/đến,
nút Chọn tất cả / Bỏ chọn hết và bộ đếm số chủ đề đã chọn.

13.5 **Kiểm thử.** `DifficultyAndTopicGenerationTest` (8 test): chia đều theo chủ đề, tỷ lệ MCQ/TF, lọc khoảng độ khó trên cả bốn chiến lược,
đề cân bằng, từ chối khoảng sai/không đủ câu, lưu độ khó 10, và migration DB cũ trên SQLite lẫn Postgres nhúng.

## 14. Tiến độ và việc còn lại (cập nhật 2026-12-04)

### Đã hoàn thành

- Chuyển sang Neon Postgres (hai dialect, pool, schema, migration), phiên đăng nhập lưu DB, siết mật khẩu admin cho Postgres.
- Chế độ Ôn tập / Thi (giờ do server giữ), tập "Câu hỏi cần làm lại", nút đánh dấu ở mọi chế độ (nút nổi bật, ngôi sao trên thanh số câu, bộ đếm).
- 10 đề cuối kỳ OOP trên Neon (87 câu IT3100, mỗi đề 30 câu / 45 phút).
- `tools/run.cmd`, `tools/make_exams.cmd` tự đọc `neon.env` (đã `.gitignore`).
- Triển khai: Neon (Singapore) + Render (Docker) → <https://hust-oop-project.onrender.com/>.
- Độ khó thang 1–10: chấm lại 321 câu, lọc theo khoảng, tạo đề Theo chương chia đều và Cân bằng độ khó (mục 13).
- Kiểm thử: 66 test (SQLite + Postgres nhúng, hai người dùng ở tầng service và HTTP, migration độ khó).
- Tài liệu: `README.md`, `docs/README.md`, `deploy.md`, `difficulty.md`, `PROJECT_SUMMARY.md` đã đồng bộ.

### Việc còn lại / lưu ý

1. **Độ khó mới chưa nạp lên Neon** (Neon còn thang cũ 1–3 cho 87 câu IT3100). Sau khi duyệt phân bố ở `docs/difficulty.md`, chạy
   `tools\make_exams.cmd --import data\banks\IT3100-oop\IT3100-oop.json` (chỉ cập nhật câu đã có). Ngân hàng IT3080 chưa nạp lên Neon.
2. `data/banks/IT3100-oop/04-12.json` (bản trích thô 93 câu) đã được rà soát và làm lại còn **33 câu hợp lệ** (khôi phục dấu tiếng Việt, mã nguồn
   trong khối ```` ``` ````, sửa đáp án, loại câu trùng và câu trùng ID, chấm độ khó); đã nhập lên Neon ở trạng thái `PENDING`, **chờ admin duyệt**.
   Chi tiết: [`import-04-12.md`](./import-04-12.md). Đợt 2 đã dựng thêm 14 câu từ ảnh trong PDF 20241/20221/20232. Phần lớn đề 20232 (khoảng 70 câu, dạng ảnh) vẫn chưa trích.
3. `Dockerfile` đã chạy được trên Render nhưng chưa được build thử cục bộ (máy dev không có Docker).
4. Mật khẩu admin trên bản công khai nên đổi sang mật khẩu mạnh trước khi chia sẻ link.
5. Chưa có: tạo nhiều đề cùng lúc trên giao diện web (hiện chỉ có công cụ dòng lệnh), cho admin gán mỗi đề chỉ cho Thi hoặc chỉ cho Ôn tập.
6. `data/banks/IT3080/*.txt` là bản cũ, chưa chấm lại độ khó; chỉ nên nhập bằng file `.json`.
