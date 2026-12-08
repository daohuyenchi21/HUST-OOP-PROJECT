# Định dạng file câu hỏi (JSON v2)

Đây là **định dạng chính thức** để soạn và upload câu hỏi vào SmartExam: file `.json`, mã hóa UTF-8
(TXT v2 cũ chỉ còn tương thích ngược, xem phụ lục cuối trang). SmartExam đọc file qua `JsonExtractor`; dữ liệu đọc được đi qua **cùng một bộ kiểm tra
ngữ nghĩa** (`BankValidator`) nên mọi đường nhập (upload file, dán nội dung, dòng lệnh) đều chấp nhận
và từ chối đúng cùng một tập câu. Chỉ Admin có quyền nhập và duyệt câu hỏi.

Nguyên tắc: **đọc chặt, báo lỗi rõ**. Field sai kiểu, thiếu field bắt buộc, giá trị ngoài phạm vi đều
bị báo lỗi kèm số thứ tự câu (`block`) và mã lỗi, không bị bỏ qua âm thầm. Một câu lỗi chỉ làm mất câu
đó, các câu đúng trong cùng file vẫn được nhập.

## 1. Cấu trúc file

Dạng đầy đủ — một object gốc có `questions` là mảng các câu hỏi:

```json
{
  "schema": 2,
  "course": "IT3100",
  "topic": "OOP-03-TruuTuongDongGoi",
  "tags": ["midterm"],
  "questions": [
    {
      "id": "oop-20221-q07",
      "type": "MCQ",
      "difficulty": 2,
      "source": "OOP cuối kì 20221, trang 3",
      "tags": ["code-tracing"],
      "content": "Đoạn code sau in ra gì?\n```java\nSystem.out.println(1);\n```",
      "options": ["1", "2", "3", "4"],
      "answer": 0,
      "solution": "Bắt buộc.",
      "hint": "...",
      "analysis": "...",
      "reasoning": "...",
      "explanations": {"B": "vì sao B sai"}
    },
    {
      "type": "TF",
      "content": "...",
      "statements": [
        {"text": "...", "answer": true},
        {"text": "...", "answer": false},
        {"text": "...", "answer": true},
        {"text": "...", "answer": false}
      ],
      "solution": "..."
    }
  ]
}
```

Dạng ngắn — file chỉ chứa một **mảng** câu hỏi, không có object gốc (không có `schema`/`course`/
`topic`/`tags` dùng chung, mỗi câu phải tự khai các trường này nếu cần):

```json
[
  {"type": "MCQ", "course": "IT3100", "topic": "OOP-03-TruuTuongDongGoi", "content": "...",
   "options": ["...", "...", "...", "..."], "answer": 0, "solution": "..."}
]
```

Một file có thể chứa **bao nhiêu câu hỏi cũng được** (không giới hạn số câu, chỉ giới hạn dung
lượng file — xem §9); đây là cách chuẩn để nhập hàng loạt câu hỏi trong một lần.

## 2. Trường cấp gốc (chỉ áp dụng cho dạng object)

| Trường | Ý nghĩa |
|---|---|
| `schema` | Hằng số `2`, chỉ mang tính ghi chú. **Không bị kiểm tra** khi nhập. |
| `course` | Môn của các câu không tự khai `course` riêng. Bỏ qua nếu hệ thống chỉ có một môn. |
| `topic` | Topic của các câu không tự khai `topic` riêng. |
| `tags` | Mảng tag dùng chung, gộp với `tags` riêng của từng câu; chuẩn hóa chữ thường. |
| `questions` | Bắt buộc nếu gốc là object: mảng các câu hỏi. |

Mỗi câu hỏi có thể ghi `course`, `topic`, `tags` riêng để override giá trị ở gốc; nếu không ghi thì
kế thừa từ gốc.

## 3. Trường của một câu hỏi

### Chung (MCQ và TF)

