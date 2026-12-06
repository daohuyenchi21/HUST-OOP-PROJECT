# Báo cáo xử lý `data/banks/IT3100-oop/04-12.json`

File trích thô ban đầu có **93 câu** (57 MCQ + 36 TF; báo cáo kèm theo ghi 57 câu là số cũ). Sau khi đối chiếu với
[`question-format.md`](../reference/question-format.md), với ngân hàng hiện có (`IT3100-oop.json`) và với bản gốc trong
`data/OOP Tests/tr-dat-data/*.pdf`, file đã được làm lại thành **33 câu hợp lệ và chưa có trong ngân hàng**
(đợt 1: 19 câu; đợt 2: thêm 14 câu dựng lại từ ảnh trong PDF).
Bản thô được giữ ở `data/OOP Tests/tr-dat-data/04-12.raw.json` (cùng báo cáo cũ `_uncertain_report.md`) để đối chiếu; thư mục này không bị nhập.

## 1. Kết quả kiểm tra bản thô

Bộ kiểm tra `check_bank` **không báo lỗi định dạng** (93 câu, 0 lỗi), nhưng bản thô vi phạm nhiều yêu cầu mà bộ kiểm tra không bắt được:

> Các ID trong bảng dưới đây là ID của **bản thô**. File mới đánh số theo đúng số câu trong PDF nên cùng một ID có thể là câu khác
> (ví dụ `oop-20232-q13` thô là câu try-catch-finally, còn `oop-20232-q13` mới là câu String/equals).

| Vấn đề | Quy chuẩn bị vi phạm | Số lượng |
|---|---|---|
| Nội dung tiếng Việt **mất dấu** ("Ket qua in ra man hinh...") và lỗi chữ ("thien hien" thay vì "thể hiện") | Câu hỏi phải đọc được (UTF-8 tiếng Việt) | gần như toàn bộ nhóm 20221, 20232, bài tập tổng hợp và phần lớn 20241 |
| Mã nguồn **không nằm trong khối** ` ``` ` | §4: code trong khối ```` ``` ```` | 20221, 20232, bài tập tổng hợp |
| **ID trùng với ngân hàng hiện có**: 25 câu `oop-20221-q01..q27` nhưng ngân hàng đánh số theo trang, không theo số câu | §6: `id` là khóa ổn định; nhập sẽ **ghi đè** câu cũ theo id | 25 câu |
| **Câu trùng nội dung** với ngân hàng (đề 20241 Câu 1–21 = `oop-img-*`, bài tập tổng hợp = `oop-test1-*`, đề 20221 = `oop-20221-*`) | Chống trùng; không nhập hai lần cùng một câu | xem mục 2 |
| **Đáp án sai** so với bản gốc | `answer` phải đúng | `oop-20221-q02`, `oop-20221-q17` (đáp án A thay vì lỗi biên dịch), `oop-20241-q35` (ghi Dòng 4, đúng là Dòng 8), `oop-20232-q13` (mệnh đề "finally đè return" gán sai), `oop-20241-q32` (đảo đúng/sai) |
| **Mệnh đề giữ chỗ** ("Mệnh đề bỏ trống 1 (không có dữ liệu để xác định)") và mệnh đề dạng nhãn ("1. Đúng") | §3: 4 mệnh đề thật | `oop-20232-q03/06/09/18/20` |
| **Thiếu mã nguồn** trong đề (chỉ có mệnh đề) | Câu phải tự đứng được | `oop-20232-q05/07/15/16/19` |
| MCQ có **hai đáp án cùng đúng** | §5: đúng một đáp án đúng | `oop-baitap-q01` (cả `1MyNumber` và `case` đều không hợp lệ) |
| **Nhãn nguồn sai** ("Câu N" lệch so với PDF) | Truy vết được nguồn | hầu hết câu 20241 từ Câu 26 trở đi, nhiều câu 20232 (ví dụ nhãn "Câu 25 - generic programming" không tồn tại trong PDF) |
| Độ khó theo thang cũ 1–3 | Thang 1–10 ([`difficulty.md`](../reference/difficulty.md)) | 93 câu |

