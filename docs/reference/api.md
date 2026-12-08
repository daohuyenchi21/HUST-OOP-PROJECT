# API

Bảng đầy đủ các endpoint của SmartExam (định nghĩa trong [`Server.java`](../../src/main/java/com/smartexam/web/Server.java)).
Đây là **nơi duy nhất** liệt kê API; các tài liệu khác chỉ link về đây.

- Mọi endpoint nằm dưới `/api`, trao đổi JSON, xác thực bằng cookie phiên (đặt khi `login`/`register`).
- Chưa đăng nhập → `401`; sai quyền → `403`; dữ liệu sai → `400`; nộp trễ → `409`.
- Quy tắc nghiệp vụ đằng sau các endpoint: [`../design/architecture.md`](../design/architecture.md) §6.

## Xác thực

| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| `POST` | `/api/register`, `/api/login`, `/api/logout` | Guest/User | Đăng ký (luôn tạo Student), đăng nhập, đăng xuất |
| `GET` | `/api/me` | User | Người dùng hiện tại |

## Danh mục (môn học, chủ đề, tag)

| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| `GET` | `/api/courses`, `/api/topics`, `/api/tags` | User | Danh sách (`/api/topics?courseId=`); mỗi chủ đề có `hasSummary` |
| `GET` | `/api/topics/:id/summary` | User | Tóm tắt lý thuyết của chương: `{topicId, name, markdown}` (`markdown` rỗng nếu chưa có) |
| `PUT` | `/api/topics/:id/summary` | Admin | Đặt tóm tắt, body `{"markdown": "..."}` (tối đa 200.000 ký tự, không rỗng) |
| `DELETE` | `/api/topics/:id/summary` | Admin | Xóa tóm tắt |
| `POST` / `PUT` / `DELETE` | `/api/courses`, `/api/topics`, `/api/tags` (và `/:id`) | Admin | Tạo, sửa, xóa |

## Ngân hàng câu hỏi (Admin)

| Method | Endpoint | Chức năng |
|---|---|---|
| `GET` | `/api/questions?topicId=&status=&qtype=&tag=` | Danh sách để quản trị, có lọc (cả lọc độ khó ở giao diện) |
| `POST` | `/api/materials/upload` | Upload và nhập một file `.json`/`.txt` (≤ 2 MB); `?dryRun=true` chỉ kiểm tra và trả thêm `preview` (xem dưới bảng) |
| `POST` | `/api/questions/import` | Nhập nội dung dán vào, body `{"content": "..."}` |
| `POST` | `/api/questions/validate` | Kiểm tra nội dung dán vào, **không ghi DB**; trả thêm `preview` như `dryRun` |
| `PUT` / `DELETE` | `/api/questions/:id` | Sửa (kể cả độ khó, trạng thái, tag) hoặc xóa một câu **của ngân hàng**. Xóa không bị chặn vì các đề giữ bản sao riêng; với bản sao thuộc đề trả `400` |
| `POST` | `/api/questions/approve` | Duyệt hàng loạt |
| `POST` | `/api/questions/delete` | Xóa hàng loạt câu của ngân hàng |

`POST /api/questions/approve`: body `{"ids":[1,2,3]}`, trả `{"approved":N}`. Chỉ đổi câu đang `PENDING` (gọi lại không gây hại),
chạy trong một transaction, tối đa 5000 `id` mỗi lần; danh sách rỗng hoặc quá dài trả `400`.

`POST /api/questions/delete`: body `{"ids":[1,2,3]}`, trả `{"deleted":N}`. Xóa trong một transaction, chỉ tính câu của ngân hàng (bản sao thuộc đề bị bỏ qua), tối đa 5000 `id` mỗi lần. Các đề giữ bản sao riêng nên không bị ảnh hưởng và việc xóa không bị chặn.

Kiểm tra trước (`dryRun` / `validate`) trả báo cáo như khi nhập (`imported`, `updated`, `skipped`, `errors`, `warnings`) kèm bản xem trước từng câu:
`preview` là mảng (tối đa 500 block đầu của file, `previewTotal` là tổng số) gồm các phần tử `{block, line, status, question, courseCode, topicName, existingId, existing, existingTopicName, raw, errors, warnings}`.
`status` là `NEW` (sẽ thêm), `UPDATE` (ghi đè câu `existing`, dùng để so sánh trước/sau), `SKIP` (không đổi hoặc trùng nội dung, `existing` là câu đã có) hoặc `ERROR` (bị bỏ).
`question` là câu đã đọc được (null nếu block không đọc được; khi đó `raw` là JSON gốc của block với file `.json`). Nhập thật không trả `preview`.

