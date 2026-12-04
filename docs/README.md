# SmartExam

SmartExam là website quản lý và làm đề OOP IT3100. Backend dùng Java 17,
`HttpServer`, Gson; dữ liệu lưu SQLite (chạy trên máy) hoặc Postgres/Neon (triển khai thật);
frontend dùng HTML/CSS/JavaScript thuần. Tổng quan và hướng dẫn nhanh: [`../README.md`](../README.md);
triển khai Render + Neon: [`deploy.md`](deploy.md).

## Phân quyền

| Chức năng | Admin | Student |
|---|---:|---:|
| Quản lý môn học, topic và tag | Có | Chỉ xem |
| Nhập, sửa, duyệt ngân hàng câu hỏi | Có | Không |
| Tạo và phát hành đề | Có | Không |
| Xem danh sách đề đã phát hành | Có | Có |
| Xem trước đề | Có | Không |
| Ôn tập (không tính giờ), thi (tính giờ và điểm), xem kết quả | Không | Có |
| Đánh dấu câu và tập "Câu hỏi cần làm lại" | Không | Có |

Đề do Admin tạo được phát hành tự động và xuất hiện tại **Đề thi** đối với mọi
Student. Lượt làm, điểm số và tập "Câu hỏi cần làm lại" được lưu riêng theo từng Student.

Bản đang chạy: <https://hust-oop-project.onrender.com/> (Render + Neon). Cách dựng bản này: [`deploy.md`](deploy.md).

## Yêu cầu

- JDK 17 trở lên.
- Maven 3.9 trở lên.
- Cổng `8080` còn trống, hoặc cấu hình cổng khác bằng `SMARTEXAM_PORT`.

Kiểm tra môi trường:

```bash
java -version
mvn -version
```

## Build và kiểm thử

Chạy tại thư mục `PROJECT`:

```bash
mvn clean test
mvn package
```

Bộ test gồm test đơn vị, luồng đầu-cuối và bộ test "vàng" của giao thức nhập
(`src/test/resources/bank/`: mỗi file mẫu có kết quả mong đợi trong `bank_tests.json`).

File build được tạo tại `target/smartexam-1.0.0.jar`. Dự án dùng
`exec-maven-plugin` để chạy cùng đầy đủ dependency.

## Chạy ứng dụng

```bash
mvn exec:java
```

Mở `http://localhost:8080`.

Các biến môi trường:

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `DATABASE_URL` | (trống) | Chuỗi kết nối Postgres/Neon; có biến này thì không dùng SQLite |
| `SMARTEXAM_PORT` / `PORT` | `8080` | Cổng HTTP (`SMARTEXAM_PORT` được ưu tiên; Render cấp `PORT`) |
| `SMARTEXAM_DB` | `smartexam.db` | Đường dẫn SQLite (khi không có `DATABASE_URL`) |
| `SMARTEXAM_DB_POOL` | `5` | Số kết nối tối đa tới Postgres |
| `SMARTEXAM_ADMIN_PASSWORD` | `admin123` | Mật khẩu Admin khi DB được tạo lần đầu; với Postgres bắt buộc ≥ 8 ký tự và khác `admin123` |

Ví dụ chạy ở cổng khác với DB riêng:

```bash
SMARTEXAM_PORT=9090 SMARTEXAM_DB=data/demo.db mvn exec:java
```

Tài khoản mặc định:

- Admin: `admin` / `admin123`.
- Student: tự đăng ký ở trang đăng nhập (tên đăng nhập không phân biệt hoa/thường).

`SMARTEXAM_ADMIN_PASSWORD` chỉ có tác dụng khi bảng người dùng chưa có dữ liệu.

## Các bước tạo và phát hành đề

1. Đăng nhập bằng tài khoản Admin.
2. Mở **Ngân hàng**.
3. Chọn **Nhập câu hỏi**, tải file `.json` (khuyến nghị) hoặc `.txt` cũ, hoặc dán nội dung chuẩn.
4. Kiểm tra các câu `PENDING`, sửa nội dung nếu cần và bấm **Duyệt**.
5. Mở **Tạo đề** trên thanh điều hướng.
6. Chọn loại đề, số câu, thời gian, chiến lược (Ngẫu nhiên / Theo chương / Cân bằng độ khó / Phần yếu), các chủ đề (nhiều chủ đề, có nút Chọn tất cả / Bỏ chọn hết), khoảng độ khó 1–10 và tag. "Theo chương" chia đều số câu cho các chủ đề đã chọn; "Cân bằng" bám tỷ lệ độ khó dễ/vừa/khó 35/50/15. Xem [`difficulty.md`](difficulty.md).
7. Bấm **Tạo đề**. Đề được lưu và phát hành ngay cho Student.
8. Mở **Đề thi** để xem trước đề vừa tạo.

