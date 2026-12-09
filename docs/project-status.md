# Tiến độ và việc còn lại

Cập nhật 2026-12-09. Nhánh chính: `main` (nhánh cũ `03-12-2026` đã gộp vào `main`, không còn dùng để deploy). Bản chạy: <https://hust-oop-project.onrender.com/> (Render Free + Neon Postgres, Singapore).

## Lịch sử các giai đoạn

| Giai đoạn | Nội dung |
|---|---|
| 1 (kế hoạch 5–6 tuần) | Maven + SQLite, mô hình `User`/`Question`, nhập JSON/TXT, tạo đề 65/35, chấm điểm, tutorial 4 nấc, 80 câu mẫu từ `data/OOP Tests` |
| 2 | Chuyển Neon Postgres (hai dialect, pool, schema, migration), phiên đăng nhập lưu DB, siết mật khẩu admin; chế độ Ôn tập/Thi (giờ do server giữ); tập "Cần làm lại"; 10 đề cuối kỳ; Dockerfile và deploy Render |
| 3 | Độ khó thang 1–10 (chấm lại 321 câu), tạo đề Theo chương và Cân bằng, lọc khoảng độ khó; rà soát và nạp thêm 33 câu từ `04-12.json`; duyệt hàng loạt và đặt tên đề |

Thiết kế chi tiết: [`design/architecture.md`](design/architecture.md).

## Đã hoàn thành

- Neon Postgres + Render, bản công khai đang chạy; `tools/run.cmd`, `tools/make_exams.cmd` tự đọc `neon.env`.
- Thi tính giờ, đánh dấu ★ lúc thi, tập "Cần làm lại" làm như một lượt nộp có báo cáo (đã bỏ chế độ Ôn tập từng câu), cột Điểm ở bảng đề, tóm tắt lý thuyết markdown theo chương, 10 đề cuối kỳ (30 câu / 45 phút).
- Độ khó 1–10: [`reference/difficulty.md`](reference/difficulty.md). Tạo đề bốn chiến lược, lọc độ khó, tên đề tùy chọn.
- Ngân hàng IT3100 trên Neon: 120 câu, tất cả đã duyệt (87 gốc + 33 từ `04-12.json`, xem [`reports/import-04-12.md`](reports/import-04-12.md)).
- Duyệt hàng loạt ở trang Ngân hàng (`POST /api/questions/approve`).
- **Đề chứa bản sao câu hỏi** (giai đoạn 1 của thiết kế tách đề khỏi ngân hàng): tạo đề chép từng câu thành bản sao của đề, kết quả cũ dựng từ chính câu trả lời, tập "Cần làm lại" trỏ vào bản sao, chuyển dữ liệu cũ tự động khi khởi động; trang **Quản lý đề** (sửa/gỡ/thêm câu, đồng bộ từ ngân hàng, xóa đề); trang Ngân hàng chọn nhiều câu (cả đã duyệt), xóa hàng loạt, xem rút gọn và đồng bộ sang đề. **Đã áp dụng cho Neon** (migration chạy khi khởi động, 2026-12-07).
- 12 file tóm tắt lý thuyết IT3100 (`data/summaries/IT3100-oop/`, tách từ 12 slide, thêm phần lưu ý khi thi) đã nạp lên Neon bằng `tools\import_summaries.cmd`; bộ dựng markdown nay hiển thị đúng chữ đậm bao quanh mã nội dòng.
- Tài liệu code truy cập Neon: [`design/neon-access.md`](design/neon-access.md); trang Quản lý đề có hàng câu hỏi thẳng cột.
- Tạo đề theo thứ tự môn → chủ đề (trống là cả môn) → tag (đủ mọi tag), có thống kê số câu phù hợp; một đề chỉ thuộc một môn. Đề lưu `course_id` nên trang **Đề thi** gom theo môn.
- Tổng quan của học viên chia theo môn → chủ đề → tag; thành thạo theo lần trả lời gần nhất của từng câu, độ phủ, yếu nhất (ngưỡng 3 câu). Tập "Cần làm lại" tách theo môn (chọn môn trước khi làm lại, lượt làm lại và so sánh lần trước theo từng môn). Admin giữ giao diện cũ. Cột `exams.course_id` tự thêm và điền môn cho đề cũ khi khởi động; **đã chạy trên Neon** khi Render deploy (kiểm tra 2026-12-09: 12 đề IT3100 đã có môn, không đề nào lẫn môn).
- Xem trước khi nhập câu hỏi: kiểm tra trước trả `preview` từng câu (mới/cập nhật/bỏ qua/lỗi), giao diện có bộ lọc, tìm kiếm và so sánh trước/sau cho câu cập nhật.
- 88 test (SQLite + Postgres nhúng, hai người dùng ở tầng service và HTTP, migration độ khó).
- Tài liệu theo vai trò: xem [`README.md`](README.md).