| Trường | Bắt buộc | Ghi chú |
|---|---|---|
| `type` | **có** | `"MCQ"` hoặc `"TF"`, không phân biệt hoa thường |
| `content` | **có** | Đề bài, chuỗi có thể chứa `\n` và khối code |
| `solution` | **có** | Lời giải chính |
| `id` | không | Khóa ổn định, xem §6. Chữ, số, `.`, `_`, `-`, tối đa 64 ký tự |
| `difficulty` | không | `1`–`10`, mặc định `1` (xem [`difficulty.md`](difficulty.md)) |
| `course`, `topic` | không | Override giá trị kế thừa từ gốc |
| `tags` | không | Mảng chuỗi, gộp với `tags` của gốc |
| `source` | không | Nguồn gốc, ví dụ file đề và số trang |
| `hint`, `analysis`, `reasoning` | không | Ba nấc còn lại của tutorial |

### MCQ

| Trường | Bắt buộc | Ghi chú |
|---|---|---|
| `options` | **có** | Mảng đúng **4** chuỗi lựa chọn |
| `answer` | **có** | Chỉ số đáp án đúng, số nguyên **0–3** (ứng với `options[answer]`) |
| `explanations` | không | Object, khóa là `"A"`–`"D"`, giá trị là lời giải thích riêng từng lựa chọn sai |

### TF

| Trường | Bắt buộc | Ghi chú |
|---|---|---|
| `statements` | **có** | Mảng đúng **4** object `{"text": "...", "answer": true/false, "explanation": "..."}` |
| `statements[i].answer` | **có** | Giá trị đúng/sai (boolean), không chấp nhận chuỗi |
| `statements[i].explanation` | không | Giải thích riêng cho mệnh đề đó |

## 4. Code trong câu hỏi

