# SmartExam

Website luyện thi và làm đề trắc nghiệm môn **Lập trình hướng đối tượng (IT3100, HUST)**. Admin nhập ngân hàng câu hỏi và tạo đề;
học viên ôn tập không tính giờ hoặc thi tính giờ có điểm, và có một tập **"Câu hỏi cần làm lại"** riêng cho từng người.

- **Bản đang chạy:** <https://hust-oop-project.onrender.com/> (Render Free tự ngủ khi không có người dùng, lần mở đầu có thể chờ 30–60 giây).
- **Công nghệ:** Java 17 (`com.sun.net.httpserver`), Gson, HikariCP, JDBC; frontend HTML/CSS/JavaScript thuần (không framework).
- **Dữ liệu:** SQLite khi chạy trên máy, **Postgres (Neon)** khi triển khai thật. Cùng một mã nguồn, chọn bằng biến môi trường.

## Mục lục

1. [Tính năng](#tính-năng)
2. [Phân quyền](#phân-quyền)
3. [Chạy trên máy](#chạy-trên-máy)
4. [Triển khai: từ Neon đến bản đang chạy](#triển-khai-từ-neon-đến-bản-đang-chạy)
5. [Biến môi trường](#biến-môi-trường)
6. [Quy tắc của các chế độ làm bài](#quy-tắc-của-các-chế-độ-làm-bài)
7. [Cấu trúc dự án](#cấu-trúc-dự-án)
8. [API chính](#api-chính)
9. [Kiểm thử](#kiểm-thử)
10. [Tài liệu chi tiết](#tài-liệu-chi-tiết)

## Tính năng

**Admin**
- Nhập câu hỏi từ file JSON (khuyến nghị) hoặc TXT cũ, có chế độ kiểm tra trước (không ghi DB) và báo lỗi kèm vị trí, mã lỗi.
- Duyệt/sửa câu hỏi; chỉ câu `APPROVED` mới được dùng để tạo đề.
- Quản lý môn học, topic, tag.
- Tạo đề theo nhiều chiến lược: **Ngẫu nhiên**, **Theo chương** (chọn nhiều chủ đề, số câu chia đều), **Cân bằng độ khó** (rải đều chủ đề, tỷ lệ 35/50/15) hoặc **Phần yếu**; lọc theo **khoảng độ khó 1–10**. Tạo hàng loạt bằng công cụ `make_exams`.
- Mỗi câu hỏi có **độ khó thang 1–10** (đã chấm lại toàn bộ 321 câu, xem [`docs/difficulty.md`](./docs/difficulty.md)); trang Ngân hàng hiển thị nhãn và có bộ lọc theo độ khó.

**Học viên**
- **Ôn tập:** không tính giờ, bấm **Kiểm tra** để biết đúng/sai và xem lời giải ngay từng câu.
- **Thi:** tính giờ do server giữ, chấm điểm khi nộp, xem điểm và lời giải theo từng bước (Phân tích → Hint → Suy nghĩ → Lời giải).
- **Đánh dấu làm lại (★):** bấm ở bất kỳ câu nào, ở mọi chế độ. Câu đánh dấu có sao trên thanh số câu.
- **Cần làm lại:** tập riêng của từng học viên gồm câu làm sai và câu đã đánh dấu; làm lại đúng thì câu rời khỏi tập.

## Phân quyền

| Chức năng | Admin | Student |
|---|:---:|:---:|
| Quản lý môn học, topic, tag | Có | Chỉ xem |
| Nhập, sửa, duyệt ngân hàng câu hỏi | Có | Không |
| Tạo và phát hành đề | Có | Không |
| Xem trước đề | Có | — |
| Ôn tập, thi, nộp bài, xem kết quả | Không | Có |
| Đánh dấu và tập "Cần làm lại" | Không | Có |

Backend trả `401` khi chưa đăng nhập và `403` khi sai quyền. Dữ liệu (điểm, tập làm lại) tách riêng theo từng tài khoản.

## Chạy trên máy

Cần JDK 17+ và Maven 3.9+.

```bash
mvn test            # chạy toàn bộ test
mvn exec:java       # chạy web
```

Mở <http://localhost:8080>. Mặc định app dùng file `smartexam.db` (SQLite) đã có sẵn 87 câu IT3100 và 10 đề.

- Admin: `admin` / `admin123` (mật khẩu này chỉ dùng được với SQLite ở máy bạn).
- Học viên: bấm **Đăng ký** trên trang đăng nhập để tạo tài khoản. Muốn thử hai người dùng độc lập, mở thêm cửa sổ ẩn danh và đăng ký tài khoản thứ hai.

Trên Windows có thể dùng `tools\run.cmd` (tự đọc `neon.env`, xem [phần triển khai](#triển-khai-từ-neon-đến-bản-đang-chạy)).

## Triển khai: từ Neon đến bản đang chạy

Bản đang chạy tại **<https://hust-oop-project.onrender.com/>** được dựng đúng theo các bước dưới đây (Neon giữ dữ liệu, Render chạy server Java).
Muốn dựng lại bản của riêng bạn thì làm theo cùng thứ tự.

### Bước 1. Tạo database trên Neon

1. Tạo project trên [Neon](https://neon.com). Chọn vùng gần người dùng, ví dụ Singapore `ap-southeast-1`
   (vùng Mỹ chậm rõ khi dùng ở Việt Nam: nạp dữ liệu mất hơn 7 phút so với 79 giây ở Singapore). Neon không cho đổi vùng sau khi tạo.
2. Neon Console → **Connect** → bật **Connection pooling** → chép chuỗi `postgresql://...-pooler...?sslmode=require`.
   Ứng dụng chỉ cần chuỗi này, **không cần API key** và không dùng `neon init`/`neon deploy` (các lệnh đó dành cho app Node).
3. Tạo file `neon.env` ở thư mục gốc (đã nằm trong `.gitignore`, **không commit, không gửi lên chat**):

   ```properties
   DATABASE_URL=postgresql://USER:PASSWORD@ep-xxx-pooler.REGION.aws.neon.tech/neondb?sslmode=require
   SMARTEXAM_ADMIN_PASSWORD=mat-khau-it-nhat-8-ky-tu
   ```

Khi dùng Postgres, app **từ chối khởi động** nếu `SMARTEXAM_ADMIN_PASSWORD` thiếu, ngắn hơn 8 ký tự hoặc là `admin123`.
Bảng tự được tạo ở lần chạy đầu và tài khoản `admin` được seed với mật khẩu này. Neon Free tự ngủ khi rảnh và tự thức dậy ở truy vấn kế tiếp.

### Bước 2. Nạp ngân hàng và tạo 10 đề cuối kỳ OOP lên Neon

Chạy từ máy bạn (đọc `DATABASE_URL` trong `neon.env`). Công cụ nhập ngân hàng, duyệt câu vừa nhập rồi tạo đề; chạy lại an toàn (đề đã có thì bỏ qua):

```powershell
tools\make_exams.cmd --import data\banks\IT3100-oop\IT3100-oop.json --approve-imported --exams 10 --count 30 --minutes 45
```

Kết quả: 87 câu IT3100 (51 MCQ + 36 Đúng/Sai) đã duyệt và 10 đề "Cuối kỳ OOP · Đề 01..10", mỗi đề 30 câu (20 MCQ + 10 Đúng/Sai), 45 phút.
File bổ sung `data/banks/IT3100-oop/04-12.json` (33 câu, xem [`docs/import-04-12.md`](./docs/import-04-12.md)) đã nhập lên Neon ở trạng thái chờ duyệt,
nên chưa nằm trong 10 đề; duyệt trên trang **Ngân hàng** để dùng.
Bộ chọn ưu tiên câu đã dùng ít nhất, rải đều các topic và bám tỷ lệ độ khó khoảng 35% dễ / 50% vừa / 15% khó; mỗi lần chạy in ra
số câu theo độ khó, theo topic và mức trùng giữa các đề.
Tham số: `--db`, `--course`, `--import` (lặp lại được), `--approve-imported`, `--exams`, `--count`, `--minutes`, `--prefix`, `--seed`.
Trên Linux/macOS dùng `tools/make_exams.sh`. Kiểm tra định dạng file ngân hàng trước khi nhập: `tools\check_bank.cmd <file hoặc thư mục>`.

Kiểm tra trên máy trước khi deploy: `tools\run.cmd` đọc `neon.env` và in `Dang dung NEON Postgres` khi đã nối đúng Neon.

### Bước 3. Deploy server lên Render

Kiến trúc: **một** dịch vụ Java trên Render phục vụ cả API và giao diện (cùng origin, không cần CORS). Render Free có đĩa tạm nên không lưu gì quan trọng trên đó.

1. Render → **New → Web Service** → kết nối repo GitHub này và chọn nhánh cần deploy.
2. **Runtime:** Docker (dùng `Dockerfile` ở thư mục gốc). **Region:** cùng vùng với Neon nếu có (Singapore).
3. **Environment Variables:** thêm `DATABASE_URL` và `SMARTEXAM_ADMIN_PASSWORD` (cùng giá trị như trong `neon.env`; Render không đọc file này).
4. **Create Web Service.** Render tự cấp biến `PORT`, app đọc biến này. Build xong, Render cấp địa chỉ công khai.

### Kết quả

Địa chỉ công khai: **<https://hust-oop-project.onrender.com/>**. Đăng nhập Admin bằng `admin` và mật khẩu đặt ở `SMARTEXAM_ADMIN_PASSWORD`;
học viên tự đăng ký trên trang đăng nhập. Mọi dữ liệu (tài khoản, đề, điểm, tập "Cần làm lại") nằm trên Neon, nên Render khởi động lại không làm mất gì.
Render Free tự ngủ sau 15 phút không có người truy cập, lần mở đầu có thể chờ 30–60 giây.

### Cập nhật sau khi đã deploy

- **Câu hỏi hoặc độ khó mới:** sửa file JSON trong `data/banks/`, rồi chạy lại `tools\make_exams.cmd --import <file.json>` từ máy bạn.
  Nhập lại cập nhật tại chỗ theo `id`; không cần deploy lại Render.
- **Đổi code:** push lên nhánh đã nối với Render, Render tự build lại; schema DB được nâng cấp tự động khi khởi động.
- **Mật khẩu admin:** `SMARTEXAM_ADMIN_PASSWORD` chỉ dùng khi tạo DB lần đầu; đổi mật khẩu tài khoản đã có phải sửa trực tiếp trong DB.
- **Cẩn thận:** `tools\run.cmd` và `tools\make_exams.cmd` luôn đọc `neon.env`, tức là ghi vào Neon thật.

Chi tiết, xử lý sự cố và cách thử nghiệm không đụng dữ liệu thật: [`docs/deploy.md`](./docs/deploy.md).

## Biến môi trường

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `DATABASE_URL` | (trống) | Chuỗi kết nối Postgres/Neon. Có biến này thì dùng Postgres, không có thì dùng SQLite |
| `SMARTEXAM_DB` | `smartexam.db` | Đường dẫn file SQLite (khi không có `DATABASE_URL`) |
| `SMARTEXAM_ADMIN_PASSWORD` | `admin123` | Mật khẩu `admin` khi tạo DB lần đầu; bắt buộc ≥ 8 ký tự và khác `admin123` với Postgres |
| `SMARTEXAM_PORT` / `PORT` | `8080` | Cổng HTTP (`SMARTEXAM_PORT` được ưu tiên) |
| `SMARTEXAM_DB_POOL` | `5` | Số kết nối tối đa tới Postgres |

`SMARTEXAM_ADMIN_PASSWORD` chỉ có tác dụng khi bảng người dùng còn trống.

## Quy tắc của các chế độ làm bài

**Chế độ Thi** (có giờ)
- Bấm **Thi** là server ghi giờ bắt đầu và hạn nộp. Tải lại trang không làm đồng hồ chạy lại; mở lại đề đang làm thì tiếp tục lượt cũ.
- Nộp sau hạn quá 30 giây bị từ chối (`409`). Nộp khi chưa bắt đầu cũng bị từ chối.
- Chỉ lượt đã nộp mới vào lịch sử điểm.

**Chế độ Ôn tập / Làm lại** (không giờ)
- Mỗi câu được chấm riêng bằng **Kiểm tra** và hiện đáp án, lời giải ngay. Không tạo lượt làm và không ghi điểm.

**Tập "Câu hỏi cần làm lại"** (mỗi học viên một tập)
- Một câu thuộc tập khi **đã đánh dấu** hoặc **làm sai chưa sửa**.
- "Đúng" nghĩa là đạt trọn điểm (≥ 1,0). Câu Đúng/Sai trả lời đúng 3/4 mệnh đề (0,5 điểm), bỏ trống hoặc hết giờ đều tính là sai.
- Làm sai ở bất kỳ chế độ nào thì câu vào tập. Làm đúng thì câu rời tập, **trừ khi** bạn vẫn đang đánh dấu nó.
- Câu đánh dấu được giữ cho đến khi bạn tự bỏ đánh dấu.

## Cấu trúc dự án

```text
src/main/java/com/smartexam/
  Main.java        Điểm vào: đọc biến môi trường, khởi động server
  model/           User, Admin, Student, Question (MCQ/TF), Exam, Attempt...
  dao/             Truy cập DB (SQLite + Postgres), transaction, phiên đăng nhập, tập làm lại
  service/         Nhập câu hỏi, sinh đề (Strategy), chấm điểm, ReviewService, BlueprintExamSelector
  web/             HttpServer, router, session cookie và các handler
  util/            JSON, hash mật khẩu, validation
  tools/           MakeExams (tạo đề hàng loạt), CheckBank (kiểm tra ngân hàng)
src/main/resources/ schema.sql (SQLite), schema-postgres.sql (Postgres)
src/test/java/      Unit, luồng đầu-cuối, hai người dùng, Postgres nhúng
public/             Giao diện web (HTML/CSS/JS thuần)
data/banks/         Ngân hàng câu hỏi (JSON) theo môn
tools/              run.cmd, make_exams.cmd/.sh, check_bank.cmd/.sh
docs/               Tài liệu chi tiết
Dockerfile          Image cho Render
smartexam.db        Database SQLite mẫu (87 câu IT3100, 10 đề)
```

Các nguyên tắc OOP chính: lớp trừu tượng `User` (Admin/Student) và `Question` (MultipleChoiceQuestion/TrueFalseQuestion) cho đa hình,
Strategy cho các cách sinh đề, DAO tách riêng truy cập dữ liệu, service tách nghiệp vụ.
Xem [`docs/sample-architecture-structure.md`](./docs/sample-architecture-structure.md).

## API chính

| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| `POST` | `/api/register`, `/api/login`, `/api/logout` | Guest/User | Xác thực |
| `GET` | `/api/me` | User | Thông tin người dùng hiện tại |
| `GET` | `/api/exams`, `/api/exams/:id` | User | Danh sách đề; chi tiết đề không kèm đáp án |
| `POST` | `/api/exams/generate` | Admin | Tạo và phát hành đề (`strategy`: `RANDOM`, `TOPIC`, `BALANCED`, `WEAKNESS`; `topicIds`, `minDifficulty`, `maxDifficulty`, `title` = tên đề, tùy chọn) |
| `PUT` | `/api/exams/:id/regenerate` | Admin | Tạo lại câu của đề chưa có lượt nộp |
| `POST` | `/api/attempts/start` | Student | Bắt đầu (hoặc tiếp tục) lượt thi, trả hạn nộp |
| `POST` | `/api/attempts` | Student | Nộp và chấm bài |
| `GET` | `/api/attempts/:id` | Student | Xem kết quả một lượt đã nộp |
| `POST` | `/api/practice/check` | Student | Chấm một câu ở chế độ ôn tập |
| `GET` | `/api/review-set` | Student | Danh sách "Câu hỏi cần làm lại" |
| `PUT` | `/api/review-set/:questionId` | Student | Đánh dấu hoặc bỏ đánh dấu một câu |
| `GET` | `/api/questions` | Admin | Quản lý ngân hàng câu hỏi |
| `POST` | `/api/questions/import`, `/api/questions/validate` | Admin | Nhập câu hỏi / kiểm tra không ghi DB |
| `POST` | `/api/questions/approve` | Admin | Duyệt hàng loạt: body `{"ids":[...]}`, trả về `{"approved":N}` (chỉ đổi câu đang chờ duyệt) |
| `POST` | `/api/materials/upload` | Admin | Upload và nhập file JSON/TXT (`?dryRun=true` để chỉ kiểm tra) |
| `GET/POST/PUT/DELETE` | `/api/courses`, `/api/topics`, `/api/tags` | Admin ghi, User xem | Môn học, topic, tag |

Đáp án và lời giải chỉ được trả sau khi nộp bài hoặc kiểm tra từng câu.

## Kiểm thử

```bash
mvn test
```

Hiện có 66 test, chạy trên **SQLite và Postgres nhúng** (không cần tài khoản Neon), gồm:
bộ test "vàng" cho giao thức nhập câu hỏi, luồng đầu-cuối, bộ chọn đề (`BlueprintExamSelector`), kiểm tra hai người dùng khác nhau
ở tầng service và tầng HTTP (cô lập tập làm lại, `401/403/409`), tạo đề theo chủ đề/độ khó và migration thang độ khó cho DB cũ.

## Tài liệu chi tiết

| File | Nội dung |
|---|---|
| [`docs/README.md`](./docs/README.md) | Hướng dẫn chi tiết cho người dùng và quản trị |
| [`docs/deploy.md`](./docs/deploy.md) | Triển khai Render + Neon |
| [`docs/import-04-12.md`](./docs/import-04-12.md) | Báo cáo rà soát file câu hỏi bổ sung `04-12.json` (33 câu) |
| [`docs/difficulty.md`](./docs/difficulty.md) | Thang độ khó 1–10, cách chấm và kết quả chấm lại (kèm [`difficulty_ratings.csv`](./docs/difficulty_ratings.csv)) |
| [`docs/plan.md`](./docs/plan.md) | Đặc tả và kiến trúc (mục 12: giai đoạn Neon, chế độ ôn tập/thi, tập làm lại) |
| [`docs/PROJECT_SUMMARY.md`](./docs/PROJECT_SUMMARY.md) | Tổng hợp dự án |
| [`docs/txt_format.md`](./docs/txt_format.md) | Quy chuẩn JSON v2 để nhập câu hỏi và bảng mã lỗi |
| [`docs/sample-architecture-structure.md`](./docs/sample-architecture-structure.md) | Thiết kế OOP: 4 trụ cột, design pattern, refactoring |