## 2. Cách xử lý và số liệu đối chiếu

Mỗi câu thô được so khớp từ khóa (bỏ dấu, so tập từ của đề + phương án) với toàn bộ ngân hàng hiện có rồi kiểm tra tay các cặp nghi ngờ:

| Nhóm | Số câu thô (xấp xỉ) | Xử lý |
|---|---:|---|
| Trùng với câu đã có (độ giống ≥ 0,6, hoặc cùng câu thi nhưng ghi khác) | ~48 | **Không nhập lại.** Gồm toàn bộ đề 20241 Câu 1–21 (= `oop-img-q01..q21`), phần lớn đề 20221 (= `oop-20221-*`), `oop-baitap-q02..q10` (= `oop-test1-*`) |
| Dựng lại từ bản thô, có đối chiếu PDF (đợt 1) | 19 | Nhập (mục 3) |
| Dựng lại từ ảnh trong PDF (đợt 2) | 14 | Nhập (mục 4); trong đó bản thô có sẵn một phần cho 5 câu, còn lại 9 câu bản thô không có |
| Không dùng được: nhãn nguồn sai/nội dung giữ chỗ không khớp bất kỳ câu nào trong PDF | ~20 | Bỏ; xem mục 6 |

Ghi chú về đợt 1: lần đầu báo cáo ghi "khoảng 70 câu trùng". Con số đó **quá cao**; đối chiếu lại cho thấy chỉ khoảng 33 câu trùng rõ ràng
(độ giống ≥ 0,7) và khoảng 13 câu trùng một phần. Một số câu không trùng đã bị bỏ oan vì chưa dựng lại được; đợt 2 đã dựng lại những câu còn xác minh được từ PDF.

