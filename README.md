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
| `SMARTEXAM_PORT` | `8080` | Cổng HTTP |
| `SMARTEXAM_DB` | `smartexam.db` | Đường dẫn SQLite |
| `SMARTEXAM_ADMIN_PASSWORD` | `admin123` | Mật khẩu Admin khi DB được tạo lần đầu |

Ví dụ chạy ở cổng khác với DB riêng:

```bash
SMARTEXAM_PORT=9090 SMARTEXAM_DB=data/demo.db mvn exec:java
```

Tài khoản mặc định:

- Admin: `admin` / `admin123`.
- Student mẫu: `student` / `student123` trong DB demo hiện tại.

`SMARTEXAM_ADMIN_PASSWORD` chỉ có tác dụng khi bảng người dùng chưa có dữ liệu.

## Các bước tạo và phát hành đề

1. Đăng nhập bằng tài khoản Admin.
2. Mở **Ngân hàng**.
3. Chọn **Nhập câu hỏi**, tải file `.txt`/`.json` hoặc dán nội dung chuẩn.
4. Kiểm tra các câu `PENDING`, sửa nội dung nếu cần và bấm **Duyệt**.
5. Mở **Tạo đề** trên thanh điều hướng.
6. Chọn loại đề, số câu, thời gian, chiến lược, topic và tag.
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
- Định dạng hỗ trợ: TXT v1.1 và JSON chuẩn.
- Câu hợp lệ được lưu ngay cả khi file có block khác bị lỗi.
- Câu mới luôn ở trạng thái `PENDING`; chỉ câu `APPROVED` được dùng để tạo đề.
- Quy chuẩn TXT đầy đủ: [`txt_format.md`](txt_format.md).
- Đặc tả và kiến trúc: [`plan.md`](plan.md).

## Lưu trữ dữ liệu

- `smartexam.db`: SQLite lưu tài khoản, môn học, topic, tag, câu hỏi, đáp án,
  đề đã phát hành, lượt làm và điểm.
- `data/materials/`: bản sao nguyên liệu TXT/JSON do Admin upload.
- Session đăng nhập: lưu trong RAM của tiến trình Java, hết khi server restart
  hoặc sau 12 giờ.
- Hạn giờ đang làm bài: lưu tạm trong `sessionStorage` của trình duyệt.

Restart ứng dụng không làm mất SQLite hay file upload, nhưng người dùng phải
đăng nhập lại. Khi sao lưu, nên dừng server rồi sao chép `smartexam.db` cùng
thư mục `data/materials/`.

## Cấu trúc dự án

```text
src/main/java/com/smartexam/
  model/      Các lớp User, Question, Exam, Attempt...
  dao/        Truy cập SQLite và transaction
  service/    Import, Strategy sinh đề, chấm điểm, gợi ý
  web/        HttpServer, router, session cookie và handler
  util/       JSON, hash mật khẩu và validation
src/main/resources/schema.sql
src/test/java/                 Unit và integration tests
public/                        8 màn hình web
data/materials/                Bản sao file Admin đã upload
data/samples/                  Dữ liệu mẫu TXT/JSON
smartexam.db                   Database tạo tự động khi chạy
```

## API chính

| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| `POST` | `/api/login`, `/api/register`, `/api/logout` | Guest/User | Xác thực |
| `GET` | `/api/exams` | User | Danh sách toàn bộ đề do Admin tạo |
| `POST` | `/api/exams/generate` | Admin | Tạo và phát hành đề |
| `PUT` | `/api/exams/:id/regenerate` | Admin sở hữu | Tạo lại câu của đề chưa có lượt nộp |
| `GET` | `/api/exams/:id` | User | Lấy đề không kèm đáp án |
| `POST` | `/api/attempts` | Student | Nộp và chấm bài |
| `GET` | `/api/questions` | Admin | Quản lý ngân hàng câu hỏi |
| `POST` | `/api/materials/upload` | Admin | Upload và import TXT/JSON |

`GET /api/exams/:id` không trả đáp án. Đáp án và tutorial chỉ được trả sau khi
Student nộp bài hoặc mở một kết quả thuộc quyền truy cập của mình.
