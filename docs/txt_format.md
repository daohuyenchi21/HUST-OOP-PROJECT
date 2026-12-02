# TXT v2 – Giao thức nhập câu hỏi cho SmartExam

File `.txt` dùng UTF-8 (BOM và CRLF đều được chấp nhận). SmartExam đọc trực tiếp TXT và JSON;
cả hai đi qua **cùng một bộ kiểm tra** (`BankValidator`) nên luôn chấp nhận và từ chối đúng cùng
một tập câu. Chỉ Admin có quyền nhập và duyệt câu hỏi.

Nguyên tắc: **đọc chặt, báo lỗi rõ**. Dòng lạ, key gõ sai, header sai tham số đều bị báo lỗi kèm
số dòng và mã lỗi, không bị bỏ qua âm thầm. Một block lỗi chỉ làm mất block đó, các block đúng
vẫn được nhập.

## 1. Cấu trúc file

~~~~text
#SCHEMA: 2                # tùy chọn, ghi để phiên bản sau nhận ra
#COURSE: IT3100           # mã môn; bỏ qua nếu hệ thống chỉ có một môn
#TOPIC: OOP-03-TruuTuongDongGoi
#TAGS: midterm, ly-thuyet # áp dụng cho các block sau

[MCQ|D:2|ID:oop-20221-q07]  # loại | độ khó 1-3 (mặc định 1) | ID ổn định (tùy chọn)
SRC: OOP cuối kì 20221, trang 3
TAGS: code-tracing          # tùy chọn, gộp với #TAGS của file
Q: Đoạn code sau in ra gì?
```java
System.out.println(1);
```
A. 1
B. 2
C. 3
D. 4
ANS: A
HINT: ...
ANALYSIS: ...
REASONING: ...
SOLUTION: ...               # bắt buộc
EXPLAIN_B: vì sao B sai     # tùy chọn, mỗi lựa chọn một dòng
---
~~~~

Block kết thúc bằng dòng `---`. Dòng `---` **luôn** kết thúc block, kể cả khi đang ở trong khối code.

## 2. Chỉ thị cấp file

| Chỉ thị | Ý nghĩa |
|---|---|
| `#SCHEMA: 2` | Phiên bản giao thức. Chấp nhận `1`, `1.1`, `2`; giá trị khác là lỗi `BAD_SCHEMA`. |
| `#COURSE: <mã>` | Môn của các block sau (mã hoặc tên môn, không phân biệt hoa thường). Đổi `#COURSE` sẽ **xóa `#TOPIC` hiện tại**, vì mã topic chỉ duy nhất trong một môn. |
| `#TOPIC: <mã topic>` | Topic của các block sau. Bắt buộc có trước block đầu tiên. |
| `#TAGS: a, b` | Tag chung cho các block sau, chuẩn hóa chữ thường. |

Chỉ thị có thể đặt trước bất kỳ block nào để đổi giá trị cho các block tiếp theo. Dòng bắt đầu bằng
`##`, `# ` (dấu `#` rồi khoảng trắng) hoặc `//` ở ngoài block là chú thích. Chỉ thị khác (ví dụ gõ
nhầm `#TOPC:`) là lỗi `UNKNOWN_DIRECTIVE`.

## 3. Block

### Header

`[MCQ]`, `[TF]`, kèm tham số tùy chọn cách nhau bằng `|`:

| Tham số | Ý nghĩa |
|---|---|
| `D:1` – `D:3` | Độ khó, mặc định 1. Giá trị khác là `BAD_DIFFICULTY`. |
| `ID:<mã>` | Khóa ổn định, xem §6. Chữ, số, `.`, `_`, `-`, tối đa 64 ký tự. |

Sau header được phép có chú thích `# ...`. Tham số lạ là `BAD_HEADER`.

### Field

