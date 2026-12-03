# Báo cáo xử lý `data/banks/IT3100-oop/04-12.json`

File trích thô ban đầu có **93 câu** (57 MCQ + 36 TF; báo cáo kèm theo ghi 57 câu là số cũ). Sau khi đối chiếu với
[`txt_format.md`](txt_format.md), với ngân hàng hiện có (`IT3100-oop.json`) và với bản gốc trong
`data/OOP Tests/tr-dat-data/*.pdf`, file đã được làm lại còn **19 câu hợp lệ và chưa có trong ngân hàng**.
Bản thô được giữ ở `data/OOP Tests/tr-dat-data/04-12.raw.json` (cùng báo cáo cũ `_uncertain_report.md`) để đối chiếu; thư mục này không bị nhập.

## 1. Kết quả kiểm tra bản thô

Bộ kiểm tra `check_bank` **không báo lỗi định dạng** (93 câu, 0 lỗi), nhưng bản thô vi phạm nhiều yêu cầu mà bộ kiểm tra không bắt được:

> Các ID trong bảng dưới đây là ID của **bản thô**. File mới đánh số theo đúng số câu trong PDF nên cùng một ID có thể là câu khác
> (ví dụ `oop-20232-q13` thô là câu try-catch-finally, còn `oop-20232-q13` mới là câu String/equals).

| Vấn đề | Quy chuẩn bị vi phạm | Số lượng |
|---|---|---|
| Nội dung tiếng Việt **mất dấu** ("Ket qua in ra man hinh...") và lỗi chữ ("thien hien" thay vì "thể hiện") | Câu hỏi phải đọc được (UTF-8 tiếng Việt) | gần như toàn bộ nhóm 20221, 20232, bài tập tổng hợp và phần lớn 20241 |
| Mã nguồn **không nằm trong khối** ` ``` ` | §4: code trong khối ```` ``` ```` | 20221, 20232, bài tập tổng hợp |
| **ID trùng với ngân hàng hiện có**: 25 câu `oop-20221-q01..q27` nhưng là câu khác (đánh số khác nhau) | §6: `id` là khóa ổn định; nhập sẽ **ghi đè** câu cũ theo id | 25 câu |
| **Câu trùng nội dung** với ngân hàng (cùng đề 20241 = `oop-img-*`, bài tập tổng hợp = `oop-test1-*`, 20221) | Chống trùng; không nhập hai lần cùng một câu | khoảng 70 câu |
| **Đáp án sai** so với bản gốc | `answer` phải đúng | `oop-20221-q02`, `oop-20221-q17` (đáp án A thay vì lỗi biên dịch), `oop-20241-q35` (ghi Dòng 4, đúng là Dòng 8), `oop-20232-q13` (mệnh đề "finally đè return" gán sai) |
| **Mệnh đề giữ chỗ** ("Mệnh đề bỏ trống 1 (không có dữ liệu để xác định)") và mệnh đề dạng nhãn ("1. Đúng") | §3: 4 mệnh đề thật | `oop-20232-q03/06/09/18/20` |
| **Thiếu mã nguồn** trong đề (chỉ có mệnh đề) | Câu phải tự đứng được | `oop-20232-q05/07/15/16/19` |
| MCQ có **hai đáp án cùng đúng** | §5: đúng một đáp án đúng | `oop-baitap-q01` (cả `1MyNumber` và `case` đều không hợp lệ) |
| **Nhãn nguồn sai** ("Câu N" lệch so với PDF) | Truy vết được nguồn | hầu hết câu 20241 từ Câu 26 trở đi, nhiều câu 20232 |
| Độ khó theo thang cũ 1–3 | Thang 1–10 ([`difficulty.md`](difficulty.md)) | 93 câu |

## 2. Cách xử lý