Định dạng file và mã lỗi: [`question-format.md`](question-format.md).

## Đề thi

| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| `GET` | `/api/exams` | User | Toàn bộ đề do Admin tạo, kèm `courseId` (môn của đề) và trạng thái làm bài của người gọi (`score` và `maxScore` của lượt nộp gần nhất) |
| `GET` | `/api/exams/:id` | User | Chi tiết đề, **không kèm đáp án** |
| `GET` | `/api/exams/availability?courseId=&topicIds=&tags=&minDifficulty=&maxDifficulty=` | Admin | Thống kê câu đã duyệt của một môn theo bộ lọc (xem dưới bảng), dùng cho trang Tạo đề |
| `POST` | `/api/exams/generate` | Admin | Tạo và phát hành đề của **một môn** |
| `PUT` | `/api/exams/:id/regenerate` | Admin sở hữu | Thay câu của đề chưa có lượt nộp, giữ nguyên `id` |

`POST /api/exams/generate` nhận:

| Trường | Mặc định | Ý nghĩa |
|---|---|---|
| `count` | `20` | Số câu, 1–100 |
| `courseId` | suy ra | Môn của đề. Thiếu thì lấy theo các chủ đề đã chọn, hoặc môn duy nhất của hệ thống; hệ thống có nhiều môn mà không chọn môn và không chọn chủ đề thì báo lỗi. Trang Tạo đề luôn gửi `courseId` |
| `topicIds` | mọi chủ đề của môn | Chủ đề được chọn; để trống thì lấy **tất cả chủ đề của môn**. Chủ đề không thuộc môn bị từ chối, một đề không lẫn hai môn |
| `tags` | không lọc | Câu phải có **đủ mọi tag** trong danh sách (có thêm tag khác vẫn được) |
| `examType` | `MIXED` | Nhãn `MIDTERM`/`FINAL`/`MIXED` |
| `strategy` | `RANDOM` | `RANDOM`, `TOPIC`, `BALANCED`, `WEAKNESS` |
| `timeLimitSec` | `0` | Thời gian thi (giây) |
| `minDifficulty`, `maxDifficulty` | `1`, `10` | Khoảng độ khó, `min <= max` |
| `title` | tự đặt, ví dụ "Ôn tập · 20 câu" | Tên đề, tối đa 120 ký tự |

`GET /api/exams/availability` trả `{courseId, topics, tags, total, mcq, tf, easy, medium, hard}`. `topics` là `{id, name, orderIndex, count}` (số câu theo tag và độ khó đã chọn); `tags` là `{name, type, count, selected}` chỉ gồm tag có câu trong các chủ đề đang chọn, `count` là số câu còn lại nếu chọn thêm tag đó; `total` và các số còn lại tính theo cả chủ đề, tag và độ khó. Chủ đề không thuộc `courseId` trả `400`.

## Quản lý nội dung đề (Admin)

Mỗi đề giữ bản sao riêng của câu hỏi nên các thao tác dưới đây chỉ ảnh hưởng đề được chọn. Lượt thi đã nộp không đổi: bản sao đã có người làm được giữ lại thành
một hàng lịch sử trước khi sửa, còn id của bản sao hiện hành không đổi.