| Field | MCQ | TF | Ghi chú |
|---|---|---|---|
| `Q:` | bắt buộc | bắt buộc | Đề bài, có thể nhiều dòng và có khối code |
| `A.` `B.` `C.` `D.` | bắt buộc (chữ **hoa**) | – | Lựa chọn, có thể nhiều dòng |
| `a.` `b.` `c.` `d.` | – | bắt buộc (chữ **thường**) | Bốn mệnh đề |
| `ANS:` | `A`–`D` (đúng một đáp án) | 4 giá trị `Đ`/`S` theo thứ tự a–d | TF chấp nhận `Đ/S`, `D/S`, `T/F`, `ĐÚNG/SAI` |
| `SOLUTION:` | **bắt buộc** | **bắt buộc** | Lời giải chính |
| `HINT:` `ANALYSIS:` `REASONING:` | tùy chọn | tùy chọn | Ba nấc còn lại của tutorial |
| `EXPLAIN_A:`…`EXPLAIN_D:` | tùy chọn | `EXPLAIN_a:`… | Giải thích riêng từng ý |
| `TAGS:` | tùy chọn | tùy chọn | Gộp với `#TAGS` của file |
| `SRC:` | tùy chọn | tùy chọn | Nguồn gốc, ví dụ file đề và số trang |

Key không phân biệt hoa thường. Mỗi field chỉ xuất hiện một lần (`DUPLICATE_KEY`). Một dòng chữ hoa
kết thúc bằng `:` mà không phải key hợp lệ (ví dụ `HIN:`) là `UNKNOWN_KEY`, để lỗi gõ sai không bị
nuốt vào field trước.

### Dòng tiếp nối

Dòng không bắt đầu bằng key được nối vào field ngay trước (xuống dòng được giữ nguyên) với các field
`Q`, lựa chọn/mệnh đề, `HINT`, `ANALYSIS`, `REASONING`, `SOLUTION`, `SRC`, `EXPLAIN_x`. Sau `ANS:`
hoặc `TAGS:` không có dòng tiếp nối (`UNRECOGNIZED_LINE`).

## 4. Code trong câu hỏi

Đặt code trong khối ` ``` ` để giữ nguyên xuống dòng, thụt lề và để các dòng như
`System.out.println(x);` hay `Dog.bark();` không bị hiểu nhầm là key:

~~~text
Q: Đoạn code sau in ra gì?
```java
class Counter { static int count = 0; }
System.out.println(Counter.count);
```
A. 0
~~~

- Dòng mở là ` ```ngôn-ngữ ` (ngôn ngữ tùy chọn), dòng đóng là ` ``` ` đứng riêng.
- Khối code chỉ nằm trong field có dòng tiếp nối (không đứng riêng, không sau `ANS`/`TAGS`):
  `FENCE_OUTSIDE_FIELD`. Quên dòng đóng: `UNCLOSED_FENCE`.
- Bên trong khối code mọi dòng được giữ nguyên, kể cả dòng giống key hoặc giống `A.`; ngoại lệ duy
  nhất là dòng `---`.
- Giao diện hiển thị khối code bằng phông đơn cách. Ngoài khối code, mỗi dòng tiếp nối bị cắt khoảng
  trắng hai đầu.

## 5. Kiểm tra ngữ nghĩa (áp dụng cho cả TXT và JSON)

- `Q` và `SOLUTION` không rỗng; đủ 4 lựa chọn/mệnh đề, không rỗng.
- Các lựa chọn/mệnh đề không trùng nhau (so sánh không phân biệt hoa thường, bỏ khoảng trắng thừa):
  `DUPLICATE_OPTION`.
- MCQ có đúng một đáp án đúng; TF có đủ 4 giá trị: `BAD_ANSWER`.
- Độ dài: đề ≤ 5000 ký tự, lựa chọn ≤ 1000, mỗi trường giải thích ≤ 5000: `TOO_LONG`.
- Tag: chữ, số, `_`, `-`, không khoảng trắng, tối đa 32 ký tự: `BAD_TAG`. Quá 8 tag/câu: cảnh báo.

## 6. ID và nhập lại cùng một file

Nhập lại một file là an toàn:

| Tình huống | Kết quả |
|---|---|
| Câu có `ID` chưa tồn tại trong môn | Thêm mới, trạng thái `PENDING` |
| Câu có `ID` đã tồn tại, nội dung **không đổi** | Bỏ qua (`skipped`) |
| Câu có `ID` đã tồn tại, nội dung **đổi** | Cập nhật tại chỗ (giữ nguyên id trong DB). Nếu câu đang `APPROVED` thì về `PENDING` kèm cảnh báo `REAPPROVAL` |
| Câu không có `ID`, trùng nội dung (loại, đề, lựa chọn, đáp án) với câu đã có trong cùng môn | Bỏ qua, cảnh báo `DUPLICATE_CONTENT` |
| Hai block cùng `ID` trong một file | Block sau bị `DUPLICATE_ID` |

`ID` duy nhất trong một môn. Nên đặt có quy ước, ví dụ `oop-20221-q07` (môn–kì thi–số câu).
Câu đã có `ID` thì sửa trong file rồi nhập lại thay vì sửa tay trong DB, để file luôn là nguồn gốc.

## 7. Nhiều môn học

- Mỗi môn có **mã** (ví dụ `IT3100`, `MAT101`) do Admin đặt khi tạo môn, và tập topic riêng. Mã topic
  chỉ duy nhất **trong một môn**, hai môn có thể cùng có topic `Chuong-1`.
- Hệ thống có một môn: có thể bỏ `#COURSE`. Có nhiều môn mà thiếu `#COURSE`: `AMBIGUOUS_COURSE`
  (không đoán). Mã không tồn tại: `UNKNOWN_COURSE`, thông báo liệt kê các môn có sẵn.
