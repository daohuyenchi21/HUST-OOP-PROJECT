# SmartExam

SmartExam là website quản lý và làm đề OOP IT3100. Backend dùng Java 17,
`HttpServer`, SQLite và Gson; frontend dùng HTML/CSS/JavaScript thuần.

## Phân quyền

| Chức năng | Admin | Student |
|---|---:|---:|
| Quản lý môn học, topic và tag | Có | Chỉ xem |
| Nhập, sửa, duyệt ngân hàng câu hỏi | Có | Không |
| Tạo và phát hành đề | Có | Không |
| Xem danh sách đề đã phát hành | Có | Có |
| Làm bài, nộp bài, xem kết quả | Không | Có |

Đề do Admin tạo được phát hành tự động và xuất hiện tại **Đề thi** đối với mọi
Student. Lượt làm và điểm số được lưu riêng theo từng Student.

## Yêu cầu

- **JDK 17.** Dự án biên dịch cho Java 17. JDK mới hơn vẫn build được, nhưng **không** đổi `pom.xml` sang 21/25.
- Maven 3.9 trở lên. `mvn -version` phải báo `Java version: 17…`; nếu báo `1.8` thì `JAVA_HOME` đang trỏ nhầm JDK 8.
- Cổng `8080` còn trống, hoặc cấu hình cổng khác bằng `SMARTEXAM_PORT`.

Kiểm tra môi trường:

```bash
java -version
mvn -version
```

> ⚠️ **Dự án dùng JDK 17.** `pom.xml` biên dịch cho Java 17 (`maven.compiler.source/target = 17`). Nếu VS Code (tiện ích *Java upgrade / App Modernization* của GitHub Copilot) hỏi **"Upgrade Java"** hoặc đề nghị nâng lên Java 21/25, hãy **bỏ qua**: tiện ích sẽ tự sửa `pom.xml` và tài liệu sang bản mới, trong khi máy của nhóm chỉ có JDK 17 nên dự án sẽ không biên dịch được. Nếu lỡ bấm, khôi phục bằng `git checkout -- pom.xml README.md docs/`.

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

Mở `s://localhost:8080`.

Các biến môi trường:

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `SMARTEXAM_PORT` | `8080` | Cổng HTTP |
| `SMARTEXAM_DB` | `smartexam.db` | Đường dẫn SQLite đang chạy |
| `SMARTEXAM_SAMPLE_DB` | `data/demo/smartexam.sample.db` | DB mẫu, được chép ra khi `SMARTEXAM_DB` chưa tồn tại |
| `SMARTEXAM_ADMIN_PASSWORD` | `admin123` | Mật khẩu Admin khi DB được tạo lần đầu |
| `SMARTEXAM_STUDENT_PASSWORD` | `student123` | Mật khẩu `student` khi DB được tạo lần đầu |

Ví dụ chạy ở cổng khác với DB riêng:

```bash
SMARTEXAM_PORT=9090 SMARTEXAM_DB=data/demo.db mvn exec:java
```

Tài khoản mặc định:

- Admin: `admin` / `admin123`.
- Student mẫu: `student` / `student123`. Có sẵn trong DB mẫu, và cũng được tạo khi DB hoàn toàn mới.

`SMARTEXAM_ADMIN_PASSWORD` và `SMARTEXAM_STUDENT_PASSWORD` chỉ có tác dụng khi bảng người dùng chưa có dữ liệu.

## Các bước tạo và phát hành đề

1. Đăng nhập bằng tài khoản Admin.
2. Mở **Ngân hàng**.
3. Chọn **Nhập câu hỏi**, tải file `.txt`/`.json` hoặc dán nội dung chuẩn.
4. Kiểm tra các câu `PENDING`, sửa nội dung nếu cần và bấm **Duyệt**.
5. Mở **Tạo đề** trên thanh điều hướng.
6. Chọn **môn học** trước. Danh sách topic bên dưới chỉ hiện topic của môn đó, và mỗi đề chỉ lấy câu của một môn.
   Sau đó chọn loại đề, số câu, thời gian, chiến lược, topic và tag. Bỏ trống topic thì hệ thống lấy các topic mặc định của môn theo loại đề.
7. Bấm **Tạo đề**. Đề được lưu và phát hành ngay cho Student.
8. Mở **Đề thi** để xem trước đề vừa tạo.

Tỷ lệ sinh đề mặc định là 65% MCQ và 35% Đúng/Sai, tùy theo số câu đã duyệt
đáp ứng bộ lọc. Dữ liệu mẫu hiện có tổng cộng 80 câu:

