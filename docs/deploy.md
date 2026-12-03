# Triển khai SmartExam: Render + Neon

Kiến trúc: **một** dịch vụ Java trên Render phục vụ cả API lẫn frontend (cùng origin, không cần CORS),
dữ liệu nằm ở **Neon (Postgres)**. Render Free có đĩa tạm nên không lưu gì quan trọng trên đó.

**Bản đang chạy:** <https://hust-oop-project.onrender.com/> (Render + Neon, vùng Singapore).
Thứ tự dựng từ đầu: Neon (mục 1) → nạp dữ liệu (mục 3) → Render (mục 4); thử cục bộ với Neon ở mục 2.

## 1. Neon: chỉ cần chuỗi kết nối

Không cần API key hay `neon deploy`: ứng dụng chỉ cần một chuỗi kết nối.

1. Neon Console → project của bạn → **Connect** → bật **Connection pooling** → chép chuỗi dạng
   `postgresql://user:pass@ep-xxx-pooler.region.aws.neon.tech/neondb?sslmode=require`.
2. Đây là biến môi trường `DATABASE_URL`. **Không commit** chuỗi này vào git.
3. Bảng được tạo tự động ở lần khởi động đầu (`schema-postgres.sql`); tài khoản `admin` được seed với mật khẩu
   lấy từ `SMARTEXAM_ADMIN_PASSWORD`.

Lưu ý: Neon Free tự ngủ khi rảnh và tự thức dậy ở truy vấn kế tiếp (chậm khoảng 0.5–2 giây).

## 2. Chạy thử trên máy với Neon

**Cách nhanh trên Windows:** mở file `neon.env` ở thư mục gốc (đã nằm trong `.gitignore`), bỏ dấu `#` ở dòng
`DATABASE_URL=` và dán chuỗi kết nối vào. Sau đó chạy `tools\run.cmd` (chạy web) hoặc `tools\make_exams.cmd ...`; hai script
tự đọc `neon.env`. Không có `DATABASE_URL` thì chạy bằng `smartexam.db` (SQLite).

```powershell
$env:DATABASE_URL = "postgresql://...-pooler...?sslmode=require"
$env:SMARTEXAM_ADMIN_PASSWORD = "mat-khau-manh-it-nhat-8-ky-tu"
mvn exec:java
```

Với Postgres, app **từ chối khởi động** nếu `SMARTEXAM_ADMIN_PASSWORD` thiếu, ngắn hơn 8 ký tự hoặc là `admin123`.

## 3. Nạp ngân hàng và tạo 10 đề cuối kỳ lên Neon (chạy từ máy bạn)

```powershell
tools\make_exams.cmd --import data\banks\IT3100-oop\IT3100-oop.json --approve-imported --exams 10 --count 30 --minutes 45
```

Công cụ dùng cùng `DATABASE_URL`, nhập câu, duyệt câu vừa nhập, rồi tạo đề 01–10 (chạy lại an toàn, đề đã có thì bỏ qua).
Có thể nhập thêm ngân hàng khác bằng `--import file.json` (lặp lại nhiều lần) hoặc bằng giao diện **Ngân hàng**.

## 4. Render

1. New → **Web Service** → chọn repo GitHub → Runtime **Docker** (dùng `Dockerfile` ở thư mục gốc), nhánh cần deploy.
2. Environment:
   - `DATABASE_URL` = chuỗi pooled của Neon
   - `SMARTEXAM_ADMIN_PASSWORD` = mật khẩu admin (≥ 8 ký tự, không phải `admin123`)
   - `PORT` do Render tự cấp, app đã đọc sẵn.
3. Free instance ngủ sau 15 phút không có request, thức dậy mất khoảng 1 phút. Phiên đăng nhập lưu trong Neon nên
   không mất khi service ngủ/khởi động lại.
4. File upload (`data/materials/`) nằm trên đĩa tạm của Render và sẽ mất khi restart. Câu hỏi đã được trích vào DB
   ngay lúc upload nên dữ liệu thật không bị ảnh hưởng.

## 5. Cập nhật dữ liệu sau khi đã deploy

- **Câu hỏi và độ khó mới:** sửa file JSON trong `data/banks/`, rồi chạy lại `tools\make_exams.cmd --import <file.json>` từ máy bạn
  (đọc `neon.env`). Nhập lại cập nhật tại chỗ theo `id`, kể cả độ khó; không cần deploy lại Render. Câu mới ở trạng thái chờ duyệt
  (thêm `--approve-imported` hoặc duyệt trên trang **Ngân hàng**). Chi tiết độ khó: [`difficulty.md`](difficulty.md).
- **Đổi code:** push lên nhánh đã nối với Render; Render build lại image. Khi khởi động, app tự nâng cấp schema (ví dụ nới ràng buộc
  độ khó lên 1–10).
- **Đổi mật khẩu admin:** `SMARTEXAM_ADMIN_PASSWORD` chỉ dùng khi bảng người dùng còn trống, nên đổi biến này **không** đổi mật khẩu
  của tài khoản đã có; phải cập nhật trực tiếp trong DB. Không nên để mật khẩu mặc định đoán được trên bản công khai.
- **Thử nghiệm không đụng dữ liệu thật:** `tools\run.cmd` và `tools\make_exams.cmd` luôn đọc `neon.env` (tức Neon thật). Muốn thử trên bản sao
  SQLite, chạy trực tiếp `mvn exec:java -Dexec.mainClass=com.smartexam.tools.MakeExams "-Dexec.args=--db <đường-dẫn-bản-sao> --import ..."` khi
  chưa đặt `DATABASE_URL`.

## 6. Xử lý sự cố

| Triệu chứng | Nguyên nhân thường gặp | Cách xử lý |
|---|---|---|
| Lần mở đầu rất chậm (30–60 giây) | Render Free đang ngủ | Chờ; từ lần sau nhanh |
| Mỗi trang chậm, mỗi truy vấn ~0,3 giây | Neon và Render/máy bạn khác vùng (ví dụ Neon ở Mỹ) | Tạo project Neon ở Singapore, dán chuỗi mới, nạp lại dữ liệu |
| App không khởi động, log nói về `SMARTEXAM_ADMIN_PASSWORD` | Với Postgres thiếu, < 8 ký tự hoặc là `admin123` | Đặt biến môi trường hợp lệ trên Render |
| Đăng nhập admin báo sai mật khẩu | Biến môi trường chỉ có tác dụng ở lần tạo DB đầu | Cập nhật mật khẩu trực tiếp trong bảng `users` |
| Lọc độ khó "từ 6" thấy ít câu | Dữ liệu Neon còn thang cũ 1–3 | Nạp lại ngân hàng (mục trên) |
| Build Render lỗi | `Dockerfile` chưa từng được build thử cục bộ | Gửi log build để sửa |

## 7. Kiểm thử

- `mvn test` chạy toàn bộ test trên SQLite và trên **Postgres nhúng** (không cần tài khoản Neon).
- `MultiUserFlowTest` và `MultiUserHttpTest` kiểm tra hai user độc lập: cách ly dữ liệu, tập "cần làm lại",
  hết giờ thi (409), phiên đăng nhập lưu DB.