Khối mã nằm ngay trong chuỗi `content` (hoặc `hint`/`analysis`/`reasoning`/`solution`/lựa chọn/mệnh
đề), dùng ` ``` ` và xuống dòng `\n` như JSON chuẩn:

```json
{"content": "Đoạn code sau in ra gì?\n```java\nclass Counter { static int count = 0; }\nSystem.out.println(Counter.count);\n```"}
```

- Toàn bộ nội dung một trường luôn là một chuỗi JSON duy nhất (escape `\n`, `\"`...).
- Giao diện hiển thị khối nằm giữa hai dòng ` ``` ` bằng phông đơn cách, giữ nguyên xuống dòng và thụt
  lề bên trong.

## 5. Kiểm tra ngữ nghĩa

Áp dụng cho mọi câu hỏi sau khi đọc xong:

- `content` và `solution` không rỗng; đủ 4 lựa chọn/mệnh đề, không rỗng.
- Các lựa chọn/mệnh đề không trùng nhau (so sánh không phân biệt hoa thường, bỏ khoảng trắng thừa):
  `DUPLICATE_OPTION`.
- MCQ có đúng một đáp án đúng; TF có đủ 4 giá trị: `BAD_ANSWER`.
- Độ dài: đề ≤ 5000 ký tự, lựa chọn ≤ 1000, mỗi trường giải thích ≤ 5000: `TOO_LONG`.
- Tag: chữ, số, `_`, `-`, không khoảng trắng, tối đa 32 ký tự: `BAD_TAG`. Quá 8 tag/câu: cảnh báo.

## 6. ID và nhập lại cùng một file

Nhập lại một file là an toàn:

| Tình huống | Kết quả |
|---|---|
| Câu có `id` chưa tồn tại trong môn | Thêm mới, trạng thái `PENDING` |
| Câu có `id` đã tồn tại, nội dung **không đổi** | Bỏ qua (`skipped`) |
| Câu có `id` đã tồn tại, nội dung **đổi** (kể cả chỉ đổi độ khó, tag, lời giải hay nguồn) | **Ghi đè** câu cũ: giữ nguyên id trong DB, thay nội dung, độ khó, lời giải, tag và tạo lại các lựa chọn. Nếu câu đang `APPROVED` thì về `PENDING` kèm cảnh báo `REAPPROVAL`, nên phải duyệt lại |
| Câu không có `id`, **hoặc có `id` mới**, mà trùng nội dung (loại, đề, lựa chọn, đáp án) với một câu khác đã có trong cùng môn | Bỏ qua, cảnh báo `DUPLICATE_CONTENT`; câu đã có được giữ nguyên, **không bị ghi đè** (tag, độ khó của bản mới không được áp dụng) |
| Hai câu cùng `id` trong một file | Câu sau bị `DUPLICATE_ID` |

`id` duy nhất trong một môn. Nên đặt có quy ước, ví dụ `oop-20221-q07` (môn–kì thi–số câu).
Câu đã có `id` thì sửa trong file rồi nhập lại thay vì sửa tay trong DB, để file luôn là nguồn gốc.

## 7. Nhiều môn học

- Mỗi môn có **mã** (ví dụ `IT3100`, `MAT101`) do Admin đặt khi tạo môn, và tập topic riêng. Mã topic
  chỉ duy nhất **trong một môn**, hai môn có thể cùng có topic `Chuong-1`.
- Hệ thống có một môn: có thể bỏ `course`. Có nhiều môn mà thiếu `course` (ở gốc và ở từng câu):
  `AMBIGUOUS_COURSE` (không đoán). Mã không tồn tại: `UNKNOWN_COURSE`, thông báo liệt kê các môn có sẵn.
- Topic không tồn tại: `UNKNOWN_TOPIC`, thông báo gợi ý tối đa 3 topic gần nhất.
- Tag chưa có trong hệ thống vẫn được tạo, kèm cảnh báo `NEW_TAG` một lần cho mỗi tag mới để bắt lỗi
  gõ sai (`midtrem`).

## 8. Mã lỗi và cảnh báo

Lỗi (câu bị bỏ):

| Mã | Nguyên nhân |
|---|---|
| `BAD_JSON` | File không phải JSON hợp lệ (lỗi cú pháp, thiếu mảng `questions`) |
| `BAD_FIELD` | Một trường có kiểu dữ liệu sai (ví dụ `answer` không phải số) |
| `BAD_TYPE` | `type` không phải `MCQ`/`TF` |
| `MISSING_FIELD` | Thiếu `content`, `solution`, hoặc không đúng 4 `options`/`statements` |
| `BAD_ANSWER` | `answer` ngoài 0–3, TF thiếu `answer` cho một mệnh đề, hoặc MCQ không đúng một đáp án đúng |
| `MISSING_TOPIC` | Thiếu `topic` (ở câu và ở gốc) |
| `BAD_DIFFICULTY`, `BAD_ID` | `difficulty` ngoài 1–10, `id` sai định dạng |
| `DUPLICATE_OPTION`, `BAD_TAG`, `TOO_LONG` | Xem §5 |
| `UNKNOWN_COURSE`, `AMBIGUOUS_COURSE`, `UNKNOWN_TOPIC` | Xem §7 |
| `DUPLICATE_ID` | Xem §6 |

Cảnh báo (không chặn): `NEW_TAG`, `TOO_MANY_TAGS`, `DUPLICATE_CONTENT`, `REAPPROVAL`, và
`LOW_COVERAGE` (chỉ do `check_bank`).

## 9. Nhập vào hệ thống

- **Qua giao diện web** (Admin → Ngân hàng → **+ Nhập câu hỏi**, chọn một hoặc nhiều file, **Kiểm tra trước**, rồi **Tải lên và nhập**). Kiểm tra trước hiện **bảng xem trước từng câu** (Mới / Cập nhật / Bỏ qua / Lỗi, bấm để xem đủ nội dung, câu cập nhật có so sánh Trước/Sau với bản đang có, câu lỗi hiện lý do và JSON gốc):
  xem [`../guides/admin-guide.md`](../guides/admin-guide.md). Mỗi file ≤ 2 MB; mỗi file được xử lý độc lập.
- **Qua API** (`POST /api/materials/upload`, `/api/questions/import`, `/api/questions/validate`): xem [`api.md`](api.md).
  Mỗi request chỉ nhận một file.
- Câu mới luôn ở `PENDING`; Admin duyệt thành `APPROVED` thì mới dùng được để tạo đề. Bản file đã upload được giữ tại `data/materials/` để truy vết nguồn.

### Kiểm tra bằng dòng lệnh (`check_bank`, không ghi DB)

Chạy tại thư mục `PROJECT` (cần JDK 17+ và Maven):

```bash
tools/check_bank.sh data/samples                        # Linux/macOS/Git Bash
tools\check_bank.cmd data\samples                       # Windows
tools/check_bank.sh --db smartexam.db --strict bank/    # kiểm tra trên bản sao DB thật
```

| Tùy chọn | Ý nghĩa |
|---|---|
| `--db <file>` | Dùng môn, topic, tag và câu đã có của DB thật (trên bản sao). Mặc định: DB tạm với môn OOP mẫu |
| `--min N` | Cảnh báo `LOW_COVERAGE` cho topic dưới N câu (mặc định 5) |
| `--strict` | Coi cảnh báo là lỗi |

Kết quả gồm số câu mới/cập nhật/bỏ qua của từng file, lỗi dạng `file [MÃ] (câu n) mô tả`, bảng
độ phủ topic × loại × độ khó, và mã thoát `0` (đạt) hoặc `1` (có lỗi). Lệnh này **không bao giờ ghi
vào DB thật đang chạy** — chỉ dùng để kiểm tra trước khi upload qua web.

## Phụ lục: TXT v2 (định dạng cũ, chỉ để tương thích ngược)

`TxtExtractor` vẫn đọc được TXT v2 và đi qua cùng bộ kiểm tra như JSON, nhưng định dạng này không được khuyến nghị cho dữ liệu mới.

- `#COURSE` chọn môn (bỏ qua nếu hệ thống chỉ có một môn); `#TOPIC` bắt buộc trước block đầu và chỉ duy nhất trong một môn.
- `#TAGS` của file và `TAGS:` của block được **gộp** (union), chữ thường.
- Block kết thúc bằng `---`. Header `[MCQ|D:1|ID:khóa-ổn-định]` hoặc `[TF|D:2]` (`D` là độ khó 1–10).
- MCQ: `Q`, `A`–`D`, `ANS` (A–D). TF: `Q`, `a`–`d`, `ANS` (ví dụ `D S D S`). `SOLUTION` bắt buộc.
- Tùy chọn: `HINT`, `ANALYSIS`, `REASONING`, `EXPLAIN_A..D`, `SRC`. Dòng tiếp nối giữ xuống dòng; code đặt trong khối ```` ``` ````.
- Đọc chặt: dòng lạ, khóa lạ, chỉ thị lạ, tham số header lạ đều báo lỗi có số dòng và mã lỗi. Sai một block thì bỏ block đó, giữ các block đúng.
- `ID` cho phép nhập lại an toàn (cập nhật tại chỗ); câu không có `ID` bị bỏ qua nếu trùng nội dung.

Ví dụ (khớp `data/samples/sample_mixed.txt`):

```text
#SCHEMA: 2
#COURSE: IT3100
#TOPIC: OOP-03-TruuTuongDongGoi
#TAGS: midterm, ly-thuyet
[MCQ|D:1|ID:sample-mcq-dong-goi]
TAGS: midterm, code-tracing
Q: Tính đóng gói là gì?
A. Che giấu dữ liệu bên trong đối tượng
B. Kế thừa từ lớp cha
C. Đa hình lúc runtime
D. Trừu tượng hóa giao diện
ANS: A
HINT: Nhớ 4 tính chất OOP.
SOLUTION: A đúng vì đóng gói là che giấu dữ liệu. B/C/D là tính chất khác.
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
SOLUTION: a-Đúng, b-Sai, c-Đúng, d-Sai.
---
```

Chuyển TXT sang JSON: `tools/check_bank.sh --to-json out.json file.txt`.
