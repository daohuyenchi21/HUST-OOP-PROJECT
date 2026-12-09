# Triển khai: Neon + Render

Kiến trúc: **một** dịch vụ Java trên Render phục vụ cả API lẫn giao diện (cùng origin, không cần CORS); dữ liệu nằm ở **Neon (Postgres)**.
Render Free có đĩa tạm nên không lưu gì quan trọng trên đó.

**Bản đang chạy:** <https://hust-oop-project.onrender.com/> (Render + Neon, vùng Singapore). Muốn dựng bản riêng thì làm theo thứ tự:
Neon (mục 1) → thử trên máy (mục 2) → nạp dữ liệu (mục 3) → Render (mục 4).

Biến môi trường và tài khoản: [`../reference/configuration.md`](../reference/configuration.md). Theo dõi dung lượng Neon: [`database.md`](database.md).

## 1. Neon: chỉ cần chuỗi kết nối

Ứng dụng chỉ cần một chuỗi kết nối, **không cần API key** và không dùng `neon init`/`neon deploy` (các lệnh đó dành cho app Node).

1. Tạo project trên [Neon](https://neon.com). Chọn vùng gần người dùng, ví dụ Singapore `ap-southeast-1`
   (vùng Mỹ chậm rõ khi dùng ở Việt Nam: nạp dữ liệu mất hơn 7 phút so với 79 giây ở Singapore). Neon không cho đổi vùng sau khi tạo.
2. Neon Console → **Connect** → bật **Connection pooling** → chép chuỗi
   `postgresql://user:pass@ep-xxx-pooler.region.aws.neon.tech/neondb?sslmode=require`.
3. Tạo file `neon.env` ở thư mục gốc (đã `.gitignore`; **không commit, không gửi lên chat**):

   ```properties
   DATABASE_URL=postgresql://USER:PASSWORD@ep-xxx-pooler.REGION.aws.neon.tech/neondb?sslmode=require
   SMARTEXAM_ADMIN_PASSWORD=mat-khau-it-nhat-8-ky-tu
   ```

Bảng tự được tạo ở lần chạy đầu (`schema-postgres.sql`) và tài khoản `admin` được seed với mật khẩu trên. Với Postgres, app từ chối khởi động nếu
mật khẩu thiếu, ngắn hơn 8 ký tự hoặc là `admin123`. Neon Free tự ngủ khi rảnh và thức dậy ở truy vấn kế tiếp (chậm khoảng 0,5–2 giây).

## 2. Chạy thử trên máy với Neon

Trên Windows, `tools\run.cmd` tự đọc `neon.env` và in `Dang dung NEON Postgres` khi đã nối đúng Neon. Không có `DATABASE_URL` thì chạy bằng `smartexam.db` (SQLite).

Dạng thủ công:

```powershell
$env:DATABASE_URL = "postgresql://...-pooler...?sslmode=require"
$env:SMARTEXAM_ADMIN_PASSWORD = "mat-khau-manh-it-nhat-8-ky-tu"
mvn exec:java
```

## 3. Nạp ngân hàng và tạo 10 đề cuối kỳ lên Neon

Chạy từ máy bạn (đọc `DATABASE_URL` trong `neon.env`). Công cụ nhập ngân hàng, duyệt câu vừa nhập rồi tạo đề; chạy lại an toàn (đề đã có thì bỏ qua):

```powershell
tools\make_exams.cmd --import data\banks\IT3100-oop\IT3100-oop.json --approve-imported --exams 10 --count 30 --minutes 45
```

Kết quả: 87 câu IT3100 (51 MCQ + 36 Đúng/Sai) đã duyệt và 10 đề "Cuối kỳ OOP · Đề 01..10", mỗi đề 30 câu (20 MCQ + 10 Đúng/Sai), 45 phút.
Bộ chọn ưu tiên câu đã dùng ít nhất, rải đều các chủ đề và bám tỷ lệ độ khó khoảng 35% dễ / 50% vừa / 15% khó; mỗi lần chạy in ra số câu theo độ khó,
theo chủ đề và mức trùng giữa các đề.

Tham số: `--db`, `--course`, `--import` (lặp lại được), `--approve-imported`, `--exams`, `--count`, `--minutes`, `--prefix`, `--seed`.
Trên Linux/macOS dùng `tools/make_exams.sh`. Kiểm tra định dạng file trước khi nhập: `tools\check_bank.cmd <file hoặc thư mục>`
([`../reference/question-format.md`](../reference/question-format.md)). Nhập thêm ngân hàng khác bằng `--import file.json` hoặc bằng giao diện **Ngân hàng**
([`../guides/admin-guide.md`](../guides/admin-guide.md)).

## 4. Render

1. Render → **New → Web Service** → kết nối repo GitHub, chọn nhánh `main`.
2. **Runtime:** Docker (dùng `Dockerfile` ở thư mục gốc). **Region:** cùng vùng với Neon (Singapore).
3. **Environment Variables:** `DATABASE_URL` (chuỗi pooled của Neon) và `SMARTEXAM_ADMIN_PASSWORD` (cùng giá trị như `neon.env`; Render không đọc file này).
   `PORT` do Render tự cấp, app đã đọc sẵn.
4. **Create Web Service.** Build xong Render cấp địa chỉ công khai.

Đăng nhập Admin bằng `admin` và mật khẩu đặt ở `SMARTEXAM_ADMIN_PASSWORD`; học viên tự đăng ký. Mọi dữ liệu nằm trên Neon nên Render khởi động lại không mất gì.
Free instance ngủ sau 15 phút không có request, thức dậy mất 30–60 giây. File upload ở `data/materials/` nằm trên đĩa tạm và mất khi restart,
nhưng câu hỏi đã được trích vào DB ngay lúc upload.

## 5. Cập nhật sau khi đã deploy

- **Câu hỏi hoặc độ khó mới:** sửa file JSON trong `data/banks/`, rồi chạy lại `tools\make_exams.cmd --import <file.json>` từ máy bạn.
  Nhập lại ghi đè câu có cùng `id` (kể cả độ khó), không cần deploy lại Render; câu không đổi thì bị bỏ qua. Câu mới **và câu đã đổi nội dung**
  (kể cả chỉ đổi độ khó hay tag) đều về trạng thái chờ duyệt, nên thêm `--approve-imported` hoặc duyệt hàng loạt trên trang **Ngân hàng**. Chi tiết độ khó: [`../reference/difficulty.md`](../reference/difficulty.md).
- **Tóm tắt lý thuyết mới:** sửa file trong `data/summaries/`, rồi chạy `tools\import_summaries.cmd data\summaries\IT3100-oop` (thêm `--check` để thử); không cần deploy lại. Cũng có thể tải từng file ở trang **Môn học** bằng tài khoản Admin.
- **Render tự deploy mỗi lần push** lên nhánh `main` (nhánh chính; Render → Settings → **Branch** phải đặt là `main`), và migration chạy ngay trên Neon thật lúc app khởi động. Với thay đổi schema, hãy sao lưu (hoặc tạo nhánh Neon) **trước khi push**, không phải sau.
- **Đổi code:** push lên `main` (nhánh đã nối với Render); Render build lại image. Tính năng mới (ví dụ nút duyệt hàng loạt, ô tên đề) chỉ xuất hiện
  sau khi Render deploy xong. Khi khởi động, app tự nâng cấp schema (ví dụ nới ràng buộc độ khó lên 1–10).
- **Nâng cấp lên mô hình "đề chứa bản sao" (một lần):** khi khởi động, app tự thêm cột/chỉ mục mới và **chép mỗi câu của mỗi đề thành bản sao**, rồi đổi liên kết của `exam_questions`, `answers` và tập "Cần làm lại" sang bản sao (một transaction, chạy lại không đổi gì). Với Neon, trước lần deploy đầu tiên của bản này nên tạo một **nhánh Neon** làm điểm khôi phục (Neon Console → Branches); migration dùng các câu SQL theo tập hợp nên rất nhanh (chạy thử trên Neon với 330 bản sao mất khoảng 0,5 giây). Chạy thử trước trên bản sao SQLite: `SMARTEXAM_DB=<bản-sao> mvn exec:java`.
- **Môn của đề (một lần):** khi khởi động, app thêm cột `exams.course_id` và điền môn cho đề cũ từ môn của câu hỏi trong đề (một câu SQL theo tập hợp, chạy lại không đổi gì). Nên tạo nhánh Neon làm điểm khôi phục trước lần deploy này, như với migration bản sao câu hỏi.
- **Đổi mật khẩu admin:** đổi biến môi trường **không** đổi mật khẩu tài khoản đã có; phải cập nhật trực tiếp trong bảng `users`.
  Không nên để mật khẩu đoán được trên bản công khai.
- **Thử nghiệm không đụng dữ liệu thật:** `tools\run.cmd` và `tools\make_exams.cmd` luôn đọc `neon.env` (tức Neon thật). Muốn thử trên bản sao SQLite,
  chạy trực tiếp khi **chưa** đặt `DATABASE_URL`:

  ```powershell
  mvn exec:java -Dexec.mainClass=com.smartexam.tools.MakeExams "-Dexec.args=--db <đường-dẫn-bản-sao> --import <file.json>"
  ```

## 6. Xử lý sự cố

| Triệu chứng | Nguyên nhân thường gặp | Cách xử lý |
|---|---|---|
| Lần mở đầu rất chậm (30–60 giây) | Render Free đang ngủ | Chờ; từ lần sau nhanh |
| Mỗi trang chậm, mỗi truy vấn ~0,3 giây | Neon và Render/máy bạn khác vùng (ví dụ Neon ở Mỹ) | Tạo project Neon ở Singapore, dán chuỗi mới, nạp lại dữ liệu |
| App không khởi động, log nói về `SMARTEXAM_ADMIN_PASSWORD` | Với Postgres thiếu, < 8 ký tự hoặc là `admin123` | Đặt biến môi trường hợp lệ trên Render |
| Đăng nhập admin báo sai mật khẩu | Biến môi trường chỉ có tác dụng ở lần tạo DB đầu | Cập nhật mật khẩu trực tiếp trong bảng `users` |
| Lọc độ khó "từ 6" thấy ít câu | Dữ liệu Neon còn thang cũ 1–3 | Nạp lại ngân hàng (mục 5) |
| Chưa thấy nút duyệt hàng loạt / ô tên đề | Render chưa deploy bản mới | Deploy lại từ `main` (kiểm tra Render đang theo dõi đúng nhánh) |
| Build Render lỗi | `Dockerfile` chưa từng được build thử cục bộ | Gửi log build để sửa |

## 7. Kiểm thử

`mvn test` chạy toàn bộ test trên SQLite và trên **Postgres nhúng** (không cần tài khoản Neon). Danh sách các nhóm test:
[`../design/architecture.md`](../design/architecture.md) §9.