- **Loại bỏ 74 câu**: câu trùng nội dung với ngân hàng hiện có, câu có ID trùng/đáp án sai không sửa được, câu thiếu dữ liệu để dựng lại, câu chỉ là bản kém chất lượng của câu đã có.
- **Giữ và sửa 19 câu**: khôi phục dấu tiếng Việt, đặt mã nguồn trong khối ` ```java `, dựng lại mã bị thiếu theo phần giải thích trong PDF,
  sửa đáp án, thay mệnh đề giữ chỗ, sửa nhãn nguồn theo đúng số câu của PDF, gán topic đúng, chấm lại độ khó theo rubric.
- **ID mới** theo số câu thật của PDF (ví dụ `oop-20241-q36`) và **không trùng** ID nào trong `IT3100-oop.json`.

## 3. 19 câu sau khi sửa

| ID | Loại | Chủ đề | Độ khó | Ghi chú sửa chữa |
|---|---|---|---:|---|
| `oop-20241-q22` | MCQ | OOP-08-DaHinh | 3 | Khôi phục dấu; thêm 2 phương án nhiễu (PDF chỉ có Có/Không) |
| `oop-20241-q23` | TF | OOP-03-TruuTuongDongGoi | 3 | Khôi phục dấu (4 mệnh đề đầu của PDF) |
| `oop-20241-q24` | MCQ | OOP-03-TruuTuongDongGoi | 1 | PDF có hai phương án chỉ khác hoa/thường (`Intf`/`Interface`); bộ kiểm tra từ chối phương án trùng không phân biệt hoa thường nên đổi thành phương án khác |
| `oop-20241-q25` | MCQ | OOP-10-Exception | 5 | Code trong khối; thêm phương án "Lỗi biên dịch" (PDF chỉ có 3 phương án) |
| `oop-20241-q27` | MCQ | OOP-02-JavaUML | 6 | Giữ đáp án `AbABAb dEEE`; các phương án nhiễu chỉ khác hoa/thường nên được viết lại để khác nhau |
| `oop-20241-q30` | MCQ | OOP-10-Exception | 6 | ID cũ `q28`; đáp án (không biên dịch được) khớp PDF |
| `oop-20241-q31` | MCQ | OOP-08-DaHinh | 3 | ID cũ `q29` |
| `oop-20241-q33` | MCQ | OOP-04-KhoiTaoDT | 2 | ID cũ `q31` |
| `oop-20241-q35` | TF | OOP-03-TruuTuongDongGoi | 4 | ID cũ `q33`; dựng lại 4 mệnh đề từ PDF (có mệnh đề "public, default" đúng bị bỏ sót) |
| `oop-20241-q36` | MCQ | OOP-03-TruuTuongDongGoi | 5 | ID cũ `q34` |
| `oop-20241-q37` | MCQ | OOP-04-KhoiTaoDT | 5 | ID cũ `q35`; **sửa đáp án từ "Dòng 4" thành "Dòng 8"** theo PDF |
| `oop-20232-q03` | TF | OOP-09-Generic | 4 | Nhãn nguồn sửa thành Câu 3 (bản thô ghi Câu 2) |
| `oop-20232-q11` | TF | OOP-06-KetTapKeThua | 4 | Nhãn nguồn sửa thành Câu 11 (bản thô ghi Câu 22) |
| `oop-20232-q12` | TF | OOP-07-KyThuatKeThua | 5 | Viết lại đề "đánh giá từng phát biểu" cho khớp PDF |
| `oop-20232-q13` | TF | OOP-02-JavaUML | 5 | Bổ sung mã nguồn từ phần giải thích trong PDF (dòng 7–11); sửa mệnh đề 3 (`s1 == s3` là false) |
| `oop-20232-q16` | TF | OOP-02-JavaUML | 3 | Khôi phục dấu |
| `oop-20232-q47` | MCQ | OOP-04-KhoiTaoDT | 6 | Chuyển từ TF giữ chỗ sang MCQ; dựng lớp P, S1, S2 từ PDF (đáp án: cả S1 và S2 lỗi) |
| `oop-baitap-q01` | TF | OOP-02-JavaUML | 3 | Câu gốc có hai tên biến không hợp lệ nên chuyển thành TF đánh giá từng tên |
| `oop-baitap-q11` | MCQ | OOP-07-KyThuatKeThua | 4 | Đáp án đúng theo tài liệu: **cả hai điều kiện** (B là con của A và B có phương thức khởi tạo mặc định) |

Độ khó của 19 câu đã được thêm vào [`difficulty_ratings.csv`](difficulty_ratings.csv).

## 4. Điều còn chưa chắc / việc nên làm

1. Các phương án nhiễu bổ sung (ở `oop-20241-q22`, `q25`, `q27`) do người sửa viết để đủ 4 lựa chọn; đáp án đúng đều lấy từ PDF.
2. Một số câu trong PDF **chưa được trích** vào bất kỳ ngân hàng nào, ví dụ ở đề 20241: Câu 27 (lớp `Writer`/`throws`), Câu 28 (hai lớp `public` trong một file), Câu 29 (chia cho 0 với `double`).
   Nên trích riêng, kiểm tra kỹ với PDF rồi mới nhập.
3. Câu mới nhập ở trạng thái `PENDING`; admin cần **Duyệt** trên trang Ngân hàng trước khi được dùng để tạo đề.