| Method | Endpoint | Chức năng |
|---|---|---|
| `GET` | `/api/exams/:id/manage` | Nội dung đầy đủ của đề (kèm đáp án) cho trình quản lý: từng câu, đã có lượt làm chưa, còn câu nguồn không, có khác ngân hàng không; kèm `impact` (số lượt làm, số học viên, số mục "cần làm lại") |
| `PUT` | `/api/exams/:id/questions/:questionId` | Sửa một bản sao, body `{"question": {...}}` cùng định dạng trình sửa câu ngân hàng |
| `POST` | `/api/exams/:id/questions/:questionId/sync` | Cập nhật bản sao theo câu nguồn hiện tại trong ngân hàng (`400` nếu câu nguồn đã bị xóa) |
| `DELETE` | `/api/exams/:id/questions/:questionId` | Gỡ bản sao khỏi đề (đề phải còn ít nhất 1 câu); mục "cần làm lại" trỏ vào nó bị xóa |
| `POST` | `/api/exams/:id/questions` | Thêm một câu đã duyệt của ngân hàng vào cuối đề, body `{"questionId": N}`, trả `{"copyId": M}` |
| `DELETE` | `/api/exams/:id` | Xóa đề cùng bản sao, lượt làm, câu trả lời và mục "cần làm lại" liên quan (không hoàn tác được) |
| `GET` | `/api/questions/:id/copies` | Các đề đang có bản sao của một câu ngân hàng, kèm `answered` và `differs` (khác ngân hàng) |
| `POST` | `/api/questions/:id/sync` | Đồng bộ câu ngân hàng sang bản sao trong các đề chọn, body `{"examIds": [...]}`, trả `{"synced": N}` |

## Làm bài (Student)

| Method | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/attempts/start` | Body `{examId}`; bắt đầu hoặc tiếp tục lượt thi, trả `attemptId`, `expiresAt`, `serverNow` |
| `POST` | `/api/attempts` | Body `{examId, answers[]}`; nộp và chấm, trả điểm và tutorial. Phải đã `start`; nộp trễ quá 30 giây → `409` |
| `GET` | `/api/attempts/:id` | Kết quả một lượt đã nộp (chủ sở hữu hoặc Admin) |
| `POST` | `/api/review/submit` | Nộp một lần làm lại tập của **một môn**: body `{"courseId":N,"answers":[{"questionId":N,"selected":...}]}` (`courseId` tùy chọn, thiếu thì suy ra từ các câu; gửi lẫn câu của nhiều môn mà không có `courseId` trả `400`, câu của môn khác `courseId` bị bỏ qua); mọi câu phải đang trong tập, câu `selected: null` là bỏ trống (sai). Lưu thành lượt `kind = REVIEW`, trả điểm, kết quả từng câu và `report` |
| `GET` | `/api/review-set?courseId=` | Tập "Cần làm lại" của chính người gọi (không kèm đáp án); có `courseId` thì chỉ gồm câu của môn đó, không có thì mọi môn. Mỗi mục là một **bản sao trong một đề**, có `examId` và `examTitle` |
| `PUT` | `/api/review-set/:questionId` | Body `{flagged}`; bật/tắt đánh dấu |
| `GET` | `/api/stats/:studentId` | Mức nắm vững theo chủ đề/tag, `SUM(score)/SUM(max)` (chủ sở hữu hoặc Admin); dùng cho trang Tổng quan của Admin |
| `GET` | `/api/progress/:studentId` | Mỗi môn một dòng `{id, code, name, approved, answered, mastery, reviewCount}` cho các tab của Tổng quan (chủ sở hữu hoặc Admin) |
| `GET` | `/api/progress/:studentId/courses/:courseId` | Tiến độ một môn (xem dưới bảng) |

`GET /api/progress/:studentId/courses/:courseId` trả `{course, approved, answered, examAttempts, averagePercent, reviewCount, topics, weakestTopics, weakestTags, history}`. `topics` là `{id, name, orderIndex, hasSummary, approved, answered, mastery, lastAt, tags}` với `tags` là `{name, type, approved, answered, mastery}`. **Thành thạo** là điểm trung bình của lần trả lời gần nhất của từng câu đã gặp (các bản sao của một câu trong nhiều đề tính là một câu, lượt làm lại được tính), `null` khi chưa gặp câu nào. Yếu nhất chỉ xét chủ đề/tag đã gặp ít nhất 3 câu.

Mọi `questionId` trong đề, trong lượt thi và trong tập "Cần làm lại" là id của **bản sao** thuộc đề, không phải id câu ngân hàng.
`GET /api/attempts/:id` dựng kết quả từ chính các câu mà lượt đó đã trả lời và trả `maxScore` lúc nộp, nên không đổi khi đề được sửa về sau. Với lần làm lại (`attempt.kind = REVIEW`) còn có `report` (xem [`../design/architecture.md`](../design/architecture.md) §6.5).
Chế độ "ôn tập" (`/api/practice/check`) đã bỏ.

Đáp án và lời giải chỉ được trả sau khi nộp bài hoặc kiểm tra từng câu.
