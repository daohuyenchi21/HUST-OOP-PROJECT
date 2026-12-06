# Theo dõi database Neon

Cách xem dung lượng và dấu hiệu cập nhật của Postgres trên Neon. Mọi truy vấn dưới đây **chỉ đọc**; chạy trong
**Neon Console → SQL Editor**, hoặc bằng bất kỳ client Postgres nào với chuỗi kết nối trong `neon.env`
(không dán chuỗi này vào chat hay tài liệu). Triển khai: [`deploy.md`](deploy.md); bảng và cột: [`../design/architecture.md`](../design/architecture.md) §5.

## Dung lượng

```sql
-- Tổng dung lượng database
select pg_size_pretty(pg_database_size(current_database())) as db_size;

-- Từng bảng (kèm chỉ mục), lớn nhất trước
select relname as bang, n_live_tup as so_dong_uoc_tinh,
       pg_size_pretty(pg_total_relation_size(relid)) as dung_luong
from pg_stat_user_tables
order by pg_total_relation_size(relid) desc;
```

Gói Neon Free cho khoảng 0,5 GB mỗi project, nên vài chục MB vẫn còn rất rộng. Biểu đồ dung lượng, thời gian chạy
và lịch sử theo ngày xem ở Neon Console → **Monitoring**.

## Số dòng và trạng thái dữ liệu

```sql
select 'questions' as bang, count(*) from questions
union all select 'exams', count(*) from exams
union all select 'users', count(*) from users
union all select 'attempts', count(*) from attempts;

select status, count(*) from questions group by status;      -- còn bao nhiêu câu chờ duyệt
select difficulty, count(*) from questions group by 1 order by 1;  -- còn thang cũ 1–3 hay đã thang 1–10
```

## Kiểm tra cập nhật

Chỉ `exams.created_at` và `user_question_state.updated_at` có mốc thời gian. Với các bảng còn lại dùng bộ đếm của Postgres:

```sql
select max(created_at) as de_moi_nhat from exams;
select max(updated_at) as lan_on_tap_gan_nhat from user_question_state;

-- Số lần thêm/sửa/xóa tích lũy từ lần reset thống kê gần nhất, và lần phân tích cuối
select relname, n_tup_ins as them, n_tup_upd as sua, n_tup_del as xoa, last_autoanalyze
from pg_stat_user_tables
order by n_tup_ins + n_tup_upd desc;
```

Giới hạn: bộ đếm cho biết **có** thay đổi nhưng không cho biết **ai** hay **khi nào** (trừ hai cột trên). `questions` không có cột thời gian cập nhật.
Muốn biết một lần nhập đã đổi gì, đọc báo cáo của lần nhập đó (số câu mới/cập nhật/bỏ qua) hoặc so với file JSON trong `data/banks/`.

## Trạng thái ngày 2026-12-06

Đo bằng các truy vấn ở trên (PostgreSQL 18.7, vùng Singapore):

| Mục | Giá trị |
|---|---|
| Dung lượng database | 9 MB (khoảng 1,8% hạn mức 0,5 GB) |
| Bảng lớn nhất | `questions` 208 kB, `options` 168 kB, `question_tags` 96 kB |
| `questions` | 120 câu, **tất cả `APPROVED`** (87 câu IT3100 gốc + 33 câu từ `04-12.json`) |
| `options` / `exams` / `exam_questions` | 480 / 11 / 380 |
| `users` / `attempts` / `answers` / `sessions` | 5 / 3 / 90 / 1 |
| Đề tạo gần nhất | 2026-12-04 05:29 UTC |
| Độ khó trên Neon | 87 câu IT3100 gốc **vẫn thang cũ 1–3**; chưa nạp lại độ khó mới (xem [`../project-status.md`](../project-status.md)) |

Số liệu này là ảnh chụp tại một thời điểm; chạy lại truy vấn để có số mới.
