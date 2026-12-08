# Hướng dẫn cho học viên

Mở <https://hust-oop-project.onrender.com/> (lần mở đầu có thể chờ 30–60 giây vì máy chủ miễn phí tự ngủ) hoặc bản chạy trên máy bạn.
Bấm **Đăng ký** ở trang đăng nhập để tạo tài khoản (tên đăng nhập không phân biệt hoa/thường).
Học viên không mở được Ngân hàng câu hỏi và không tạo được đề; những việc đó là của Admin ([`admin-guide.md`](admin-guide.md)).

Có hai việc chính: **thi** một đề, và **làm lại** các câu bạn đã làm sai hoặc đánh dấu. Không còn chế độ ôn tập từng câu.

## Môn học và tóm tắt lý thuyết

Mở **Môn học**: mỗi chủ đề (chương) có cột **Lý thuyết**. Nếu Admin đã tải lên tóm tắt, bấm **Xem tóm tắt** để đọc bản hiển thị của file markdown
(tiêu đề, danh sách, bảng, khối mã...). Chủ đề chưa có tóm tắt hiện "Chưa có".

## Tổng quan: tiến độ theo môn

Trang **Tổng quan** chia theo **môn → chủ đề → tag**. Chọn tab môn ở đầu trang (trang nhớ môn bạn xem lần trước). Mỗi tab cho thấy:

- **Đã gặp / câu đã duyệt**, **điểm trung bình** các đề thi của môn và số câu **cần làm lại** (có liên kết làm lại).
- **Chủ đề**: mỗi dòng là một chương với số câu đã gặp trên số câu của chương, thanh và phần trăm **thành thạo**. Bấm một chủ đề để xem các **tag** của chủ đề đó (cùng cách tính) và nút **Ôn lý thuyết** nếu chương có tóm tắt.
- **Ưu tiên tiếp theo**: chủ đề và tag yếu nhất (chỉ xét khi đã gặp ít nhất 3 câu), kèm lịch sử gần đây và các đề thi gần đây của môn.

Thành thạo tính theo **lần trả lời gần nhất** của từng câu bạn đã gặp: làm lại câu sai và đúng thì tiến độ tăng lên. Cùng một câu nằm trong nhiều đề chỉ tính một lần.

## Thi một đề

1. Mở **Đề thi**, chọn **Thi** (hoặc **Thi lại**). Bảng đề, gom theo môn, có cột **Điểm** là điểm của lượt nộp gần nhất của bạn (x / y và phần trăm).
2. Server tính giờ. Tải lại trang không làm đồng hồ chạy lại; mở lại đề đang làm thì tiếp tục lượt cũ. Nộp sau hạn quá 30 giây bị từ chối.
3. Muốn làm lại câu nào, bấm **☆ Đánh dấu để làm lại** ngay lúc thi. Câu đánh dấu có sao trên thanh số câu. **Chỉ lúc thi mới đánh dấu được.**
4. Bấm **Nộp bài**. Câu làm sai tự vào tập "Cần làm lại". Xem điểm và mở lần lượt **Phân tích → Hint → Suy nghĩ → Lời giải** (mỗi bước chỉ mở được sau khi mở bước bên trái).
5. Câu Đúng/Sai có 4 mệnh đề, điểm theo số mệnh đề đúng: 4 → 1,0; 3 → 0,5; 2 → 0,25; 1 → 0,1; 0 → 0. Câu trắc nghiệm đúng là 1 điểm.
   Làm đúng khi thi **không** đưa câu ra khỏi tập; chỉ lần làm lại mới làm việc đó.

## Làm lại tập "Câu hỏi cần làm lại"

Mỗi học viên có một tập riêng, **tách theo môn**: vào mục **Cần làm lại** rồi chọn môn (nếu chỉ một môn có câu cần làm lại thì vào thẳng; từ trang **Tổng quan** bấm "Làm lại ngay" sẽ vào đúng môn đang xem). Một lần làm lại chỉ gồm câu của một môn, và "so với lần làm lại trước" cũng chỉ so trong cùng môn. Mỗi câu trong tập là một câu trong **một đề cụ thể** (có ghi tên đề), nên cùng một câu có thể xuất hiện nhiều lần nếu nó nằm trong nhiều đề.

- Một lần làm lại là **một lượt nộp bài có thống kê**, không tính giờ. Trong lúc làm **không** có đáp án, giải thích hay nút đánh dấu.
- Gọi s0 là tập hiện tại. Khi nộp: câu **đúng** rời tập, câu **sai** hoặc **bỏ trống** ở lại (Đúng/Sai đúng 3/4 mệnh đề vẫn là sai). Sau đó s0 là tập còn lại.
- Sau khi nộp bạn thấy **báo cáo ngắn**: đúng bao nhiêu câu, còn bao nhiêu câu trong tập, so với lần làm lại trước, thống kê sai theo chủ đề (kèm nút **Ôn lý thuyết** nếu chương có tóm tắt)
  và danh sách câu còn sai (đề nào, độ khó, đã sai bao nhiêu lần). Bấm câu để xem đáp án và lời giải ngay bên dưới.
- Lượt làm lại nằm trong lịch sử ở trang **Tổng quan** (có nhãn "làm lại") nhưng không tính vào điểm trung bình các đề thi.

Điểm, lượt làm và tập "Cần làm lại" của bạn tách riêng khỏi các học viên khác, và tập "Cần làm lại" còn tách theo môn.