## Việc còn lại

0. **Lưu ý khi push:** Render theo dõi nhánh `main`, nên **mỗi lần push đều tự deploy và chạy migration trên Neon thật** (đề chứa bản sao, `exams.course_id` đã chạy theo cách này). Muốn có điểm quay về thì sao lưu hoặc tạo nhánh Neon **trước khi push** một thay đổi schema (xem [`operations/deploy.md`](operations/deploy.md) mục 5). Bản sao lưu dữ liệu 2026-12-09 nằm ngoài repo (thư mục `neon-backups/` cạnh `PROJECT`, chứa mật khẩu băm của người dùng nên **không commit**).

1. **Render:** xác nhận bản mới nhất (nút duyệt hàng loạt, ô tên đề) đã deploy; push chỉ có tác dụng nếu Render đang theo dõi nhánh đó.
2. **Độ khó trên Neon:** 87 câu IT3100 gốc vẫn thang cũ 1–3. Nạp lại để áp thang 1–10:
   `tools\make_exams.cmd --import data\banks\IT3100-oop\IT3100-oop.json --approve-imported`. Phải kèm `--approve-imported` (hoặc duyệt lại hàng loạt sau đó),
   vì đổi độ khó khiến câu `APPROVED` quay về `PENDING` và biến khỏi đề mới (xem [`operations/deploy.md`](operations/deploy.md) mục 5).
3. **IT3080 (Mạng máy tính, 234 câu)** chưa nạp lên Neon (6 file tóm tắt lý thuyết đã có tại `data/summaries/IT3080/`). Các file `.txt` cũ trong `data/banks/IT3080/` chưa chấm lại độ khó, chỉ nên nhập bằng `.json`.
4. **Trích thêm câu hỏi từ PDF:** khoảng 70 câu của đề 20232 (dạng ảnh) và các PDF 20202, 20211, 20222, 20231 chưa trích; bài tập tổng hợp còn các bài
   "Constructor chaining" (Bài 1–4) chưa chuyển thành câu hỏi.
5. **Dockerfile** chạy được trên Render nhưng chưa từng build thử cục bộ (máy dev không có Docker).
6. **Bảo mật:** đổi mật khẩu admin trên bản công khai sang mật khẩu mạnh trước khi chia sẻ link; xóa các tài khoản thử (`neontestA`, `neontestB`) trên Neon.
7. **Chưa có:** tạo nhiều đề cùng lúc trên giao diện web (hiện chỉ có `make_exams`), đổi tên đề đã tạo.
8. **IT3080 trên Neon:** môn đã có (id 2) nhưng mới có một chủ đề `NET-02-tang-ung-dung` (kiểu chữ thường), trong khi `data/banks/IT3080/*.json` dùng `NET-0x-TênPascal` (ví dụ `NET-02-TangUngDung`). Cần chọn một cách đặt tên rồi đổi trên Neon hoặc trong file, nếu không nhập sẽ báo `UNKNOWN_TOPIC`. Lỗi tag thừa dấu phẩy trong `cuoi-ki-20241.json` đã được sửa.
9. **Dọn repo:** `smartexam.db` có thay đổi cục bộ chưa commit (cố ý), thư mục `data/OOP Tests/tr-dat-data/` (bản thô và PDF) chưa được theo dõi bởi git.

## Rủi ro đã biết

- `HttpServer` đọc multipart thủ công: giới hạn 2 MB, chỉ `.json`/`.txt`, kiểm tra trước khi ghi.
- SQLite khóa file: dùng một kết nối tuần tự hóa.
- Handler không chứa nghiệp vụ: chỉ parse JSON và gọi Service.
- Nhập tutorial 4 nấc tốn công: chỉ bắt buộc `solution`.