Tỷ lệ sinh đề mặc định là 65% MCQ và 35% Đúng/Sai, tùy theo số câu đã duyệt
đáp ứng bộ lọc. Mỗi câu có độ khó 1–10 (xem [`difficulty.md`](difficulty.md)); có thể lọc theo khoảng độ khó khi tạo đề và trong trang **Ngân hàng**.

Ngân hàng và dữ liệu mẫu:

- `data/banks/IT3100-oop/IT3100-oop.json`: 87 câu OOP (51 MCQ + 36 Đúng/Sai), ngân hàng chính và nguồn của 10 đề cuối kỳ.
- `data/banks/IT3100-oop/04-12.json`: 33 câu bổ sung (đề 20241, 20221, 20232, bài tập tổng hợp) đã rà soát và dựng lại từ bản trích thô và PDF gốc; nhập ở trạng thái chờ duyệt.
  Xem [`import-04-12.md`](import-04-12.md).
- `data/banks/IT3080/*.json`: 234 câu Mạng máy tính (cuối kỳ 20241 và ba ngân hàng).
- `data/samples/oop_midterm_20.json` (20 câu) và `data/samples/oop_source_bank_60.json` (60 câu chuẩn hóa từ DOCX/PDF trong
  `data/OOP Tests/`): dữ liệu mẫu cũ; `tools/build_oop_bank.js` tái tạo file 60 câu.
- Tạo 10 đề cuối kỳ OOP một lần bằng `tools\make_exams.cmd` (xem [`deploy.md`](deploy.md) mục 3).

## Các bước làm đề

1. Đăng nhập bằng tài khoản Student (tự đăng ký ở trang đăng nhập).
2. Mở **Đề thi** trên thanh điều hướng.
3. Chọn **Ôn tập** (không tính giờ, bấm **Kiểm tra** để xem đúng/sai ngay) hoặc **Thi** (tính giờ và điểm).
4. Trả lời; ở chế độ Thi theo dõi đồng hồ và bấm **Nộp bài**. Bấm **☆ Đánh dấu để làm lại** ở câu muốn xem lại.
5. Xem điểm và lần lượt mở khóa **Phân tích → Hint → Suy nghĩ → Lời giải**.
   Mỗi bước chỉ khả dụng sau khi bước bên trái đã được mở.
6. Sau khi đã nộp, dùng **Xem kết quả** hoặc **Làm lại** từ danh sách đề.

Câu làm sai hoặc đã đánh dấu vào mục **Cần làm lại**; làm lại đúng (và không còn đánh dấu) thì câu rời khỏi mục đó.

Student không thể mở Ngân hàng câu hỏi hoặc gọi API tạo đề. Backend trả `403`
cho các thao tác không đúng quyền.

## Nhập câu hỏi

- Dung lượng file tối đa: 2 MB.
- Định dạng khuyến nghị: JSON v2. Định dạng dòng-lệnh TXT v2 cũ vẫn được đọc để tương thích
  ngược (cùng một bộ kiểm tra, cùng kết quả), nhưng không còn tài liệu đặc tả riêng.
- Câu hợp lệ được lưu ngay cả khi file có câu khác bị lỗi; lỗi báo kèm **vị trí và mã lỗi**.
- Câu mới luôn ở trạng thái `PENDING`; chỉ câu `APPROVED` được dùng để tạo đề.
- Nhiều môn học: mỗi môn có mã (`IT3100`, `MAT101`...); JSON chọn môn bằng field `course`
  (TXT cũ dùng chỉ thị `#COURSE:`).