Khi dựng lại: khôi phục dấu tiếng Việt, đặt mã nguồn trong khối ` ```java `, dựng lại mã bị thiếu theo ảnh/giải thích trong PDF, sửa đáp án,
thay mệnh đề giữ chỗ, sửa nhãn nguồn theo số câu thật của PDF, gán topic, chấm độ khó theo rubric.
ID mới theo số câu thật của PDF và **không trùng** ID nào trong `IT3100-oop.json`.

## 3. Đợt 1: 19 câu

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

## 4. Đợt 2: 14 câu dựng lại từ ảnh trong PDF

PDF đề 20232 là ảnh chụp màn hình (một câu mỗi trang, đáp án tô đỏ/vàng), nên văn bản trích tự động không có đề bài. Các câu dưới đây
được dựng lại bằng cách đọc trực tiếp từng trang ảnh.

| ID | Loại | Chủ đề | Độ khó | Nguồn và ghi chú |
|---|---|---|---:|---|
| `oop-20241-q27b` | MCQ | OOP-10-Exception | 5 | 20241 Câu 27 (lần thứ hai): `Writer`/`throws`; chỉ `CSVWriter` lỗi |
| `oop-20241-q28` | MCQ | OOP-05-XayDungLop | 4 | 20241 Câu 28: hai lớp `public` trong một file |
| `oop-20241-q29` | MCQ | OOP-02-JavaUML | 3 | 20241 Câu 29: chia `double` cho 0; PDF có 5 phương án, bỏ `a=NaN b=0.0 c=Infinity` để đủ 4 |
| `oop-20241-q32` | TF | OOP-03-TruuTuongDongGoi | 3 | 20241 Câu 32 (Encapsulation); PDF có 6 mệnh đề, chọn 4; bản thô đảo đúng/sai |
| `oop-20221-cau14` | MCQ | OOP-02-JavaUML | 4 | 20221 Câu 14 (thứ tự nới rộng kiểu); ID dùng `cau14` vì `oop-20221-q14` của ngân hàng đã là câu khác; PDF có 5 phương án, bỏ một dãy để đủ 4 |
| `oop-20232-q02` | MCQ | OOP-10-Exception | 2 | 20232 Câu 2: `throw` thay vì `throws` ở dòng 2 |
| `oop-20232-q14` | MCQ | OOP-02-JavaUML | 3 | 20232 Câu 14: tên biến `do` là từ khóa |
| `oop-20232-q15` | MCQ | OOP-08-DaHinh | 5 | 20232 Câu 15: gọi `getSalary()` trên biến kiểu `Person`; ảnh bị cắt mất phương án thứ tư nên phương án "Báo lỗi dòng 14" được dựng theo phần giải thích |
| `oop-20232-q18` | MCQ | OOP-03-TruuTuongDongGoi | 1 | 20232 Câu 18: số thể hiện của lớp trừu tượng (PDF có phương án "Rất nhiều", bỏ để đủ 4) |
| `oop-20232-q43` | TF | OOP-02-JavaUML | 3 | 20232 Câu 43: khai báo mảng hai chiều; chữ trong ảnh phương án 4 bị che bởi con trỏ nên có thể lệch vài ký tự |
| `oop-20232-q44` | MCQ | OOP-10-Exception | 5 | 20232 Câu 44: `return` trong `finally` (đáp án 50); các phương án nhiễu do người sửa viết |
| `oop-20232-q45` | MCQ | OOP-04-KhoiTaoDT | 3 | 20232 Câu 45: nơi gọi được `super()`/`this()` |
| `oop-20232-q49` | MCQ | OOP-04-KhoiTaoDT | 2 | 20232 Câu 49: giá trị mặc định `0` và `null`; PDF có 5 phương án, bỏ `0 và undefined` |
| `oop-20232-q58` | MCQ | OOP-10-Exception | 6 | 20232 Câu 58: ngoại lệ trong `catch`; PDF có 6 phương án, chọn 4 |

Đã loại khỏi đợt 2 vì **trùng** câu đã có (xác nhận bằng cách so từng mệnh đề): 20241 Câu 26 và 20232 Câu 42 (= `oop-20221-q29`),
20241 Câu 34 / 20232 Câu 48 (= `oop-20221-q11`), 20232 Câu 1 (= `oop-20221-q05`), Câu 83 (= `oop-20221-q20`),
Câu 84 (= `oop-20221-q23`), Câu 96–100 (= `oop-20202-q07..q11`), Câu 59 (= `oop-img-q16`).

Độ khó của 33 câu đã được thêm vào [`difficulty-ratings.csv`](../reference/difficulty-ratings.csv).

## 5. Nhập lên Neon

- Đợt 1: `+19 mới, 0 cập nhật, 0 lỗi`.
- Đợt 2: `+14 mới, 0 cập nhật, 19 bỏ qua, 0 lỗi` (19 câu đợt 1 giữ nguyên; 87 câu đã duyệt và 10 đề không thay đổi).
- Cả 33 câu ở trạng thái `PENDING`: admin cần **Duyệt** trên trang Ngân hàng (có thể tick chọn nhiều câu hoặc bấm "Chọn tất cả câu chờ duyệt" rồi "Duyệt N câu đã chọn") trước khi dùng để tạo đề. **Cập nhật 2026-12-06:** kiểm tra Neon cho thấy cả 33 câu đã `APPROVED` (ngân hàng 120 câu, không còn câu chờ duyệt); xem [`../operations/database.md`](../operations/database.md).

## 6. Điều còn chưa chắc / việc nên làm

1. Các phương án nhiễu bổ sung (ở `oop-20241-q22`, `q25`, `q27`, `oop-20232-q44`) do người sửa viết để đủ 4 lựa chọn; đáp án đúng đều lấy từ PDF.
2. Với câu có nhiều hơn 4 phương án/mệnh đề trong PDF, đã chọn 4 phương án giữ nguyên đáp án đúng (ghi chú ở bảng trên).
3. Khoảng 70 câu của PDF 20232 (đề dạng ảnh) và các PDF 20202, 20211, 20222, 20231 chưa được trích; có thể làm tiếp theo cách đọc ảnh từng trang rồi đối chiếu để tránh trùng với ngân hàng.
4. Bài tập tổng hợp còn các bài "Constructor chaining" (Bài 1–4) chưa chuyển thành câu hỏi; các câu có mã nguồn nằm trong ảnh (Câu 6–10) cần xem ảnh trước khi nhập.