- `data/samples/oop_midterm_20.json`: 20 câu ban đầu.
- `data/samples/oop_source_bank_60.json`: 60 câu chuẩn hóa từ DOCX/PDF trong
  `data/OOP Tests/`.
- `tools/build_oop_bank.js`: script tái tạo có kiểm tra đủ 60 câu cho file trên.

## Các bước làm đề

1. Đăng nhập bằng tài khoản Student.
2. Mở **Đề thi** trên thanh điều hướng.
3. Chọn **Làm bài** ở đề muốn làm.
4. Trả lời, theo dõi đồng hồ và bấm **Nộp bài**.
5. Xem điểm và lần lượt mở khóa **Phân tích → Hint → Suy nghĩ → Lời giải**.
   Mỗi bước chỉ khả dụng sau khi bước bên trái đã được mở.
6. Sau khi đã nộp, dùng **Xem kết quả** hoặc **Làm lại** từ danh sách đề.

Student không thể mở Ngân hàng câu hỏi hoặc gọi API tạo đề. Backend trả `403`
cho các thao tác không đúng quyền.

## Nhập câu hỏi

- Dung lượng file tối đa: 2 MB.
- Định dạng hỗ trợ: TXT v2 và JSON v2 (cùng một bộ kiểm tra, cùng kết quả).
- Câu hợp lệ được lưu ngay cả khi file có block khác bị lỗi; lỗi báo kèm **số dòng và mã lỗi**.
- Câu mới luôn ở trạng thái `PENDING`; chỉ câu `APPROVED` được dùng để tạo đề.
- Nhiều môn học: mỗi môn có mã (`IT3100`, `MAT101`...), file chọn môn bằng `#COURSE:`.
- Câu hỏi có code: đặt code trong khối ```` ``` ````, giữ nguyên xuống dòng và thụt lề.
- Nhập lại cùng một file là an toàn: câu có `ID` được cập nhật tại chỗ, câu trùng nội dung bị bỏ qua.
- Admin bấm **Kiểm tra trước (không lưu)** để xem báo cáo mà không ghi DB.
- Kiểm tra cả thư mục bằng một lệnh trước khi nhập: `tools/check_bank.sh data/samples`
  (Windows: `tools\check_bank.cmd data\samples`). Xem [`txt_format.md`](txt_format.md) §9.
- Quy chuẩn TXT/JSON đầy đủ và bảng mã lỗi: [`txt_format.md`](txt_format.md).
- Đặc tả và kiến trúc: [`plan.md`](plan.md).

## Lưu trữ dữ liệu

- `data/demo/smartexam.sample.db`: **DB mẫu**, có trong git, app không bao giờ ghi vào.
  Khi chưa có `smartexam.db`, app tự chép file này ra. Muốn quay về dữ liệu demo:
  dừng server, xoá `smartexam.db`, rồi chạy lại.
- `smartexam.db`: **DB đang chạy**, nằm trong `.gitignore`, mỗi người một bản. Lưu tài khoản,
  môn học, topic, tag, câu hỏi, đáp án, đề đã phát hành, lượt làm và điểm. Khi khởi động, ứng dụng tự nâng cấp DB cũ
  (thêm mã môn, ID/nguồn/hash của câu hỏi, topic duy nhất theo môn) mà không mất dữ liệu;
  nên sao lưu `smartexam.db` trước lần chạy đầu tiên sau khi cập nhật.
- `data/materials/`: bản sao nguyên liệu TXT/JSON do Admin upload.
- Session đăng nhập: lưu trong RAM của tiến trình Java, hết khi server restart
  hoặc sau 12 giờ.
- Hạn giờ làm bài: server lưu giờ bắt đầu của lượt làm trong bảng `attempts` (gọi `POST /api/exams/:id/start`), nên tải lại trang không làm đồng hồ chạy lại.

Restart ứng dụng không làm mất SQLite hay file upload, nhưng người dùng phải
đăng nhập lại. Khi sao lưu, nên dừng server rồi sao chép `smartexam.db` cùng
thư mục `data/materials/`.

### Cập nhật DB mẫu

DB mẫu được dựng lại bằng một lệnh, chạy lại nhiều lần vẫn an toàn:

```bash
mvn -q compile exec:java -Dexec.mainClass=com.smartexam.tools.BuildSampleDb
```

Lệnh này nâng schema lên phiên bản mới nhất, chạy `data/demo/cleanup.sql`, gắn mã cho câu OOP cũ,
nhập và duyệt các file trong `data/banks/IT3100/`, rồi thu gọn file. Muốn thêm câu hỏi vào DB mẫu,
hãy thêm file vào `data/banks/IT3100/` (mỗi câu có `id`) rồi chạy lại lệnh, thay vì sửa trực tiếp DB.

## Cấu trúc dự án

```text
src/main/java/com/smartexam/
  model/      Các lớp User, Question, Exam, Attempt...
  dao/        Truy cập SQLite và transaction
  service/    Import, Strategy sinh đề, chấm điểm, gợi ý
  web/        HttpServer, router, session cookie và handler
  util/       JSON, hash mật khẩu và validation