- Topic không tồn tại: `UNKNOWN_TOPIC`, thông báo gợi ý tối đa 3 topic gần nhất.
- Tag chưa có trong hệ thống vẫn được tạo, kèm cảnh báo `NEW_TAG` một lần cho mỗi tag mới để bắt lỗi
  gõ sai (`midtrem`).

## 8. Mã lỗi và cảnh báo

Lỗi (block bị bỏ):

| Mã | Nguyên nhân |
|---|---|
| `NO_BLOCKS` | File không có header `[MCQ]`/`[TF]` nào |
| `UNKNOWN_DIRECTIVE`, `BAD_SCHEMA` | Chỉ thị `#...` không tồn tại, `#SCHEMA` không hỗ trợ |
| `OUTSIDE_BLOCK` | Dòng nằm ngoài block (thiếu header hoặc thiếu `---`) |
| `BAD_HEADER`, `BAD_DIFFICULTY`, `BAD_ID` | Tham số header sai |
| `UNKNOWN_KEY`, `DUPLICATE_KEY`, `UNRECOGNIZED_LINE` | Key lạ, lặp key, dòng không thuộc field nào |
| `UNCLOSED_FENCE`, `FENCE_OUTSIDE_FIELD` | Khối code sai |
| `MISSING_TOPIC`, `MISSING_FIELD` | Thiếu topic, `Q`, `SOLUTION`, `ANS`, lựa chọn |
| `BAD_ANSWER`, `DUPLICATE_OPTION`, `BAD_TAG`, `TOO_LONG` | Xem §5 |
| `UNKNOWN_COURSE`, `AMBIGUOUS_COURSE`, `UNKNOWN_TOPIC` | Xem §7 |
| `DUPLICATE_ID` | Xem §6 |
| `BAD_JSON`, `BAD_FIELD`, `BAD_TYPE` | Chỉ với JSON |

Cảnh báo (không chặn): `NEW_TAG`, `TOO_MANY_TAGS`, `DUPLICATE_CONTENT`, `REAPPROVAL`, và
`LOW_COVERAGE` (chỉ do `check_bank`).

## 9. Kiểm tra trước khi nhập: `check_bank`

Một lệnh kiểm tra cả thư mục, chạy đúng quy trình nhập của ứng dụng nhưng trên DB tạm (hoặc bản sao
DB), nên không bao giờ làm đổi dữ liệu thật. Chạy tại `PROJECT` (cần JDK 17 và Maven 3.9+):

```bash
tools/check_bank.sh data/samples                       # Linux/macOS/Git Bash
tools\check_bank.cmd data\samples                      # Windows
tools/check_bank.sh --db smartexam.db --strict bank/   # kiểm tra trên bản sao DB thật
tools/check_bank.sh --to-json out.json de-moi.txt      # xuất JSON v2 các câu hợp lệ
```

