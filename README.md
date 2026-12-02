# SmartExam

Website quản lý và làm đề thi OOP (IT3100). Backend Java 17, `HttpServer`, SQLite, Gson; frontend HTML/CSS/JavaScript thuần.

## 📂 Tài liệu dự án (thư mục `docs/`)

Tất cả file mô tả, tổng hợp và hướng dẫn đã được gom vào thư mục [`docs/`](./docs):

| File | Nội dung |
|------|----------|
| [`README.md`](./docs/README.md) | Hướng dẫn chạy dự án, phân quyền, yêu cầu, API chính |
| [`PROJECT_SUMMARY.md`](./docs/PROJECT_SUMMARY.md) | Tổng hợp thông tin dự án (cấu trúc, tính năng, API, OOP) |
| [`plan.md`](./docs/plan.md) | Đặc tả và kiến trúc chi tiết |
| [`txt_format.md`](./docs/txt_format.md) | Quy chuẩn TXT/JSON và bảng mã lỗi nhập câu hỏi |
| [`sample-architecture-structure.md`](./docs/sample-architecture-structure.md) | Đề xuất thiết kế OOP cho BTL (4 trụ cột, design pattern, refactoring) |

## 🚀 Chạy nhanh

Cần **JDK 17** và **Maven 3.9+** (kiểm tra bằng `java -version` và `mvn -v`; `mvn -v` phải báo `Java version: 17…`). Chạy lệnh trong thư mục `HUST-OOP-PROJECT`.

```bash
mvn clean test
mvn exec:java
```

> ⚠️ **Dự án dùng JDK 17.** `pom.xml` biên dịch cho Java 17 (`maven.compiler.source/target = 17`). Nếu VS Code (tiện ích *Java upgrade / App Modernization* của GitHub Copilot) hỏi **"Upgrade Java"** hoặc đề nghị nâng lên Java 21/25, hãy **bỏ qua**: tiện ích sẽ tự sửa `pom.xml` và tài liệu sang bản mới, trong khi máy của nhóm chỉ có JDK 17 nên dự án sẽ không biên dịch được. Nếu lỡ bấm, khôi phục bằng `git checkout -- pom.xml README.md docs/`.
Mở trình duyệt tại `http://localhost:8080`.

Tài khoản mặc định: `admin` / `admin123` (Admin), `student` / `student123` (Student).

Lần chạy đầu tiên, app tự tạo `smartexam.db` bằng cách chép từ DB mẫu `data/demo/smartexam.sample.db`. Muốn quay về dữ liệu demo ban đầu: dừng server, xoá `smartexam.db`, rồi chạy lại.

Xem chi tiết tại [`docs/README.md`](./docs/README.md).

## 🗄️ Cập nhật mới: dữ liệu và CSDL (Phần B)

**Trước đây:** file `smartexam.db` nằm trong git, nhưng app lại ghi vào file này mỗi lần chạy. Chỉ cần làm thử một bài là file đã thay đổi, rất dễ bị commit nhầm và xung đột giữa các thành viên.

**Bây giờ** có 2 file tách biệt:

| File | Có trong git? | Vai trò |
|---|---|---|
| `data/demo/smartexam.sample.db` | Có | **DB mẫu**: dữ liệu demo chung của nhóm. App không bao giờ ghi vào |
| `smartexam.db` | Không (`.gitignore`) | **DB đang chạy**: mỗi người một bản, tự chép từ DB mẫu khi chưa có |

