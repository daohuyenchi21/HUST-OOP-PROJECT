# SmartExam – Hệ thống ôn tập cá nhân hóa (OOP HUST)

Web ôn thi OOP đại học: Admin nạp ngân hàng câu hỏi từ file chuẩn → sinh đề cá nhân hóa → sinh viên làm bài, chấm auto, xem tutorial giải chi tiết từng bước.

Chi tiết đầy đủ ở `plan.md`. Spec file TXT ở `txt_format.md`.

## 1. Chốt nhanh

- **Stack:** Java thuần (JDK 17+, `HttpServer` built-in, không Spring) + HTML/CSS/JS thuần + SQLite (`smartexam.db`). Lib duy nhất: `sqlite-jdbc`, `gson`. Demo `http://localhost:8080`.
- **Nội dung:** 1 môn `IT3100 – OOP (HUST)`, 12 topics theo Slide `Bai 01..12` (Tổng quan → Java/UML → Đóng gói → … → JavaFX → ClassDiagram).
- **Upload:** chỉ Admin. Copy `.txt/.json` vào `data/materials/` hoặc upload qua web → import `PENDING` → duyệt `APPROVED` mới public.
- **Đề:** mặc định 65% MCQ + 35% TF, lọc theo chương liên quan (topicIds + tags), nhãn `MIDTERM/FINAL/MIXED` chỉ gợi ý.

## 2. Dạng câu hỏi

- **MCQ:** 1 stem + 4 đáp án A-D, 1 đáp án đúng. Chấm 0/1.
- **TF cụm 4 ý:** 1 stem + 4 mệnh đề a-d, mỗi ý Đúng/Sai độc lập. Chấm THPT: 4/3/2/1 ý đúng = 1.0/0.5/0.25/1.0/0.
- **Tag:** `EXAM (midterm/final)` + `SKILL (ly-thuyet/code-tracing/code-writing)`. Lọc chương dùng topic, không tag chương.
- **Tutorial sau nộp:** mỗi câu có `analysis → hint → reasoning → solution` (lưu DB) + `explanation` từng đáp án/ý. `GET đề` không trả giải thích, `POST nộp` mới trả, hiện stepper ở trang kết quả.

## 3. Pipeline file

```text
TXT (gõ tay, xem txt_format.md) → python tools/extract_txt.py → JSON chuẩn → Java import → DB
```

```bash
python tools/extract_txt.py data/samples/sample_mixed.txt -o data/samples/sample_mixed.json
```

File mẫu đã verify: `data/samples/sample_mixed.txt` (1 MCQ + 1 TF) → `sample_mixed.json` (2 câu, 0 lỗi).

## 4. Tính năng MVP

**Sinh viên:** login, dashboard mastery `SUM(score)/SUM(max)` theo topic/tag, tạo đề 3 chiến lược (ngẫu nhiên / theo chủ đề / theo điểm yếu), làm bài countdown, lịch sử + tutorial.
**Admin:** quản lý course/topic/tag, duyệt câu hỏi, sửa đáp án + giải thích, xem stats.

## 5. Cấu trúc repo

```text
plan.md, txt_format.md
tools/extract_txt.py
data/samples/, data/materials/
src/... (model/dao/service/web theo plan §3) – chưa code, mới chốt plan
public/ (7 trang: login, dashboard, courses, bank, exam-new, exam-take, result)
```

## 6. OOP chính

`Question` abstract + `validateAnswer/calculateScore` → `MultipleChoiceQuestion`, `TrueFalseQuestion`. `ExamGenerator` Strategy, `DocumentExtractor` Factory (`TxtExtractor`/`JsonExtractor`).

## 7. Không làm (P1)

Tự luận, PDF/DOCX, OCR, AI sinh câu hỏi, forum. Chi phí demo local **0 VNĐ**.