| Tùy chọn | Ý nghĩa |
|---|---|
| `--db <file>` | Dùng môn, topic, tag và câu đã có của DB thật (trên bản sao). Mặc định: DB tạm với môn OOP mẫu |
| `--min N` | Cảnh báo `LOW_COVERAGE` cho topic dưới N câu (mặc định 5) |
| `--strict` | Coi cảnh báo là lỗi |
| `--to-json <file>` | Ghi các câu hợp lệ ra JSON v2 |

Kết quả gồm số câu mới/cập nhật/bỏ qua của từng file, lỗi dạng `file:dòng [MÃ] (block n) mô tả`, bảng
độ phủ topic × loại × độ khó, và mã thoát `0` (đạt) hoặc `1` (có lỗi). Trong ứng dụng, Admin dùng nút
**Kiểm tra trước (không lưu)** ở màn **Ngân hàng → Nhập câu hỏi** (API `POST /api/questions/validate`
và `POST /api/materials/upload?dryRun=true`).

## 10. JSON v2

Mỗi câu có thể ghi `course`, `topic`, `tags` riêng hoặc kế thừa từ gốc file:

```json
{
  "schema": 2,
  "course": "IT3100",
  "topic": "OOP-03-TruuTuongDongGoi",
  "tags": ["midterm"],
  "questions": [
    {"id": "oop-20221-q07", "type": "MCQ", "difficulty": 2, "source": "OOP cuối kì 20221, trang 3",
     "content": "Đề bài (có thể chứa khối ``` như TXT)", "options": ["...", "...", "...", "..."], "answer": 0,
     "solution": "...", "hint": "...", "explanations": {"B": "vì sao B sai"}},
    {"type": "TF", "content": "...", "statements": [{"text": "...", "answer": true}, "... đủ 4 ý ..."],
     "solution": "..."}
  ]
}
```

`answer` của MCQ là chỉ số 0–3. File JSON cũ (v1, không có `id`/`source`/`course`) vẫn đọc được.

## 11. Thay đổi so với TXT v1.1

Các thay đổi có thể làm một file v1.1 cũ báo lỗi, hãy chạy `check_bank` trên thư mục cũ:

- Lựa chọn MCQ phải là chữ **hoa** `A.`–`D.`, mệnh đề TF là chữ **thường** `a.`–`d.` (v1.1 tự đổi
  hoa/thường). Dòng sai kiểu rơi vào dòng tiếp nối của field trước, nên cho phép viết danh sách `a. b.`
  ngay trong đề MCQ.
- Key chỉ hợp lệ khi viết `KEY:`; không còn chấp nhận `Q.`.
- Dòng tiếp nối giữ xuống dòng (v1.1 nối bằng dấu cách) và có thêm dòng tiếp nối cho lựa chọn.
- `SOLUTION` bắt buộc (v1.1 ghi nhầm là tùy chọn trong tài liệu nhưng code luôn bắt buộc).
- Dòng lạ ngoài block, chỉ thị lạ, key chữ hoa lạ, tham số header lạ giờ là lỗi, không còn bị bỏ qua.
- Bảng đặt tên topic cũ (`OOP-02-DongGoi`, `OOP-03-KeThua`) đã bỏ, dùng mã topic chính thức.
- `tools/extract_txt.py` đã bỏ: dùng `check_bank --to-json` để chuyển TXT sang JSON bằng đúng bộ đọc của ứng dụng.

## 12. Từ file TXT đến đề thi

1. Soạn file TXT theo đặc tả trên, chạy `check_bank` cho đến khi không còn lỗi.
2. Admin mở **Ngân hàng**, chọn **Nhập câu hỏi**, dùng **Kiểm tra trước** rồi **Tải lên và nhập**.
3. Đọc báo cáo: số câu mới/cập nhật/bỏ qua, lỗi (kèm dòng) và cảnh báo.
4. Duyệt câu `PENDING` thành `APPROVED`; chỉ câu `APPROVED` được dùng để tạo đề.
5. Mở **Tạo đề**, chọn môn học (trùng với `#COURSE`/`course` của file đã nhập), rồi chọn loại đề, số câu, thời gian, strategy, topic và tag. Đề được phát hành ngay.

Bản file đã upload được giữ tại `data/materials/` để truy vết nguồn nhập.
