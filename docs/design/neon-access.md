# Code truy cập Neon (Postgres)

Tài liệu giải thích phần mã Java nói chuyện với database: nối vào Neon bằng cách nào, một câu SQL đi qua những lớp nào, schema và migration chạy ra sao, và những chỗ code phải khác nhau giữa Postgres (Neon) và SQLite (chạy trên máy).
Bảng, cột và quy tắc nghiệp vụ nằm ở [`architecture.md`](architecture.md) §5–§6; biến môi trường ở [`../reference/configuration.md`](../reference/configuration.md); cách tạo Neon và deploy ở [`../operations/deploy.md`](../operations/deploy.md); xem dung lượng ở [`../operations/database.md`](../operations/database.md).

## Mục lục

1. [Bức tranh tổng thể](#1-bức-tranh-tổng-thể)
2. [Chọn database: chuỗi kết nối](#2-chọn-database-chuỗi-kết-nối)
3. [`Database`: kết nối, pool, giao dịch](#3-database-kết-nối-pool-giao-dịch)
4. [Khởi động: schema, migration, seed](#4-khởi-động-schema-migration-seed)
5. [Các lớp DAO](#5-các-lớp-dao)
6. [Một số đoạn code tiêu biểu](#6-một-số-đoạn-code-tiêu-biểu)
7. [Khác biệt Postgres và SQLite](#7-khác-biệt-postgres-và-sqlite)
8. [Công cụ dòng lệnh dùng chung code này](#8-công-cụ-dòng-lệnh-dùng-chung-code-này)
9. [Kiểm thử](#9-kiểm-thử)
10. [Vận hành: lưu ý khi dùng Neon](#10-vận-hành-lưu-ý-khi-dùng-neon)

## 1. Bức tranh tổng thể

Mọi truy cập dữ liệu đi qua **một** lớp `Database` và các lớp `*Dao`. Tầng trên không viết SQL.

```text
Trình duyệt ──HTTP──▶ web/*Handler ──▶ service/*Service ──▶ dao/*Dao ──▶ dao/Database ──JDBC──▶ Neon
                       (parse JSON)     (nghiệp vụ, quyền)   (câu SQL)     (pool, giao dịch)       (Postgres)
```

| Lớp | Vai trò với database |
|---|---|
| `web/*Handler`, `service/*Service` | Không chạm JDBC; chỉ gọi DAO |
| `dao/*Dao` | Viết SQL bằng `PreparedStatement`, ánh xạ dòng thành đối tượng `model/*` |
| `dao/Database` | Mở kết nối/pool, cấp `Connection` cho DAO, quản lý giao dịch, tạo schema, migration, seed |
| `dao/ExamCopyMigration` | Chuyển dữ liệu cũ sang mô hình "đề chứa bản sao" |
| `dao/ExamCourseBackfill` | Điền `exams.course_id` (môn của đề) cho đề cũ |
| `src/main/resources/schema-postgres.sql` | Schema khi chạy Postgres (còn `schema.sql` cho SQLite) |

Cùng một mã nguồn chạy được cả hai database. Chọn bằng **chuỗi kết nối** lúc khởi động (mục 2); chỗ nào SQL của hai bên khác nhau thì được xử lý ở `Database` hoặc viết sao cho dùng chung được (mục 7).

## 2. Chọn database: chuỗi kết nối

Chuỗi kết nối được chọn ở hai nơi vào chương trình, theo cùng một thứ tự ưu tiên:

```java
// Main.java (server) và MakeExams / ImportSummaries / CheckBank (công cụ)
String url = System.getenv("DATABASE_URL");
String target = url != null && !url.isBlank() ? url : System.getenv().getOrDefault("SMARTEXAM_DB", "smartexam.db");
```

- Có `DATABASE_URL` thì dùng Postgres (Neon). Không có thì dùng file SQLite (`SMARTEXAM_DB`, mặc định `smartexam.db`).
- Trên Render, `DATABASE_URL` đặt trong **Environment Variables**. Trên máy, `neon.env` (đã `.gitignore`) được `tools\load_env.cmd` đọc vào biến môi trường trước khi chạy `tools\run.cmd` hoặc `tools\make_exams.cmd`. Vì vậy các script này ghi vào **Neon thật** nếu `neon.env` tồn tại.
- Chuỗi kết nối chứa mật khẩu: không commit, không gửi vào chat, không in ra log.

`Database.isPostgres(target)` nhận ra Postgres khi chuỗi bắt đầu bằng `postgres://`, `postgresql://` hoặc `jdbc:postgresql:`.

**Kiểm tra mật khẩu admin.** Trước khi mở `Database`, `Main` và các công cụ gọi `Database.weakAdminPasswordProblem(target)`. Với Postgres, nếu `SMARTEXAM_ADMIN_PASSWORD` thiếu, ngắn hơn 8 ký tự hoặc là `admin123` thì từ chối chạy, để không vô tình tạo tài khoản admin yếu trên bản công khai.

## 3. `Database`: kết nối, pool, giao dịch

File: `src/main/java/com/smartexam/dao/Database.java`.

### 3.1 Đổi chuỗi Neon thành cấu hình JDBC

Neon cấp chuỗi dạng `postgresql://user:pass@host/db?sslmode=require`, nhưng JDBC cần `jdbc:postgresql://host:port/db?...` và user/password đưa riêng. `hikariConfig(target)` làm việc này:

```java
URI uri = URI.create(target);
String[] pair = uri.getRawUserInfo().split(":", 2);
config.setUsername(URLDecoder.decode(pair[0], UTF_8));     // giải mã %xx trong user/mật khẩu
config.setPassword(URLDecoder.decode(pair[1], UTF_8));
// giữ ?sslmode=require, bỏ channel_binding vì pgjdbc không nhận
config.setJdbcUrl("jdbc:postgresql://" + host + ":" + (port < 0 ? 5432 : port) + path + query);
```

Các thông số của pool (HikariCP):

| Thông số | Giá trị | Lý do |
|---|---|---|
| `maximumPoolSize` | 5 (đổi bằng `SMARTEXAM_DB_POOL`) | Neon Free giới hạn số kết nối; dùng chuỗi **pooled** (`-pooler`) của Neon |
| `connectionTimeout` | 30 s | Neon tự ngủ khi rảnh, thức dậy mất vài giây |
| `initializationFailTimeout` | 60 s | Lần khởi động đầu có thể phải chờ Neon thức |
| `maxLifetime` | 5 phút | Đổi kết nối định kỳ, tránh giữ kết nối đã bị Neon đóng |

### 3.2 Hai kiểu giữ kết nối

| | SQLite | Postgres |
|---|---|---|
| Đối tượng | Một `Connection` duy nhất trong trường `connection` | `HikariDataSource pool`, mượn/trả từng lần |
| Đồng bộ | `synchronized (this)`: các lời gọi chạy tuần tự (SQLite khóa file) | Nhiều luồng dùng song song, mỗi luồng một kết nối |
| Khởi tạo | `PRAGMA foreign_keys = ON`, `busy_timeout = 5000` | Pool tự lo |

### 3.3 `use` và `transaction`

DAO chỉ dùng hai phương thức này, không tự mở kết nối:

```java
public <T> T use(SqlWork<T> work)          // một hoặc vài câu lệnh, tự commit từng câu
public <T> T transaction(SqlWork<T> work)  // nhiều câu lệnh phải thành công cùng nhau
```

```java
// Ví dụ trong DAO
return database.use(c -> {
    try (PreparedStatement s = c.prepareStatement("SELECT summary FROM topics WHERE id=?")) { ... }
});

database.transaction(c -> {          // mọi câu bên trong cùng một giao dịch
    insertAttempt(c, ...);
    insertAnswers(c, ...);
    updateReviewState(c, ...);
    return null;
});
```

Chi tiết quan trọng với Postgres:

- **Mượn kết nối:** `use` mượn một kết nối từ pool và trả lại khi xong (`try (Connection c = pool.getConnection())`).
- **Lồng nhau:** trong `transaction`, kết nối được đưa vào `ThreadLocal<Connection> active`. Nếu code bên trong lại gọi `use` hoặc `transaction` (ví dụ DAO này gọi DAO khác) thì dùng lại **cùng kết nối**, nên mọi thứ vẫn nằm trong một giao dịch và không mượn thêm kết nối từ pool (tránh tự làm cạn pool).
- **Giao dịch:** `transactionOn` tắt autocommit, chạy `work`, `commit`; gặp `SQLException` hoặc `RuntimeException` thì `rollback` rồi ném lại; cuối cùng khôi phục autocommit.
- **Lỗi:** mọi `SQLException` được bọc thành `IllegalStateException`. Các lỗi người dùng gây ra (dữ liệu sai, không tìm thấy) được DAO/Service ném `IllegalArgumentException`, và `web/Server` chuyển thành mã HTTP 4xx.

## 4. Khởi động: schema, migration, seed

Constructor `new Database(target)` làm tuần tự các bước sau, nên **chạy app là tự nâng cấp database**, kể cả database trên Neon đã có dữ liệu:

```java
initialize();                                   // 1. chạy schema (CREATE TABLE IF NOT EXISTS ...)
if (postgres) { widenDifficultyCheckPostgres(); // 2. nâng cấp schema cũ (Postgres)
                addExamCopyColumnsPostgres(); }
else migrate();                                 //    hoặc nâng cấp (SQLite)
ExamCopyMigration.run(this);                    // 3. chuyển dữ liệu sang mô hình bản sao
ExamCourseBackfill.run(this);                   //    điền môn cho đề cũ (exams.course_id)
seed();                                         // 4. tạo dữ liệu mặc định nếu DB trống
```

### 4.1 Schema

`initialize()` đọc `/schema-postgres.sql` (hoặc `/schema.sql`) trong resources, cắt theo `;` và chạy từng câu (`executeScript`). Mọi câu đều `CREATE TABLE IF NOT EXISTS` / `CREATE INDEX IF NOT EXISTS` nên chạy lại không hại gì.

Nhóm bảng (xem sơ đồ đầy đủ ở [`architecture.md`](architecture.md) §5):

| Nhóm | Bảng |
|---|---|
| Tài khoản | `users`, `sessions` |
| Nội dung | `courses`, `topics` (có cột `summary` markdown), `materials`, `tags`, `question_tags` |
| Câu hỏi | `questions` (`exam_id` null là ngân hàng, khác null là bản sao của đề), `options` |
| Đề và bài làm | `exams`, `exam_questions`, `attempts` (`kind` EXAM/REVIEW, `max_score`), `answers` |
| Cần làm lại | `user_question_state` (khóa `user_id, question_id`) |

Điểm cần nhớ:

- Khóa chính Postgres: `BIGINT GENERATED ALWAYS AS IDENTITY` (SQLite: `INTEGER PRIMARY KEY AUTOINCREMENT`).
- Thời gian lưu dạng **chuỗi ISO** (`TEXT`, ví dụ `Instant.now().toString()`), nên so sánh và sắp xếp được và giống nhau trên hai database.
- Các ràng buộc `CHECK`, `UNIQUE`, khóa ngoại `ON DELETE CASCADE / SET NULL` do database thực thi; cần thiết cho tính đúng (ví dụ xóa đề tự xóa các bản sao câu hỏi của đề).

### 4.2 Migration schema (Postgres)

Hai hàm riêng cho Postgres, đều an toàn khi chạy lại:

- `addExamCopyColumnsPostgres()`: `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` cho `questions.exam_id`, `questions.source_question_id`, `attempts.max_score`, `attempts.kind`, `topics.summary`; rồi `createCopyIndexes()`.
- `widenDifficultyCheckPostgres()`: ràng buộc cũ `difficulty <= 3` bị thay bằng `CHECK(difficulty BETWEEN 1 AND 10)`. Hàm tìm tên ràng buộc trong `pg_constraint`, xóa rồi tạo lại; không làm gì nếu ràng buộc đã đúng.

Với SQLite, `migrate()` kiểm tra từng cột bằng `PRAGMA table_info` rồi `ALTER TABLE ... ADD COLUMN`, và ghi `PRAGMA user_version = 6`. SQLite không có `ADD COLUMN IF NOT EXISTS` nên phải tự kiểm tra (`hasColumn`).

Quy ước khi thêm cột mới: thêm vào `schema*.sql` (cho DB mới) **và** thêm một bước `ADD COLUMN IF NOT EXISTS` (Postgres) hoặc `hasColumn` + `ADD COLUMN` (SQLite) cho DB cũ.

### 4.3 Migration dữ liệu: `ExamCopyMigration`

File: `dao/ExamCopyMigration.java`. Trước đây đề trỏ thẳng vào câu của ngân hàng; nay mỗi đề giữ bản sao riêng. Khi khởi động, migration:

1. Chép mỗi cặp (đề, câu ngân hàng) còn nằm trong `exam_questions` thành một bản sao (`INSERT ... SELECT`), kèm phương án và tag.
2. Đổi `exam_questions.question_id` và `answers.question_id` sang bản sao của đúng đề đó.
3. Đổi `user_question_state` sang bản sao ở đề học viên làm gần nhất (hoặc đề mới nhất chứa câu); mục không còn đề thì xóa.
4. Điền `attempts.max_score` cho lượt đã nộp.

Hai đặc điểm thiết kế:

- **Tập hợp, không vòng lặp.** Mỗi bước là một câu SQL (`INSERT ... SELECT`, `UPDATE ... WHERE EXISTS`). Phiên bản đầu lặp từng dòng nên mất 88 giây trên Neon (mỗi dòng một lần đi mạng); bản theo tập hợp mất khoảng 0,5 giây.
- **Chạy lại không đổi gì.** Chỉ xử lý các dòng còn trỏ vào câu ngân hàng (`exam_id IS NULL`). Toàn bộ nằm trong **một giao dịch** (`database.transaction(ExamCopyMigration::run)`), lỗi giữa chừng thì rollback hết.

Kết quả trả về `Result(copies, answersMoved, stateMoved, stateDropped, attemptsFilled)` để test và log kiểm tra.

### 4.4 Seed

`seed()` chỉ chạy khi bảng còn trống:

- Không có người dùng: tạo `admin` với mật khẩu từ `SMARTEXAM_ADMIN_PASSWORD` (băm bằng `Password.hash`).
- Không có môn học: tạo môn `IT3100` và 12 chủ đề `OOP-01-TongQuan` … `OOP-12-ClassDiagram`.
- Không có tag: tạo tag mẫu (`midterm`, `final`, `ly-thuyet`, `code-tracing`, `code-writing`).

Vì vậy biến mật khẩu admin chỉ có tác dụng ở lần tạo DB đầu; đổi sau đó phải cập nhật trực tiếp bảng `users`.

## 5. Các lớp DAO

Thư mục `src/main/java/com/smartexam/dao/`. Mỗi DAO nhận một `Database` trong constructor.

| DAO | Bảng chính | Nhiệm vụ nổi bật |
|---|---|---|
| `UserDao` | `users` | Tạo/tìm tài khoản (tên không phân biệt hoa thường, nhờ chỉ mục `lower(username)`) |
| `SessionDao` | `sessions` | Phiên đăng nhập lưu **băm token** và hạn dùng; Render khởi động lại không mất phiên |
| `CourseDao`, `TopicDao` | `courses`, `topics` | Môn và chương; `TopicDao` còn đọc/ghi `summary` (markdown, tối đa 200.000 ký tự) |
| `TagDao` | `tags`, `question_tags` | Tạo tag (`ON CONFLICT DO NOTHING`) |
| `QuestionDao` | `questions`, `options`, `question_tags` | Nhập, sửa, duyệt, xóa câu ngân hàng; `cloneForExam` chép câu thành bản sao của đề; mọi truy vấn ngân hàng lọc `exam_id IS NULL` |
| `ExamDao` | `exams`, `exam_questions` | Tạo đề (chép bản sao), sửa/gỡ/thêm câu của đề, xóa đề kèm dữ liệu liên quan, `reviewContainer` (đề ẩn chứa lượt làm lại của từng học viên) |
| `AttemptDao` | `attempts`, `answers` | Bắt đầu lượt thi (server giữ giờ), nộp bài, lưu lượt làm lại; thống kê |
| `ProgressDao` | `answers`, `attempts`, `questions`, `question_tags` | Truy vấn cho trang Tổng quan: lần trả lời gần nhất của từng câu (theo câu nguồn), tag của câu đã làm, số câu ngân hàng theo chủ đề/tag, lượt nộp theo môn |
| `ReviewDao` | `user_question_state` | Tập "cần làm lại" của từng học viên: thêm câu sai, đánh dấu, loại câu đúng |
| `MaterialDao` | `materials` | Tài liệu tải lên |

Ghi chú: `GenericDao<T>` là interface chung (`findById`, `findAll`, `create`, `delete`) do `CourseDao`, `TopicDao`, `TagDao` và `QuestionDao` cài đặt; các DAO còn lại có phương thức riêng theo nghiệp vụ.

## 6. Một số đoạn code tiêu biểu

### 6.1 Truy vấn có tham số

DAO luôn dùng `PreparedStatement` và `?`, không nối chuỗi giá trị vào SQL (chống SQL injection):

```java
try (PreparedStatement s = c.prepareStatement("SELECT * FROM courses WHERE lower(code)=lower(?) ORDER BY id")) {
    s.setString(1, code);
    try (ResultSet r = s.executeQuery()) { ... }
}
```

Chỉ tên cột/bảng cố định trong mã mới được nối chuỗi (ví dụ `"... WHERE " + column + "=?"` với `column` là hằng do code truyền vào).

### 6.2 Lấy khóa tự sinh

```java
c.prepareStatement("INSERT INTO exams(...) VALUES(?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
...
try (ResultSet keys = s.getGeneratedKeys()) { keys.next(); long id = keys.getLong(1); }
```

Dùng được ở cả hai database; Postgres trả về cột identity.

### 6.3 Upsert: lưu trạng thái "cần làm lại"

```java
// ReviewDao.applyResults: câu sai trong lượt thi vào tập; đã có thì chỉ cập nhật
"INSERT INTO user_question_state(user_id,question_id,flagged,wrong_pending,updated_at) VALUES(?,?,0,1,?) "
  + "ON CONFLICT(user_id,question_id) DO UPDATE SET wrong_pending=1, updated_at=excluded.updated_at"
```

`ON CONFLICT ... DO UPDATE` có ở Postgres và SQLite (≥ 3.24), nên không cần hai phiên bản câu lệnh.

### 6.4 Nộp bài là một giao dịch

```java
// AttemptDao.create
return database.transaction(c -> {
    Attempt attempt = insertSubmitted(c, examId, studentId, answers, Attempt.EXAM); // attempts + answers
    ReviewDao.applyResults(c, studentId, answers);                                  // user_question_state
    return attempt;
});
```

Nếu một bước lỗi thì cả lượt nộp không được ghi. `ReviewDao.applyResults` là phương thức `static` nhận `Connection` để dùng chung giao dịch của người gọi.

### 6.5 Chép câu hỏi bằng `INSERT ... SELECT`

`QuestionDao.cloneForExam` chép một câu (kèm phương án và tag) ngay trong database, không kéo dữ liệu về Java:

```java
"INSERT INTO questions(topic_id,qtype,content,...,exam_id,source_question_id) "
  + "SELECT topic_id,qtype,content,...,CAST(? AS BIGINT),CAST(? AS BIGINT) FROM questions WHERE id=?"
```

`CAST(? AS BIGINT)` cần cho Postgres: khi tham số nằm trong danh sách `SELECT`, Postgres không tự suy ra kiểu của `?`, còn SQLite thì không phản đối.

### 6.6 Sửa câu đã có người làm: giữ kết quả cũ

`ExamDao.updateCopy` (trong một giao dịch): nếu câu đã có đáp án, chép bản hiện tại thành **bản lịch sử**, chuyển các `answers` sang bản đó, rồi sửa bản gốc **tại chỗ** (id không đổi để `exam_questions` và tập "cần làm lại" vẫn đúng). Nhờ vậy kết quả đã nộp luôn hiển thị đúng nội dung lúc làm.

## 7. Khác biệt Postgres và SQLite

| Chủ đề | SQLite | Postgres (Neon) | Xử lý trong code |
|---|---|---|---|
| Kết nối | Một kết nối, tuần tự | Pool HikariCP | `Database.use/transaction` |
| Khóa tự tăng | `AUTOINCREMENT` | `GENERATED ALWAYS AS IDENTITY` | Hai file schema |
| Thêm cột nếu chưa có | Không có `IF NOT EXISTS` | `ADD COLUMN IF NOT EXISTS` | `migrate()` kiểm tra `PRAGMA table_info`; Postgres dùng cú pháp `IF NOT EXISTS` |
| Kiểu số thực | `REAL` | `DOUBLE PRECISION` | Hai file schema |
| Kiểu tham số trong `SELECT` | Tự suy | Cần `CAST(? AS BIGINT)` | Viết `CAST` sẵn (chạy được cả hai) |
| Sửa ràng buộc `CHECK` | Phải sửa `sqlite_master` | `ALTER TABLE ... DROP/ADD CONSTRAINT` | `widenDifficultyCheck*` |
| Khóa ngoại | Bật bằng `PRAGMA foreign_keys = ON` | Luôn bật | Constructor `Database` |
| Tham số chuỗi kết nối | `channel_binding` không có | Neon thêm `channel_binding=require` | Bị lược bỏ trong `hikariConfig` |
| `ON CONFLICT` | Có | Có | Dùng chung một câu |

Nguyên tắc khi viết SQL mới: dùng cú pháp chuẩn chạy được ở cả hai (`ON CONFLICT`, `CASE`, `COALESCE`, `JOIN`); nếu bắt buộc khác nhau thì rẽ nhánh theo `database.isPostgres()` và có test cho cả hai.

## 8. Công cụ dòng lệnh dùng chung code này

Các công cụ trong `com.smartexam.tools` mở `Database` giống server nên cùng migration và cùng quy tắc nghiệp vụ.

| Công cụ | Script | Làm gì với DB |
|---|---|---|
| `MakeExams` | `tools/make_exams.cmd`, `.sh` | Nhập ngân hàng JSON, duyệt câu vừa nhập, tạo hàng loạt đề |
| `ImportSummaries` | `tools/import_summaries.cmd`, `.sh` | Nạp file `.md` tóm tắt vào `topics.summary` theo tên chủ đề; `--check` chỉ kiểm tra |
| `CheckBank` | `tools/check_bank.cmd`, `.sh` | Kiểm tra định dạng file câu hỏi; không ghi DB |

Với `.cmd` trên Windows, `tools\load_env.cmd` đọc `neon.env` nên các lệnh này **ghi vào Neon thật**. Muốn thử trên bản sao, gọi `--db <file.db>` (SQLite) khi chưa đặt `DATABASE_URL`.

## 9. Kiểm thử

- **Hai database:** các test chính chạy trên SQLite (file tạm, `@TempDir`) và trên **Postgres nhúng** (`io.zonky.test.db.postgres.embedded.EmbeddedPostgres`, không cần tài khoản Neon). Ví dụ `PostgresFlowTest` chạy toàn bộ luồng thi trên Postgres; `ReviewRunTest`, `ExamCopyTest`, `ExamAdminTest` có cặp `onSqlite` / `onPostgres`.
- **Migration:** `ExamCopyTest` dựng dữ liệu theo kiểu cũ rồi gọi migration, kiểm tra số bản sao, đáp án, trạng thái "cần làm lại" và chạy lại không đổi gì.
- **Nhiều người dùng:** `MultiUserFlowTest` (tầng service) và `MultiUserHttpTest` (qua HTTP) kiểm tra dữ liệu của hai học viên tách biệt.
- Lệnh: `mvn test`.

## 10. Vận hành: lưu ý khi dùng Neon

- **Sao lưu trước thay đổi lớn.** Tạo một **nhánh Neon** (Neon Console, Branches) làm điểm khôi phục trước khi deploy bản có migration dữ liệu.
- **Vùng.** Neon và Render cùng vùng Singapore; khác vùng thì mỗi truy vấn thêm hàng trăm ms.
- **Neon ngủ.** Sau thời gian rảnh, truy vấn đầu tiên chậm vài giây; timeout kết nối 30 giây đã tính đến điều này.
- **Số truy vấn.** Mỗi lần đi mạng tốn thời gian; ưu tiên một câu `INSERT ... SELECT`/`UPDATE ... WHERE EXISTS` hơn vòng lặp từng dòng (bài học từ migration 88 giây thành 0,5 giây). Với lô nhiều dòng giống nhau, dùng `addBatch` / `executeBatch`.
- **Xem dung lượng, số dòng, hoạt động:** các truy vấn chỉ đọc trong [`../operations/database.md`](../operations/database.md).
- **Bí mật.** `DATABASE_URL` và mật khẩu admin chỉ nằm ở `neon.env` (local, `.gitignore`) và Environment Variables của Render.
