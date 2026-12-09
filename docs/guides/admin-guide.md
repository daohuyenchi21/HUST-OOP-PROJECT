# Hướng dẫn cho Admin

Admin nhập và duyệt ngân hàng câu hỏi, rồi tạo đề. Đề được phát hành ngay cho mọi học viên.
Học viên làm bài thế nào xem [`student-guide.md`](student-guide.md).

## Quy trình tổng quát

1. Đăng nhập bằng tài khoản `admin` (mật khẩu: [`../reference/configuration.md`](../reference/configuration.md)).
2. **Nhập** câu hỏi vào ngân hàng (mục dưới).
3. **Duyệt** câu `PENDING` thành `APPROVED`; chỉ câu đã duyệt mới dùng được để tạo đề.
4. **Tạo đề** và xem trước tại **Đề thi**.

## Tóm tắt lý thuyết từng chương

Mở **Môn học**: mỗi chủ đề có cột **Lý thuyết**. Với Admin có thêm nút **Tải file .md** (hoặc **Thay file .md**) để chọn file markdown tóm tắt chương, và **Xóa tóm tắt**.
Học viên bấm **Xem tóm tắt** để đọc bản hiển thị của file (tiêu đề, đoạn, danh sách, bảng, trích dẫn, khối mã, in đậm/nghiêng, liên kết `http(s)`; HTML thô bị thoát nên không chạy được).
Mỗi chương một file, tối đa 200.000 ký tự, mã hóa UTF-8. Báo cáo sau khi học viên làm lại tập cũng gợi ý "Ôn lý thuyết" cho các chương có tóm tắt.

Nạp cả thư mục một lần từ dòng lệnh: tên file (bỏ `.md`) phải trùng tên chủ đề, ví dụ `OOP-08-DaHinh.md` vào chủ đề `OOP-08-DaHinh`; file nạp sau ghi đè tóm tắt cũ.

```bash
tools/import_summaries.sh data/summaries/IT3100-oop --check   # chỉ kiểm tra, không ghi DB
tools\import_summaries.cmd data\summaries\IT3100-oop        # Windows; đọc neon.env nên ghi vào Neon thật
tools\import_summaries.cmd --course IT3080 data\summaries\IT3080 --check   # kiểm tra tóm tắt môn IT3080
```

## Nhập câu hỏi

Mở **Ngân hàng** → **+ Nhập câu hỏi**:

1. Chọn một hoặc nhiều file `.json` (khuyến nghị) hoặc `.txt` cũ, hoặc dán nội dung vào ô **Nội dung chuẩn**.
2. Bấm **Kiểm tra trước (không lưu)** để xem số câu mới/cập nhật/bỏ qua cùng lỗi và cảnh báo mà chưa ghi DB. Dưới báo cáo có bảng **Xem trước**, mỗi câu một hàng:
   trạng thái (**Mới**, **Cập nhật**, **Bỏ qua**, **Lỗi**), loại, độ khó, đề rút gọn và mã lỗi. Lọc theo trạng thái hoặc tìm theo nội dung/ID; bấm một hàng để xem đủ đề, lựa chọn (đáp án đúng có ✓), lời giải, tag.
   Câu **Cập nhật** có bảng so sánh *Trước / Sau* với câu đang có trong ngân hàng (chỉ liệt kê phần thay đổi: đề, đáp án, lựa chọn, độ khó, tag, lời giải...). Câu **Lỗi** hiện lý do, và nội dung gốc trong file nếu không đọc được.
   Sửa file và kiểm tra lại cho tới khi sạch lỗi, rồi bấm **Nhập N câu** ngay dưới bảng (nếu đã đổi file hoặc nội dung sau lần kiểm tra thì phải kiểm tra lại).
3. Bấm **Tải lên và nhập** để ghi thật.

Quy tắc:

- Mỗi file tối đa 2 MB. Câu hợp lệ vẫn được lưu khi file có câu khác bị lỗi; lỗi báo kèm **vị trí và mã lỗi**.
- Câu mới luôn ở trạng thái `PENDING`.
- Nhập lại cùng một file là an toàn. Câu có `id` đã tồn tại và **không đổi** thì bị bỏ qua; nếu **đổi** (kể cả chỉ đổi độ khó hoặc tag) thì **ghi đè** câu cũ
  và về `PENDING` để duyệt lại. Câu có `id` mới nhưng trùng nội dung với câu đã có thì bị bỏ qua, câu đã có không bị ghi đè.
