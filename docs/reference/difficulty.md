# Độ khó câu hỏi (thang 1–10)

Mỗi câu hỏi có trường `difficulty` là **số nguyên từ 1 đến 10** (mặc định 1 nếu không ghi). Bộ kiểm tra nhập (`BAD_DIFFICULTY`)
từ chối giá trị ngoài khoảng này.

## Ba nhóm độ khó

| Nhóm | Thang | Ý nghĩa |
|---|---|---|
| Dễ | 1–3 | Nhớ một sự kiện, phân biệt khái niệm cơ bản, đọc đoạn code rất ngắn |
| Vừa | 4–5 | Áp dụng khái niệm, truy vết code ngắn, tính toán một bước |
| Khó | 6–10 | Nhiều khái niệm phối hợp, mệnh đề dễ nhầm, truy vết/tính toán nhiều bước |

Các nhóm này dùng khi tạo đề **Cân bằng** (mục tiêu 35% dễ / 50% vừa / 15% khó) và trong công cụ `make_exams`.
Thang đầy đủ 1–10 dùng để lọc theo khoảng ("từ 4 đến 8") ở trang **Tạo đề** và trang **Ngân hàng**.

## Cách chấm (rubric)

Mỗi câu được đọc và chấm theo mức người học cần suy luận, không theo độ dài đề. Mã lý do ghi trong cột `reason` của
[`difficulty-ratings.csv`](difficulty-ratings.csv):

| Mã | Ý nghĩa | Ảnh hưởng tới điểm |
|---|---|---|
| `R` | Nhớ một sự kiện/định nghĩa/số hiệu | 1–2 (lên 3–5 nếu chi tiết ít được nhắc tới) |
| `C` | Hiểu và phân biệt khái niệm | 2–4 |
| `A` | Áp dụng khái niệm vào tình huống không có code | 3 |
| `T` | Truy vết code, theo dõi giá trị/thứ tự in ra | 3–5, cao hơn khi lồng nhiều lớp |
| `X` | Lỗi biên dịch/ngữ nghĩa tinh vi (kiểu, quyền truy cập, ghi đè, ngoại lệ checked...) | 4–8 |
| `N` | Tính toán số (mạng con, phân mảnh, cửa sổ, checksum, đổi đơn vị) | 2–7 theo số bước |
| `M` | Phối hợp nhiều khái niệm/nhiều bước trong cùng một câu | +1 đến +2 |
| `P` | Bẫy: mệnh đề Đúng/Sai dễ nhầm, câu hỏi dạng "SAI", đáp án "tất cả đều đúng" | +1 |
| `L` | Đoạn code dài (từ khoảng 15 dòng) | +1 |

Câu Đúng/Sai thường cao hơn MCQ cùng chủ đề vì phải đúng cả 4 mệnh đề mới được điểm tối đa.
Điểm 9–10 để dành cho câu cần suy luận sâu nhiều bước; ngân hàng hiện tại chưa có câu nào ở mức này.

## Kết quả chấm lại (321 câu)

Đã chấm lại **toàn bộ** câu trong `data/banks/` (file JSON). 289/321 câu có độ khó khác giá trị cũ (thang cũ chỉ có 1–3 và
phần lớn được gán chưa cân nhắc từng câu). 33 câu bổ sung từ `04-12.json` (xem [`../reports/import-04-12.md`](../reports/import-04-12.md)) được chấm theo cùng rubric
và có trong `difficulty-ratings.csv` (tổng 354 dòng); các bảng thống kê dưới đây tính cho 321 câu ban đầu.

| Ngân hàng | Số câu | Dễ 1–3 | Vừa 4–5 | Khó 6–10 | Trung bình |
|---|---:|---:|---:|---:|---:|
| IT3100 (OOP) | 87 | 38 | 33 | 16 | 3,8 |
| IT3080 (Mạng máy tính) | 234 | 120 | 95 | 19 | 3,3 |

Phân bố từng mức (1 → 10):

- IT3100: 6, 15, 17, 19, 14, 12, 2, 2, 0, 0
- IT3080: 22, 52, 46, 70, 25, 14, 5, 0, 0, 0

IT3100 theo chủ đề (trung bình, khoảng): `OOP-02-JavaUML` 3,5 (1–6) · `OOP-03-TruuTuongDongGoi` 3,0 (1–6) ·
`OOP-04-KhoiTaoDT` 4,0 (1–6) · `OOP-05-XayDungLop` 2,3 (2–3) · `OOP-06-KetTapKeThua` 2,8 (1–4) ·
`OOP-07-KyThuatKeThua` 4,4 (1–6) · `OOP-08-DaHinh` 5,6 (2–8) · `OOP-09-Generic` 5,7 (3–8) ·
`OOP-10-Exception` 4,2 (2–7) · `OOP-11-JavaFX` 5,0.

Các câu khó nhất của IT3100 (8/10): `oop-img-q12` (nạp chồng với byte/char/long/float), `oop-img-q13` (ép kiểu tổng quát
`ArrayList<B>` sang `ArrayList<A>`); mức 7: `oop-20221-q08` (ngoại lệ checked/unchecked), `oop-20221-q13` (chọn phương thức nạp chồng theo kiểu hằng).

## Dùng độ khó khi tạo đề

- **Trang Tạo đề:** ô "Độ khó từ … đến …" (1–10) áp dụng cho mọi chiến lược. Không đủ câu trong khoảng thì báo
  `Ngân hàng chỉ có N câu phù hợp, cần M`.
- **Chiến lược Cân bằng:** rải đều chủ đề và bám tỷ lệ dễ/vừa/khó 35/50/15 (cùng bộ chọn với `make_exams`).
- **Chiến lược Theo chương:** chia đều số câu cho các chủ đề đã chọn.
- **API:** `minDifficulty`, `maxDifficulty` (mặc định 1 và 10), xem [`api.md`](api.md).
- **Trang Ngân hàng:** mỗi câu có nhãn "Độ khó N/10" (xanh/vàng/đỏ theo nhóm) và bộ lọc theo khoảng độ khó.
  Admin sửa độ khó trong hộp **Sửa câu hỏi** (trường `difficulty`).

## Cập nhật dữ liệu đã nhập

Độ khó nằm trong file JSON (`data/banks/**.json`). Nhập lại file là an toàn: câu có `id` đã tồn tại được ghi đè tại chỗ, kể cả độ khó.
Với Neon: `tools\make_exams.cmd --import data\banks\IT3100-oop\IT3100-oop.json --approve-imported`.
**Cần `--approve-imported`** (hoặc duyệt hàng loạt trên trang **Ngân hàng** sau đó): đổi độ khó làm câu `APPROVED` quay về `PENDING`
(cảnh báo `REAPPROVAL`), và câu `PENDING` không được dùng để tạo đề. Xem [`../operations/deploy.md`](../operations/deploy.md) mục 5.
Khi app khởi động, ràng buộc cũ `difficulty BETWEEN 1 AND 3` của DB đang có (SQLite hoặc Postgres) được nới lên 1–10 tự động.

Các file `.txt` cũ trong `data/banks/IT3080/` **chưa** được chấm lại (`D:` vẫn là 1–3); hãy nhập bằng file `.json`.
