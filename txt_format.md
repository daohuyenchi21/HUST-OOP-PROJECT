# TXT v1.1 – Format upload cho SmartExam

File `.txt` dùng UTF-8. SmartExam có thể import trực tiếp file TXT; script
`tools/extract_txt.py` là bước kiểm tra/convert sang JSON tùy chọn trước khi
upload. Chỉ Admin có quyền nhập và duyệt câu hỏi.

## 1. Cấu trúc file

```text
#TOPIC: <mã topic theo §6.3, vd OOP-03-TruuTuongDongGoi>
#TAGS: <tag exam/skill cách nhau dấu phẩy, áp dụng cho các block sau>

[MCQ|D:1] hoặc [TF|D:2]   # header block, D=difficulty 1-3, mặc định 1
TAGS: ...                 # optional, merge union với #TAGS file
Q: ...                    # stem, bắt buộc
A. ... / B. ... / C. ... / D. ...   # chỉ MCQ, bắt buộc đủ 4
a. ... / b. ... / c. ... / d. ...   # chỉ TF cụm 4 ý, bắt buộc đủ 4
ANS: ...                  # MCQ: A|B|C|D. TF: 4 token D/S theo thứ tự a-d, vd "D S D S"
HINT: ...                 # optional, gợi ý ngắn
ANALYSIS: ...             # optional, phân tích đề
REASONING: ...            # optional, chuỗi suy nghĩ
SOLUTION: ...             # optional nhưng khuyến nghị, lời giải chính
EXPLAIN_A: ...            # optional, giải thích riêng đáp án A (tương tự B/C/D, a/b/c/d)
---
```

## 2. Quy tắc

- Mỗi block kết thúc bằng dòng `---`.
- `#TOPIC` bắt buộc phải có trước block đầu tiên. Block nào không có topic -> lỗi.
- `TAGS` file + block merge union, chuẩn hóa lower-case.
- Dòng tiếp nối (không bắt đầu bằng key) được nối vào field trước đó (dùng cho HINT/SOLUTION dài).
- Key không phân biệt hoa thường. `ANS` TF chấp nhận `D/S`, `T/F`, `Đ/S`.
- Sai 1 block chỉ bỏ block đó, vẫn giữ block đúng + báo `errors[]`.

## 3. Ví dụ đầy đủ

```text
#TOPIC: OOP-03-TruuTuongDongGoi
#TAGS: midterm, ly-thuyet
[MCQ|D:1]
TAGS: midterm, code-tracing
Q: Tính đóng gói là gì?
A. Che giấu dữ liệu bên trong đối tượng
B. Kế thừa từ lớp cha
C. Đa hình lúc runtime
D. Trừu tượng hóa giao diện
ANS: A
HINT: Nhớ 4 tính chất OOP.
SOLUTION: A đúng vì đóng gói = che giấu dữ liệu. B/C/D là tính chất khác.
---
#TOPIC: OOP-06-KetTapKeThua
[TF|D:2]
Q: Cho lớp Dog extends Animal, xét các nhận định:
a. Dog kế thừa thuộc tính của Animal
b. Java cho phép Dog extends 2 lớp
c. Có thể override phương thức của Animal
d. Mọi Animal đều là Dog
ANS: D S D S
HINT: Java đơn kế thừa lớp.
SOLUTION: a-Đúng (kế thừa), b-Sai (đơn kế thừa), c-Đúng (override), d-Sai (không phải mọi Animal là Dog).
---
```

## 4. Convert

```bash
python tools/extract_txt.py data/samples/sample_mixed.txt -o data/samples/sample_mixed.json
```

Script trả lỗi nếu block không đúng cấu trúc. File JSON tạo ra có thể được tải
lên SmartExam giống như file TXT.

Ngoài mẫu nhỏ, repository có `data/samples/oop_source_bank_60.json` gồm 60 câu
được chuẩn hóa từ các đề trong `data/OOP Tests/`. Có thể tái tạo và kiểm tra
file này bằng `node tools/build_oop_bank.js`.

## 5. Build và chạy SmartExam

Tại thư mục `PROJECT`, yêu cầu JDK 17+ và Maven 3.9+:

```bash
mvn clean test
mvn package
mvn exec:java
```

Sau khi server báo đã chạy, mở `http://localhost:8080` và đăng nhập Admin
`admin/admin123` nếu database chưa đổi tài khoản mặc định.

## 6. Từ file TXT đến đề thi

1. Admin mở **Ngân hàng** và chọn **Nhập câu hỏi**.
2. Upload file TXT hoặc JSON đã convert.
3. Đọc báo cáo số câu nhập thành công và các block lỗi.
4. Sửa câu nếu cần, sau đó duyệt từng câu từ `PENDING` sang `APPROVED`.
5. Mở **Tạo đề**, chọn loại đề, số câu, thời gian, strategy, topic và tag.
6. Bấm **Tạo đề**. Đề được lưu với người tạo là Admin và phát hành ngay.
7. Admin kiểm tra tại **Đề thi**; Student cũng thấy đề tại mục này và có thể
   chọn **Làm bài**.

Câu hỏi, đề và kết quả được lưu trong `smartexam.db`. Bản file upload được giữ
tại `data/materials/` để truy vết nguồn nhập.