- Câu hỏi có code: đặt khối ```` ``` ```` ngay trong chuỗi nội dung.
- Mỗi môn có mã riêng (`IT3100`, `MAT101`...), chọn bằng trường `course` trong JSON.

Kiểm tra cả thư mục từ dòng lệnh trước khi nhập (không ghi DB):

```bash
tools/check_bank.sh data/banks          # Linux/macOS/Git Bash
tools\check_bank.cmd data\banks         # Windows
```

Đặc tả file, mã lỗi và các tùy chọn của `check_bank`: [`../reference/question-format.md`](../reference/question-format.md).

## Duyệt câu hỏi

Trên trang **Ngân hàng**:

- **Duyệt từng câu:** mở câu, kiểm tra và sửa nội dung nếu cần (admin sửa được cả độ khó trong hộp **Sửa câu hỏi**), rồi bấm **Duyệt**.
- **Chọn nhiều câu (duyệt hoặc xóa hàng loạt):**
  1. Lọc trước nếu muốn (ví dụ Trạng thái = Chờ duyệt, theo chủ đề hoặc độ khó). Chỉ các câu **đang hiển thị** mới bị chọn.
  2. Tick ô ở từng câu (cả câu chờ duyệt lẫn đã duyệt), hoặc ô ở đầu bảng, hoặc **Chọn tất cả (N)** / **Chọn câu chờ duyệt (N)**. **Bỏ chọn** để xóa lựa chọn. Thanh công cụ cho biết đã chọn bao nhiêu câu chờ duyệt và đã duyệt.
  3. **Duyệt N câu chờ duyệt:** chỉ tính các câu đang chờ duyệt trong số đã chọn; chạy trong một transaction nên bấm lại không gây hại.
  4. **Xóa N câu đã chọn:** xóa các câu khỏi ngân hàng sau khi xác nhận, kể cả câu đã duyệt hay đã nằm trong đề. Các đề đã tạo giữ bản sao riêng nên **không bị ảnh hưởng**.
- **Xem rút gọn:** mỗi câu hiện một dòng tóm tắt (mã nguồn thu gọn thành "‹mã›"); bấm vào dòng để xem đủ đề, phương án (đáp án đúng có dấu ✓) và lời giải.
- **Đề dùng:** nút này liệt kê các đề đang có bản sao của câu và cho đồng bộ nội dung hiện tại của câu sang những đề bạn chọn (tùy chọn; đề không chọn giữ nguyên, kết quả học viên đã nộp giữ nguyên).

Mỗi câu có nhãn **Độ khó N/10** (xanh/vàng/đỏ theo nhóm dễ/vừa/khó) và có bộ lọc theo khoảng độ khó. Thang và rubric: [`../reference/difficulty.md`](../reference/difficulty.md).

## Tạo đề

Mở **Tạo đề** và chọn:

| Mục | Ghi chú |
|---|---|
| **Tên đề** | Không bắt buộc, tối đa 120 ký tự. Để trống thì hệ thống tự đặt, ví dụ "Ôn tập · 20 câu" |
| Số câu, thời gian | Số câu 1–100 |
| **1 · Môn học** | Chọn trước tiên; một đề chỉ lấy câu của **một môn** (trang nhớ môn lần chọn gần nhất). Đổi môn thì chủ đề và tag đổi theo |
| **Chiến lược** | **Ngẫu nhiên**; **Theo chương** (chia đều số câu cho các chủ đề đã chọn); **Cân bằng độ khó** (rải đều chủ đề, tỷ lệ dễ/vừa/khó 35/50/15); **Phần yếu** |
| **2 · Chủ đề** | Chỉ hiện chủ đề của môn đã chọn, kèm số câu đã duyệt. **Không chọn chủ đề nào = lấy tất cả chủ đề của môn.** Có nút Chọn tất cả / Bỏ chọn hết |
| Độ khó từ … đến … | 1–10, áp dụng cho mọi chiến lược |
| **3 · Tag** | Bấm chọn tag để lọc. Câu được chọn phải có **đủ mọi tag** đã bấm (có thêm tag khác vẫn được). Chỉ hiện tag có câu trong các chủ đề đang chọn, gom theo Loại đề / Kỹ năng; số bên cạnh là số câu còn lại nếu chọn thêm tag đó. Có ô tìm tag |

Bấm **Tạo đề**: đề được lưu kèm môn đã chọn và phát hành ngay; trang **Đề thi** gom đề theo môn. Tỷ lệ mặc định 65% MCQ + 35% Đúng/Sai, tùy số câu đã duyệt đáp ứng bộ lọc.
Dưới phần chọn có dòng **N câu đã duyệt phù hợp bộ lọc** (MCQ / Đúng-Sai / dễ / vừa / khó), cập nhật ngay khi đổi môn, chủ đề, tag hay độ khó. Số câu cần lớn hơn N thì dòng này báo thiếu bao nhiêu và nút **Tạo đề** bị khóa; nếu vẫn gọi API thì server báo `Ngân hàng chỉ có N câu phù hợp, cần M`. Mở **Đề thi** để xem trước đề vừa tạo.

Đề đã tạo chưa đổi tên được; đề chưa có lượt nộp có thể tạo lại câu (`PUT /api/exams/:id/regenerate`, xem [`../reference/api.md`](../reference/api.md)).

## Quản lý nội dung một đề

Mỗi đề giữ **bản sao riêng** của từng câu hỏi lúc tạo đề. Vì vậy sửa, xóa hay nhập lại câu trong ngân hàng **không làm đổi** các đề đã tạo, và ngược lại.
Để sửa một đề, mở **Đề thi → Quản lý** của đề đó:

- **Xem nhanh:** mỗi câu một hàng, các cột thẳng nhau: số câu, loại, độ khó, đề rút gọn (mã nguồn thu gọn thành "‹mã›") và nhãn trạng thái ở bên phải; bấm vào hàng để xem đủ đề, phương án (đáp án đúng có dấu ✓) và lời giải.
  Nhãn "Đã có lượt làm" và "Khác ngân hàng" / "Mất câu nguồn" giúp nhận ra câu cần chú ý.
- **Sửa:** hộp JSON giống trình sửa của ngân hàng. Kết quả học viên đã nộp **giữ nguyên** (hiện đúng nội dung và điểm lúc làm); lượt làm và ôn tập sau đó dùng bản đã sửa.
- **Đồng bộ từ ngân hàng:** cập nhật bản sao theo bản hiện tại của câu nguồn trong ngân hàng (tùy chọn, dùng khi bạn đã sửa câu ở ngân hàng và muốn các đề dùng theo).
- **Gỡ khỏi đề:** đề phải còn ít nhất một câu. Mục "cần làm lại" của học viên trỏ vào câu đó bị xóa; kết quả đã nộp vẫn đủ câu cũ.
- **Thêm câu từ ngân hàng:** chọn câu đã duyệt, được chép thành bản sao ở cuối đề.
- **Xóa đề:** xóa cả bản sao, lượt làm và mục "cần làm lại" liên quan (hộp xác nhận ghi rõ số lượt làm, số học viên, số mục sẽ mất). Không hoàn tác được.

## Tạo nhiều đề cùng lúc (dòng lệnh)

Công cụ `make_exams` nhập ngân hàng, duyệt câu vừa nhập và tạo hàng loạt đề (ví dụ 10 đề cuối kỳ OOP). Cách chạy và tham số:
[`../operations/deploy.md`](../operations/deploy.md) mục 3. Cẩn thận: trên Windows `tools\make_exams.cmd` đọc `neon.env`, tức ghi vào Neon thật.

## Dữ liệu có sẵn

| File | Số câu | Ghi chú |
|---|---:|---|
| `data/banks/IT3100-oop/IT3100-oop.json` | 87 (51 MCQ + 36 TF) | Ngân hàng OOP chính, nguồn của 10 đề cuối kỳ |
| `data/banks/IT3100-oop/20251-de1.json`, `20251-de2.json` | 37 + 30 | Đề giữa kỳ 20251 (DE1, DE2) đã rà soát đáp án và gắn tag, xem [`../reports/review-quang-khai.md`](../reports/review-quang-khai.md); nhập ở trạng thái chờ duyệt |
| `data/banks/IT3100-oop/04-12.json` | 33 | Bổ sung từ các đề 20241/20221/20232 và bài tập tổng hợp; xem [`../reports/import-04-12.md`](../reports/import-04-12.md) |
| `data/banks/IT3080/*.json` | 234 | Mạng máy tính |
| `data/summaries/IT3100-oop/OOP-01…12-*.md` | 12 file | Tóm tắt lý thuyết từng chương OOP (nguồn: 12 slide), nạp bằng `import_summaries` |
| `data/summaries/IT3080/NET-01…06-*.md` | 6 file | Tóm tắt lý thuyết 6 chương Mạng máy tính (nguồn: 6 slide), nạp bằng `import_summaries --course IT3080` |
| `data/samples/*.json` | 20 + 60 | Dữ liệu mẫu cũ (`tools/build_oop_bank.js` tái tạo bộ 60 câu) |

Các file `.txt` cũ trong `data/banks/IT3080/` chưa chấm lại độ khó; chỉ nên nhập bằng file `.json`.