- Câu hỏi có code: đặt khối ```` ``` ```` ngay trong chuỗi nội dung.
- Nhập lại cùng một file là an toàn: câu có `id` được cập nhật tại chỗ, câu trùng nội dung bị bỏ qua.
- Admin bấm **Kiểm tra trước (không lưu)** để xem báo cáo mà không ghi DB.
- Kiểm tra cả thư mục bằng một lệnh trước khi nhập: `tools/check_bank.sh data/samples`
  (Windows: `tools\check_bank.cmd data\samples`). Xem [`txt_format.md`](txt_format.md) §9.
- Quy chuẩn JSON v2 đầy đủ và bảng mã lỗi: [`txt_format.md`](txt_format.md).
- Đặc tả và kiến trúc: [`plan.md`](plan.md).

## Lưu trữ dữ liệu

- `smartexam.db`: SQLite lưu tài khoản, môn học, topic, tag, câu hỏi, đáp án,
  đề đã phát hành, lượt làm và điểm. Khi khởi động, ứng dụng tự nâng cấp DB cũ
  (thêm mã môn, ID/nguồn/hash của câu hỏi, topic duy nhất theo môn) mà không mất dữ liệu;
  nên sao lưu `smartexam.db` trước lần chạy đầu tiên sau khi cập nhật.
- `data/materials/`: bản sao nguyên liệu TXT/JSON do Admin upload.
- Phiên đăng nhập: bảng `sessions` trong DB (lưu băm SHA-256 của token, hạn 12 giờ), nên restart server không bắt đăng nhập lại.
- Hạn giờ làm bài: server giữ (`attempts.expires_at`); trình duyệt chỉ hiển thị đồng hồ.
- Tập "Câu hỏi cần làm lại": bảng `user_question_state` (câu đánh dấu hoặc làm sai, theo từng người dùng).
- Khi dùng Postgres/Neon, toàn bộ dữ liệu trên nằm ở Neon; ổ đĩa của Render chỉ là tạm.

Khi sao lưu SQLite, nên dừng server rồi sao chép `smartexam.db` cùng thư mục `data/materials/`.

## Cấu trúc dự án

```text
src/main/java/com/smartexam/
  model/      Các lớp User, Question, Exam, Attempt...
  dao/        Truy cập SQLite/Postgres, transaction, phiên đăng nhập, tập làm lại
  service/    Import, Strategy sinh đề (Random/Topic/Balanced/Weakness), chấm điểm, ReviewService, gợi ý
  web/        HttpServer, router, session cookie và handler
  util/       JSON, hash mật khẩu và validation
src/main/resources/schema.sql, schema-postgres.sql
src/main/java/com/smartexam/tools/CheckBank.java   Lệnh kiểm tra ngân hàng câu hỏi
src/main/java/com/smartexam/tools/MakeExams.java   Nhập ngân hàng và tạo đề hàng loạt
src/test/java/                 Unit, integration và bộ test "vàng" của giao thức nhập
src/test/resources/bank/       File TXT/JSON mẫu đúng/sai + bank_tests.json (kết quả mong đợi)
public/                        8 màn hình web
tools/                         run.cmd, make_exams.cmd/.sh, check_bank.sh/.cmd, build_oop_bank.js
data/banks/                    Ngân hàng câu hỏi JSON theo môn
data/materials/                Bản sao file Admin đã upload
data/samples/                  Dữ liệu mẫu TXT/JSON
Dockerfile                     Image triển khai Render
neon.env                       Biến môi trường cục bộ (không commit)
smartexam.db                   Database SQLite tạo tự động khi chạy
```

## API chính

| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| `POST` | `/api/login`, `/api/register`, `/api/logout` | Guest/User | Xác thực |
| `GET` | `/api/exams` | User | Danh sách toàn bộ đề do Admin tạo |
| `POST` | `/api/exams/generate` | Admin | Tạo và phát hành đề (`strategy` RANDOM/TOPIC/BALANCED/WEAKNESS, `topicIds`, `minDifficulty`, `maxDifficulty`, `title` tùy chọn) |
| `PUT` | `/api/exams/:id/regenerate` | Admin sở hữu | Tạo lại câu của đề chưa có lượt nộp |
| `GET` | `/api/exams/:id` | User | Lấy đề không kèm đáp án |
| `POST` | `/api/attempts/start` | Student | Bắt đầu hoặc tiếp tục lượt thi, trả hạn nộp |
| `POST` | `/api/attempts` | Student | Nộp và chấm bài |
| `POST` | `/api/practice/check` | Student | Chấm một câu ở chế độ ôn tập |
| `GET` | `/api/review-set` | Student | Danh sách câu cần làm lại |
| `PUT` | `/api/review-set/:questionId` | Student | Đánh dấu hoặc bỏ đánh dấu một câu |
| `GET` | `/api/questions` | Admin | Quản lý ngân hàng câu hỏi |
| `POST` | `/api/materials/upload` | Admin | Upload và import TXT/JSON (`?dryRun=true` để chỉ kiểm tra) |
| `POST` | `/api/questions/validate` | Admin | Kiểm tra nội dung dán vào, không ghi DB |
| `POST` | `/api/questions/approve` | Admin | Duyệt hàng loạt `{"ids":[...]}` (chỉ đổi câu đang `PENDING`) |

`GET /api/exams/:id` không trả đáp án. Đáp án và tutorial chỉ được trả sau khi
Student nộp bài hoặc mở một kết quả thuộc quyền truy cập của mình.
