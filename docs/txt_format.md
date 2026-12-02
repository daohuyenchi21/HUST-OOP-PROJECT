# JSON v2 – Giao thức nhập câu hỏi cho SmartExam

File `.json` dùng UTF-8. SmartExam đọc trực tiếp JSON qua `JsonExtractor`; dữ liệu đọc được đi qua
**cùng một bộ kiểm tra ngữ nghĩa** (`BankValidator`) như mọi nguồn nhập khác, nên quy tắc hợp lệ ở
dưới áp dụng chung. Chỉ Admin có quyền nhập và duyệt câu hỏi.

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

## 2. Trường cấp gốc (chỉ áp dụng cho dạng object)

| Trường | Ý nghĩa |
|---|---|
| `schema` | Ghi chú phiên bản định dạng (`2`). Chỉ mang tính thông tin, **không bị kiểm tra** khi nhập. |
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
| `difficulty` | không | `1`–`3`, mặc định `1` |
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

File JSON cũ (v1, không có `id`/`source`/`course`) vẫn đọc được.

## 4. Code trong câu hỏi

Khối mã nằm ngay trong chuỗi `content` (hoặc `hint`/`analysis`/`reasoning`/`solution`/lựa chọn/mệnh
đề), dùng ` ``` ` và xuống dòng `\n` như JSON chuẩn:

```json
{"content": "Đoạn code sau in ra gì?\n```java\nclass Counter { static int count = 0; }\nSystem.out.println(Counter.count);\n```"}
```

- Vì JSON đã escape chuỗi, không có khái niệm "dòng `---` kết thúc block" hay "field tiếp nối" như
  khi gõ tay dạng dòng — toàn bộ nội dung một trường luôn là một chuỗi duy nhất.
- Giao diện hiển thị khối nằm giữa hai dòng ` ``` ` bằng phông đơn cách, giữ nguyên xuống dòng và thụt
  lề bên trong.

## 5. Kiểm tra ngữ nghĩa

Áp dụng chung cho mọi câu hỏi sau khi đọc xong, không phân biệt nguồn nhập:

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
| Câu có `id` đã tồn tại, nội dung **đổi** | Cập nhật tại chỗ (giữ nguyên id trong DB). Nếu câu đang `APPROVED` thì về `PENDING` kèm cảnh báo `REAPPROVAL` |
| Câu không có `id`, trùng nội dung (loại, đề, lựa chọn, đáp án) với câu đã có trong cùng môn | Bỏ qua, cảnh báo `DUPLICATE_CONTENT` |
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
| `BAD_DIFFICULTY`, `BAD_ID` | `difficulty` ngoài 1–3, `id` sai định dạng |
| `DUPLICATE_OPTION`, `BAD_TAG`, `TOO_LONG` | Xem §5 |
| `UNKNOWN_COURSE`, `AMBIGUOUS_COURSE`, `UNKNOWN_TOPIC` | Xem §7 |
| `DUPLICATE_ID` | Xem §6 |

Cảnh báo (không chặn): `NEW_TAG`, `TOO_MANY_TAGS`, `DUPLICATE_CONTENT`, `REAPPROVAL`, và
`LOW_COVERAGE` (chỉ do `check_bank`).

## 9. Kiểm tra trước khi nhập: `check_bank`

Một lệnh kiểm tra cả thư mục, chạy đúng quy trình nhập của ứng dụng nhưng trên DB tạm (hoặc bản sao
DB), nên không bao giờ làm đổi dữ liệu thật. Chạy tại `PROJECT` (cần JDK 17+ và Maven):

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
độ phủ topic × loại × độ khó, và mã thoát `0` (đạt) hoặc `1` (có lỗi). Trong ứng dụng, Admin dùng nút
**Kiểm tra trước (không lưu)** ở màn **Ngân hàng → Nhập câu hỏi** (API `POST /api/questions/validate`
và `POST /api/materials/upload?dryRun=true`).

## 10. Từ file JSON đến đề thi

1. Soạn file `.json` theo đặc tả trên, chạy `check_bank` cho đến khi không còn lỗi.
2. Admin mở **Ngân hàng**, chọn **Nhập câu hỏi**, dùng **Kiểm tra trước** rồi **Tải lên và nhập**.
3. Đọc báo cáo: số câu mới/cập nhật/bỏ qua, lỗi (kèm vị trí) và cảnh báo.
4. Duyệt câu `PENDING` thành `APPROVED`; chỉ câu `APPROVED` được dùng để tạo đề.
5. Mở **Tạo đề**, chọn loại đề, số câu, thời gian, strategy, topic và tag. Đề được phát hành ngay.

Bản file đã upload được giữ tại `data/materials/` để truy vết nguồn nhập.

## 11. Tương thích ngược với TXT v2

Hệ thống vẫn đọc được file `.txt` theo định dạng dòng-lệnh cũ (TXT v2) qua `TxtExtractor`, dùng chung
`BankValidator` nên chấp nhận/từ chối đúng cùng tập câu như JSON — không có gì bắt buộc phải chuyển
đổi file cũ ngay. Tài liệu đặc tả TXT v2 không còn được duy trì riêng; xem Javadoc của `TxtExtractor`
và các file mẫu trong `src/test/resources/bank/` nếu cần tra lại cú pháp đó. **File câu hỏi mới nên
soạn trực tiếp bằng JSON** theo đặc tả ở trên.
