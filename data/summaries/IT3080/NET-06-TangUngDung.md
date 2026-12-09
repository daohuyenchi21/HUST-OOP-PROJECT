## Chương 6. Tầng ứng dụng

Tầng ứng dụng là tầng cao nhất trong mô hình TCP/IP (đảm nhận luôn chức năng của tầng Phiên và tầng Trình diễn trong OSI), cung cấp giao diện và dịch vụ mạng trực tiếp cho người dùng qua các giao thức như DNS, HTTP/HTTPS, Email, FTP và DHCP.

### Mô hình ứng dụng và Socket

- **Giao tiếp giữa tiến trình**: các tiến trình trên nút đầu cuối trao đổi thông điệp thông qua **Socket** (cơ chế do tầng giao vận cung cấp), định danh bằng `IP + Số hiệu cổng`. Cổng dịch vụ tiêu chuẩn (*well-known ports*, đăng ký với IANA) nằm trong khoảng `0..1023`.
- **Ba mô hình kiến trúc ứng dụng**:

| Mô hình | Đặc điểm | Ví dụ |
|---|---|---|
| **Client / Server** | Server luôn online, địa chỉ cố định; client gửi yêu cầu tới server, các client không liên lạc trực tiếp | Web, Email, DNS, FTP |
| **Ngang hàng thuần túy (P2P)** | Không có máy chủ trung tâm; các peer vừa là client vừa là server, giao tiếp trực tiếp | Gnutella |
| **Mô hình lai (Hybrid)** | Máy chủ trung tâm quản lý người dùng/tìm kiếm, sau đó các máy trao đổi dữ liệu trực tiếp P2P | Skype, BitTorrent |

### Hệ thống tên miền (DNS)

- **Vai trò**: phân giải tên miền gợi nhớ (tầng ứng dụng) sang địa chỉ IP (tầng mạng). Quản lý phân cấp hình cây (quốc tế: ICANN; Việt Nam: VNNIC).
- **Phân cấp máy chủ DNS**:
  - **Root server** (13 hệ thống trên Internet): trỏ xuống TLD server.
  - **TLD server** (*Top-Level Domain*): quản lý đuôi `.com`, `.vn`, `.edu`, `.org`...
  - **Authoritative DNS server**: quản lý tên miền của tổ chức cụ thể (như `hust.edu.vn`).
  - **Local DNS server** (của ISP/cơ quan): không thuộc cây phân cấp chính thức, đóng vai trò resolver trung gian và lưu cache theo `TTL`.
- **Giao thức và truy vấn**: dùng **UDP/TCP cổng 53**. Hai chế độ:
  - **Phân giải tương tác (*Iterative*, mặc định)**: local resolver lần lượt tự hỏi Root → TLD → Authoritative.
  - **Phân giải đệ quy (*Recursive*)**: máy chủ được hỏi tự đứng ra hỏi tiếp các cấp trên rồi trả kết quả cuối cùng (giảm gánh cho client nhưng tăng tải cho DNS server).
- **Thông điệp và bản ghi**: DNS Query và DNS Reply dùng chung khuôn dạng (`ID`, `Flags`, `Question`, `Answer`, `Authority`, `Additional`). Bản ghi thường gặp: `A` (tên miền → IPv4), `NS` (máy chủ tên miền), `SOA`, `CNAME`, `MX`.

### Web, HTTP và HTTPS

- **URL**: `protocol://hostname[:port]/directory-path/resource`.
- **HTTP** (*HyperText Transfer Protocol*): mô hình Client/Server, chạy trên **TCP cổng 80**; thông điệp dạng ASCII gồm `Request` (phương thức `GET`, `POST`, `HEAD`, `PUT`, `DELETE`) và `Response` (mã trạng thái: `200 OK`, `301 Moved Permanently`, `400 Bad Request`, `404 Not Found`, `505 HTTP Version Not Supported`).
- **So sánh HTTP/1.0 và HTTP/1.1**:
  - **HTTP/1.0 (không duy trì / *non-persistent*)**: mỗi đối tượng web (HTML, ảnh, CSS...) phải mở một kết nối TCP mới rồi đóng, tốn ít nhất `2 × RTT + truyền` cho mỗi đối tượng.
  - **HTTP/1.1 (duy trì / *persistent*)**: mặc định giữ kết nối TCP (`Connection: keep-alive`) để truyền nhiều đối tượng; hỗ trợ **pipelining** (gửi liên tiếp nhiều request không cần chờ từng response).