Các thay đổi khác:
- **DB mẫu đã được làm sạch:** nâng lên schema mới nhất, xoá đề rác do tài khoản sinh viên tạo, sửa đường dẫn học liệu trỏ tới file có thật.
- **DB hoàn toàn mới** (không có file mẫu) cũng có sẵn tài khoản `student` / `student123`.
- **Ngân hàng câu OOP:** thêm 44 câu cho các chương còn thiếu (Tổng quan, Generic, Exception, JavaFX, Biểu đồ lớp…). Giờ chương nào cũng có ít nhất 8 câu, và 124 câu OOP đều có mã `id` để sửa bằng cách nhập lại file.
- **Dựng lại DB mẫu bằng một lệnh** `BuildSampleDb`, xem [`docs/README.md`](./docs/README.md#cập-nhật-db-mẫu).

> ⚠️ **Khi `git pull` bản cập nhật này**, git sẽ xoá file `smartexam.db` trên máy bạn (vì file không còn trong git). Nếu trong đó có dữ liệu riêng muốn giữ, hãy chép ra chỗ khác **trước khi pull**, rồi chép lại sau.

## 🎯 Cập nhật mới: đề cá nhân theo phần yếu (Hướng B)

**Trước đây:** chiến lược tạo đề "Phần yếu" (`WEAKNESS`) dựa trên lịch sử làm bài của **chính Admin**, vì Admin là người bấm tạo đề. Đề sinh ra vì vậy không phản ánh điểm yếu của sinh viên nào cả.

**Bây giờ:** Admin chọn **một sinh viên cụ thể**, hệ thống sinh đề **tập trung vào các chủ đề sinh viên đó còn yếu**.

### Cách dùng

1. Vào **Tổng quan**. Admin thấy bảng sinh viên, gồm số lượt làm bài và chủ đề yếu nhất của từng người.
2. Bấm **Tạo đề phần yếu** ở dòng của sinh viên. Trang Tạo đề hiện mức thành thạo theo từng chủ đề của sinh viên đó.
3. Tạo đề. Đề có nhãn **"Riêng · tên sinh viên"**.

### Quy tắc

- **Chỉ sinh viên được giao và Admin nhìn thấy đề riêng.** Sinh viên khác không thấy đề trong danh sách. Nếu mở thẳng đường link thì nhận lỗi `403`.
- **Chủ đề càng yếu thì càng nhiều câu.** Số câu được chia theo mức độ yếu của từng chủ đề, không dồn hết vào chủ đề yếu nhất.
- **Chủ đề sinh viên chưa làm câu nào** được tính ở mức trung bình (50%), nên đề không bị lệch về những phần sinh viên chưa thử.
- **Sinh viên chưa làm bài nào** thì báo lỗi `400` kèm gợi ý dùng chiến lược Ngẫu nhiên, thay vì âm thầm đổi chiến lược.
- **Mọi chiến lược đều giao riêng được** cho một sinh viên. Riêng "Phần yếu" thì bắt buộc phải chọn sinh viên.
- **Tạo lại đề** vẫn giữ nguyên sinh viên được giao, chỉ chọn lại câu hỏi theo dữ liệu mới nhất.

### Điểm OOP minh họa (dùng khi thuyết trình)

| Thành phần | Nội dung môn học |
|---|---|
| `ExamAudience` (trừu tượng) với hai lớp con `PublicAudience` (đề chung) và `PrivateAudience` (đề riêng) | Trừu tượng hóa, kế thừa, đa hình |
| `Admin` / `Student` ghi đè `canTakeExams()` và `canManageExams()` thay cho so sánh chuỗi `role` | Ghi đè phương thức, đa hình |
| Cây ngoại lệ `SmartExamException`: mỗi lớp con tự trả mã HTTP của mình | Ngoại lệ tự định nghĩa (Bài 10) |
| `QuotaAllocator`: chia số câu theo trọng số | Phương thức generic (Bài 9) |

CSDL có thêm cột `exams.target_student_id`, tự thêm khi khởi động, dữ liệu cũ không mất. Các đề cũ vẫn là đề chung.

## 🛠️ Cập nhật mới: sửa lỗi Phần A (12/2026)

Bản cập nhật sửa các lỗi trong **Phần A — Mã nguồn** của báo cáo kiểm tra dự án, chia làm 3 bước.

### Bước 1 — Hết lỗi 500 khi gửi dữ liệu sai

- Gửi thiếu trường, ví dụ đăng nhập mà quên `password`: trước đây server báo `500 Lỗi máy chủ`. Giờ trả `400 "Thiếu trường bắt buộc: password"`.
- Mở `/api/exams/abc`: trước đây hiện câu lỗi của Java (`For input string…`). Giờ trả `400 "ID không hợp lệ"`.
- Các lớp ngoại lệ đã có `serialVersionUID`, khi biên dịch không còn cảnh báo `[serial]`.

### Bước 2 — Xoá dữ liệu an toàn, đề thi đúng môn

- **Xoá câu hỏi, topic hoặc môn học đang được đề thi dùng** giờ nhận `409` kèm lý do rõ ràng, ví dụ *"Câu hỏi đang nằm trong 2 đề, không thể xoá"*. Trước đây server báo lỗi 500. Dữ liệu chưa được đề nào dùng vẫn xoá bình thường.
- **Mỗi đề chỉ thuộc một môn.** Trang *Tạo đề* có thêm ô **Môn học**, danh sách chủ đề chỉ hiện chủ đề của môn đã chọn. Cách tạo đề từng bước xem [`docs/README.md`](./docs/README.md#các-bước-tạo-và-phát-hành-đề). Trước đây đề có thể trộn câu OOP với câu Mạng máy tính.

### Bước 3 — Quy trình làm bài chặt chẽ hơn

- **Server tự tính giờ.** Khi sinh viên bấm làm bài, trang gọi `POST /api/exams/:id/start` để server ghi giờ bắt đầu và tính hạn chót. Nộp sau hạn chót (cho phép trễ 30 giây) thì bị từ chối với `"Đã hết giờ làm bài"`. Tải lại trang không làm đồng hồ chạy lại từ đầu.
- **Luật làm bài theo loại đề** (mẫu Strategy `AttemptPolicy`):

  | Loại đề | Số lượt | Xem đáp án sau khi nộp | Điểm ở danh sách đề |
  |---|---|---|---|
  | Ôn tập (`MIXED`) – luyện tập | Không giới hạn | Có | Điểm cao nhất |
  | Giữa kỳ / Cuối kỳ (`MIDTERM`/`FINAL`) – thi | **1 lượt** | Không, chỉ thấy điểm | Điểm của lượt đó |

- **Không sửa được câu hỏi đã có sinh viên làm** (`409`), để trang xem lại bài không lệch với điểm đã chấm.

### Ghi chú cho người dùng API

- **Phải gọi `start` trước khi nộp.** Gọi `POST /api/attempts` khi chưa bắt đầu làm bài sẽ nhận `400`.
- Thêm 3 ngoại lệ, đều trả `409`: `ResourceInUseException`, `ExamTimeExpiredException`, `AttemptLimitException`.
- Bộ test tăng từ 70 lên **83 ca, tất cả đều đạt**. Hai lớp test mới là `ExamLifecycleTest` (quy trình làm bài) và `ApiErrorHandlingTest` (gọi HTTP thật).