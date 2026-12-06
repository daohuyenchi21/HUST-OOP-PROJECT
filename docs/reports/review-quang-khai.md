# Báo cáo rà soát `data/OOP Tests/quang-khai` (đề giữa kỳ 20251)

Thư mục gồm hai file thô `de1.json` và `de2.json` (mỗi file 40 câu MCQ, đề giữa kỳ OOP 20251, DE1 và DE2). Cả 80 câu đều cùng chủ đề
`OOP-03-TruuTuongDongGoi`, cùng độ khó 3 và chỉ có tag `midterm`, `20251`. Báo cáo này ghi cách xử lý; bản thô giữ ở `quang-khai/raw/`.
Kết quả: **67 câu** trong `de1.json` (37) và `de2.json` (30), `check_bank` báo **0 lỗi**, chưa nhập vào Neon.

## 1. Cách kiểm tra đáp án

- Mọi câu có mã nguồn (khoảng 50 đoạn) được **biên dịch và chạy bằng JDK** để đối chiếu với đáp án; các câu lý thuyết được đối chiếu với đặc tả Java.
- Không có bản gốc của đề 20251 trong máy, nên đáp án gốc lấy từ bảng đáp án đi kèm file thô và chỉ đổi khi chạy thật hoặc đặc tả chứng minh nó sai.

## 2. Đáp án gốc sai hoặc không xác định (đã xử lý)

| Câu | Vấn đề | Xử lý |
|---|---|---|
| de2-q16 | Chọn phát biểu SAI, đáp án gốc "Không có phương án nào sai". Nhưng `throw new NullPointerException()` không cần `throws` (unchecked), nên phát biểu D mới là sai | Đáp án đúng là D; thay phương án "không có phương án nào sai" bằng một phát biểu đúng |
| de2-q34 | Đáp án gốc "Error không thể bắt được" không đúng kỹ thuật (có thể `catch (StackOverflowError)`, chính de1-q35 làm vậy) | Diễn đạt lại: Error là sự cố nghiêm trọng của JVM, thường không nên bắt hay khôi phục |
| de2-q23 | Đáp án gốc "cả hai assertion đều pass" chỉ đúng khi **không** bật `-ea`; câu gốc không nêu | Thêm điều kiện "chạy bằng lệnh java thông thường"; nếu đề gốc ngầm hiểu bật `-ea` thì đáp án là B |
| de2-q17 | Đáp án gốc "Lỗi Runtime", nhưng mã là bản của de1-q08 và chạy thật in `12` | Bỏ (trùng de1-q08, giữ bản có đáp án đúng) |
| de2-q25 | Đáp án gốc "tất cả đều đúng", nhưng "OToKhach và DongCo có quan hệ kế thừa" là sai; mã có lỗi cú pháp `private int soLuongMax {}` | Bỏ (cùng bối cảnh với `oop-20202-q03` đã có trong ngân hàng, ở dạng Đúng/Sai) |
| de1-q02 | Đáp án D suy ra bằng loại trừ (A, B, C sai rõ ràng), không có tài liệu gốc để xác nhận | Giữ đáp án gốc, ghi rõ trong lời giải |

## 3. Câu bị thiếu dữ liệu, đã dựng lại

| Câu | Thiếu gì | Cách dựng |
|---|---|---|
| de1-q10 | Không có mã `print` | Viết lại mã varargs theo mô tả; chạy thật cho 122. Ghi chú "cần đối chiếu đề gốc" trong `source` |
| de1-q12 | Mã và phương án bị xáo trộn | Dựng lại mã `Box`/`b.x` với chỗ trống `____`; chỉ `static` in 5, `public`/`final`/để trống ném NPE, `private` lỗi biên dịch |
| de1-q27, q34, q24, q31, q32, q33, q39; de2-q05, q11, q36, q37, q40 | Nhiều hơn 4 phương án bị gộp vào ô D | Rút còn 4 phương án, giữ nguyên đáp án đúng (ghi trong lời giải) |
| de2-q09 | Mã dùng tên viết tắt `Sysout` | Viết lại bằng `System.out.print` để biên dịch được |

## 4. Câu bị loại (13 câu)

| Câu | Lý do |
|---|---|
| de1-q14 | Trùng ý de2-q09 và bản này thiếu kiểu trả về `void` (lỗi cú pháp ngoài ý đề) |
| de1-q28, de1-q30 | Thiếu mã nguồn trong bản PDF, không xác minh được |
| de2-q01, q07, q19, q21, q24, q35, q38, q39 | Trùng với câu cùng nội dung ở de1 (q10, q33, q17, q26, q38, q01, q36, q39) |
| de2-q17, de2-q25 | Xem mục 2 |

Không câu nào trong 67 câu còn lại trùng với 87 câu IT3100 hoặc 33 câu của `04-12.json` (đã dò bằng độ giống nội dung và bằng `check_bank --db`).

## 5. Phân loại và tag

| Chủ đề | Số câu | | Độ khó | Số câu |
|---|---:|---|---|---:|
| OOP-02-JavaUML | 16 | | 1–3 (dễ) | 37 |
| OOP-10-Exception | 13 | | 4–5 (vừa) | 18 |
| OOP-08-DaHinh | 8 | | 6–7 (khó) | 12 |
| OOP-03-TruuTuongDongGoi | 7 | | | |
| OOP-07-KyThuatKeThua | 7 | | | |
| OOP-09-Generic | 4 | | | |
| OOP-04, OOP-05 | 3 + 3 | | | |
| OOP-01, OOP-12 | 2 + 2 | | | |
| OOP-06, OOP-11 | 1 + 1 | | | |

- Chủ đề và độ khó chấm theo [`rubric`](../reference/difficulty.md); mọi câu đều đổi từ mặc định (OOP-03, độ khó 3) sang giá trị theo nội dung.
- Mỗi câu có tối đa 8 tag: `midterm`, `20251`, một **tag kỹ năng** (`code-tracing` 35 câu hoặc `ly-thuyet` 32 câu) và 2–4 tag chuyên đề
  (ví dụ `string-pool`, `compile-error`, `method-resolution`, `try-catch-finally`). Tag chuyên đề ưu tiên dùng lại từ vựng đã có trong ngân hàng.
- `content` chỉ còn phần đề (phương án nằm riêng ở `options`), mã nguồn đặt trong khối ```` ```java ````, mỗi câu có lời giải thật thay cho dòng mẫu "Đáp án theo bảng đáp án kèm đề".

## 6. Việc tiếp theo

1. Đối chiếu các câu đánh dấu "cần đối chiếu đề gốc" (de1-q10, de2-q23) và các câu đã sửa đáp án (de2-q16, q34) với đề giấy nếu có.
2. **Đã nhập vào Neon (2026-12-07):** +67 câu ở trạng thái chờ duyệt (37 từ DE1, 30 từ DE2). Hai file sạch nằm ở `data/banks/IT3100-oop/20251-de1.json`, `20251-de2.json`; bản trong `data/OOP Tests/quang-khai/` là bản làm việc. Còn phải duyệt hàng loạt trên trang Ngân hàng.
   Trước đó Neon từng chứa 78 câu thô cùng `id` (chưa duyệt) và đã được xóa trước khi nhập bản sạch.
3. Chủ đề OOP-01, OOP-06, OOP-11, OOP-12 vẫn rất ít câu.