- **Stateless và Cookie**: HTTP không lưu trạng thái của các yêu cầu trước (*stateless*). Để duy trì phiên đăng nhập/giỏ hàng, server trả tiêu đề `Set-Cookie` trong Response, trình duyệt lưu lại và tự đính kèm `Cookie` vào các Request sau.
- **HTTPS**: chạy HTTP qua **SSL/TLS** (cổng **443**), đảm bảo **xác thực** máy chủ, **toàn vẹn** dữ liệu và **bí mật** (mã hóa), nhưng không chống được tấn công khai thác lỗ hổng logic của bản thân ứng dụng web.

### Dịch vụ Email, FTP và DHCP

| Dịch vụ / Giao thức | Cổng TCP/UDP | Vai trò và cơ chế chính |
|---|---|---|
| **SMTP** | TCP `25` | Đẩy thư từ MUA (Outlook, Thunderbird) lên MTA và chuyển thư giữa các MTA |
| **POP3** | TCP `110` | MUA kéo (tải) toàn bộ thư từ mail server về máy |
| **IMAP** | TCP `143` | Truy cập, lưu trữ và xử lý thư mục thư trực tiếp trên mail server |
| **FTP** | TCP `21`, `20` | Truyền file **out-of-band**: cổng `21` cho kết nối điều khiển (`USER`, `PASS`, `LIST`, `RETR`, `STOR`), cổng `20` cho kết nối dữ liệu |
| **DHCP** | UDP `67`, `68` | Dịch vụ ứng dụng cấp phát tự động IP, Netmask, Default Gateway, DNS qua 4 bước (`Discover` → `Offer` → `Request` → `ACK`) |

- **Khuôn dạng Email**: **RFC 822** (phần đầu `From`, `To`, `Subject`, dòng trắng, phần thân ASCII) và **MIME** (mở rộng gửi tệp đa phương tiện, mã hóa `base64`). Webmail dùng trình duyệt làm MUA giao tiếp với MTA qua HTTP/HTTPS.

### Ví dụ: thời gian tải trang web HTTP/1.0 vs HTTP/1.1

Một trang `index.html` có tham chiếu tới `10` ảnh nhỏ trên cùng server (giả sử thời gian truyền file không đáng kể so với `RTT`, mỗi kết nối TCP cần `1 RTT` bắt tay):

- **HTTP/1.0 (không duy trì)**: `1` lần tải `index.html` (`2 RTT`) + `10` lần mở kết nối tải ảnh (`10 × 2 RTT`) = `22 RTT` (nếu mở tuần tự).
- **HTTP/1.1 (duy trì, không pipeline)**: `1 RTT` mở TCP + `1 RTT` lấy `index.html` + `10 × 1 RTT` lần lượt lấy 10 ảnh = `12 RTT`.
- **HTTP/1.1 (duy trì, có pipeline)**: `1 RTT` mở TCP + `1 RTT` lấy `index.html` + `1 RTT` gửi gộp cả 10 yêu cầu ảnh = `3 RTT`.

### Lưu ý khi thi

- Học thuộc bảng cổng chuẩn: `FTP` (`20` dữ liệu / `21` điều khiển), `SMTP` (`25`), `DNS` (`53`), `DHCP` (`67/68`), `HTTP` (`80`), `POP3` (`110`), `IMAP` (`143`), `HTTPS` (`443`).
- Nhớ rõ **SMTP** là giao thức **gửi/chuyển** thư; **POP** và **IMAP** là giao thức **nhận** thư (IMAP quản lý trên server, POP tải về).
- Phân biệt HTTP `GET` (tham số gắn trên URL) với `POST` (tham số nằm trong body); `HTTP/1.0` không duy trì kết nối mặc định, `HTTP/1.1` duy trì kết nối mặc định.
- Đừng nhầm lẫn **DNS** (phân giải tên miền ↔ IP ở tầng ứng dụng) với **ARP** (phân giải IP → MAC trong mạng LAN).
- Hiểu rõ ý nghĩa **stateless** của HTTP: server không tự nhớ phiên giữa 2 request nên cần **Cookie** (hoặc session token).