src/main/resources/schema.sql
src/main/java/com/smartexam/tools/CheckBank.java   Lệnh kiểm tra ngân hàng câu hỏi
src/main/java/com/smartexam/tools/BuildSampleDb.java  Lệnh dựng lại DB mẫu
src/test/java/                 Unit, integration và bộ test "vàng" của giao thức nhập
src/test/resources/bank/       File TXT/JSON mẫu đúng/sai + bank_tests.json (kết quả mong đợi)
public/                        8 màn hình web
tools/                         check_bank.sh/.cmd, build_oop_bank.js, build_oop_extra_bank.js
data/materials/                Bản sao file Admin đã upload
data/samples/                  Dữ liệu mẫu TXT/JSON (80 câu OOP gốc, có id)
data/banks/                    Ngân hàng câu theo môn (IT3080, IT3100)
data/demo/                     DB mẫu smartexam.sample.db và cleanup.sql
smartexam.db                   DB đang chạy, tự chép từ DB mẫu (không commit)
```

## API chính

| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| `POST` | `/api/login`, `/api/register`, `/api/logout` | Guest/User | Xác thực |
| `GET` | `/api/exams` | User | Đề người dùng được thấy: Admin thấy tất cả, Student thấy đề chung và đề riêng của mình |
| `POST` | `/api/exams/generate` | Admin | Tạo và phát hành đề; `courseId` chọn môn (xem bên dưới); `targetStudentId` (tùy chọn) giao đề riêng, bắt buộc với `strategy: WEAKNESS` |
| `GET` | `/api/students` | Admin | Danh sách sinh viên, số lượt làm và topic yếu nhất |
| `GET` | `/api/stats/:studentId` | Chủ tài khoản/Admin | Mastery theo topic và tag |
| `PUT` | `/api/exams/:id/regenerate` | Admin sở hữu | Tạo lại câu của đề chưa có lượt nộp |
| `GET` | `/api/exams/:id` | User | Lấy đề không kèm đáp án |
| `POST` | `/api/attempts` | Student | Nộp và chấm bài |
| `GET` | `/api/questions` | Admin | Quản lý ngân hàng câu hỏi |
| `POST` | `/api/materials/upload` | Admin | Upload và import TXT/JSON (`?dryRun=true` để chỉ kiểm tra) |
| `POST` | `/api/questions/validate` | Admin | Kiểm tra nội dung dán vào, không ghi DB |

Đề riêng (`exams.target_student_id`) chỉ sinh viên đích và Admin được xem, làm và nộp; người khác nhận `403`.

`GET /api/exams/:id` không trả đáp án. Đáp án và tutorial chỉ được trả sau khi
Student nộp bài hoặc mở một kết quả thuộc quyền truy cập của mình.

**Chọn môn khi tạo đề** (`POST /api/exams/generate`, cả `PUT /api/exams/:id/regenerate`). Mỗi đề chỉ thuộc một môn, server xác định môn theo thứ tự:

1. Có `courseId` → dùng môn đó. Môn không tồn tại hoặc chưa có topic → `400 "Môn học không tồn tại hoặc chưa có topic"`.
2. Không có `courseId` nhưng có `topicIds` → lấy môn của các topic. Topic thuộc nhiều môn khác nhau → `400`.
3. Không có cả hai → dùng môn duy nhất trong hệ thống. Có từ hai môn trở lên → `400 "Chọn môn học cho đề"`.

Gửi `topicIds` của môn khác với `courseId` cũng bị từ chối với `400`. Ví dụ:

```json
{ "courseId": 1, "count": 20, "examType": "MIDTERM", "strategy": "RANDOM", "topicIds": [], "tags": [] }
```
