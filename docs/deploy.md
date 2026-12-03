# Triển khai SmartExam: Render + Neon

Kiến trúc: **một** dịch vụ Java trên Render phục vụ cả API lẫn frontend (cùng origin, không cần CORS),
dữ liệu nằm ở **Neon (Postgres)**. Render Free có đĩa tạm nên không lưu gì quan trọng trên đó.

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
`DATABASE_URL=` và dán chuỗi kết nối vào. Sau đó chạy `toolsun.cmd` (chạy web) hoặc `tools\make_exams.cmd ...`; hai script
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

## 5. Kiểm thử

- `mvn test` chạy toàn bộ test trên SQLite và trên **Postgres nhúng** (không cần tài khoản Neon).
- `MultiUserFlowTest` và `MultiUserHttpTest` kiểm tra hai user độc lập: cách ly dữ liệu, tập "cần làm lại",
  hết giờ thi (409), phiên đăng nhập lưu DB.
