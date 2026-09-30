# TXT v1.1 – Format upload cho SmartExam (người gõ tay)

File `.txt` UTF-8. Hệ thống extract ra JSON chuẩn (mục 6.2 plan.md) rồi mới insert DB.
Dùng script `tools/extract_txt.py` để convert + validate trước khi upload.

## 1. Cấu trúc file

```text
#TOPIC: <mã topic theo §6.3, vd OOP-02-DongGoi>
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
#TOPIC: OOP-02-DongGoi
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
#TOPIC: OOP-03-KeThua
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
