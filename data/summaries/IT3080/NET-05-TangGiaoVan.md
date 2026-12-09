## Chương 5. Tầng giao vận

Tầng giao vận cung cấp kênh truyền thông logic trực tiếp giữa các **tiến trình ứng dụng** chạy trên các máy đầu cuối, gồm hai giao thức trụ cột là UDP (nhanh, không tin cậy) và TCP (tin cậy, hướng liên kết).

### Tổng quan, Dồn kênh/Phân kênh và UDP

- **Vị trí triển khai**: chỉ cài đặt trên **hệ thống đầu cuối** (không có trên router hay switch). Đơn vị dữ liệu: *segment* (TCP) hoặc *datagram* (UDP).
- **Dồn kênh (*Multiplexing*) và Phân kênh (*Demultiplexing*)**:
  - Dùng **số hiệu cổng 16-bit** kết hợp địa chỉ IP để chuyển dữ liệu tới đúng socket của tiến trình.
  - **UDP socket** được xác định bởi cặp `(IP đích, cổng đích)`.
  - **TCP socket** được xác định bởi bộ 4: `(IP nguồn, cổng nguồn, IP đích, cổng đích)`.
- **Checksum (16-bit)**: chia dữ liệu thành các đoạn 16-bit, cộng dồn (tràn thì cộng bit nhớ vào kết quả) rồi đảo bit. Bên nhận cộng toàn bộ các đoạn cùng checksum; nếu xuất hiện bit `0` là gói bị lỗi.
- **Giao thức UDP** (*User Datagram Protocol*):
  - **Đặc điểm**: hướng không kết nối (*connectionless*), truyền *best-effort* (gửi 1 lần, không ACK, không phát lại), không kiểm soát luồng và không kiểm soát tắc nghẽn.
  - **Khuôn dạng**: header rất gọn (`8 byte`: `src port`, `dst port`, `length`, `checksum`) + payload.
  - **Ưu / Nhược**: trễ thấp, không tốn công thiết lập/lưu trạng thái → phù hợp **VoIP, video streaming, DNS, game online**; nhược điểm là có thể mất gói và làm nghẽn mạng.

### Giao thức TCP và cơ chế truyền tin cậy

- **Đặc điểm TCP**: hướng liên kết, truyền theo **dòng byte (*byte stream*)** tin cậy, song công (*full-duplex*), dùng vùng đệm, truyền kiểu *pipeline*, có kiểm soát luồng và kiểm soát tắc nghẽn.
- **Các trường quan trọng trong TCP header**:
  - `Sequence Number` (32-bit): số thứ tự của **byte đầu tiên** trong phần dữ liệu (*payload*) của đoạn tin.
  - `Acknowledgement Number` (32-bit): số thứ tự của **byte tiếp theo mà bên nhận mong muốn nhận** (báo nhận tích lũy).
  - `Receive Window` (`rwnd`): số byte vùng đệm trống bên nhận có thể tiếp nhận.
  - Các cờ điều khiển (`1 bit`): `SYN` (thiết lập), `ACK` (báo nhận hợp lệ), `FIN` (đóng kết nối), `RST` (reset bất thường), `PSH` (đẩy dữ liệu ngay), `URG` (dữ liệu khẩn).
- **Vòng đời kết nối TCP**:
  1. **Thiết lập (Bắt tay 3 bước)**: A gửi `SYN (seq=x)` → B trả `SYN-ACK (seq=y, ack=x+1)` → A gửi `ACK (ack=y+1)` (có thể kèm dữ liệu).
  2. **Truyền dữ liệu**: phát lại khi hết `timeout` hoặc kích hoạt **Hồi phục nhanh (*Fast Retransmit*)** ngay khi nhận được **3 ACK trùng lặp** liên tiếp cho cùng `ack#`.
  3. **Đóng kết nối**: mỗi chiều gửi `FIN` và nhận `ACK` xác nhận (`FIN_WAIT_1`, `FIN_WAIT_2`, `TIME_WAIT` chờ `2 × MSS`, `CLOSE_WAIT`, `LAST_ACK`, `CLOSED`).

### Kiểm soát luồng và Cửa sổ trượt (ARQ)

- **Mục tiêu kiểm soát luồng**: đảm bảo bên gửi không làm tràn bộ đệm của bên nhận (`rwnd = RcvBuffer - [LastByteRcvd - LastByteRead]`). Bên nhận gắn `rwnd` vào mỗi đoạn tin gửi về.
- **Stop-and-Wait vs Pipeline**:
  - **Stop-and-Wait**: gửi 1 gói rồi chờ ACK mới gửi tiếp; hiệu suất thấp `H = (L/R) / (RTT + L/R)`.
  - **Pipeline / Cửa sổ trượt (*Sliding Window*)**: gửi liên tiếp tối đa `N` gói chưa cần ACK ngay, hiệu suất tăng lên `min(1, N × (L/R) / (RTT + L/R))`.
- **Hai kỹ thuật ARQ trên cửa sổ trượt**:

| Kỹ thuật | Phía nhận | Phía gửi khi mất/timeout một gói |
|---|---|---|
| **Go-Back-N (GBN)** | Chỉ chấp nhận gói đúng thứ tự; gửi ACK tích lũy | Phát lại **toàn bộ** các gói từ gói đầu tiên chưa có ACK trở đi |
| **Selective Repeat / Reject (SR)** | Lưu đệm các gói đến sau đúng; ACK riêng từng gói | Chỉ phát lại **duy nhất** gói bị mất hoặc không nhận được ACK |

### Kiểm soát tắc nghẽn TCP

- **Mục tiêu**: tránh làm quá tải mạng lõi; tổng dữ liệu đang bay của bên gửi phải thỏa mãn `≤ min(rwnd, cwnd)`, trong đó `cwnd` là **cửa sổ tắc nghẽn** (*congestion window*) và `ssthresh` là ngưỡng chuyển pha.
- **Hai pha tăng tốc**:
  - **Slow Start (SS)**: bắt đầu `cwnd = 1 MSS`; mỗi khi nhận 1 ACK thì `cwnd` tăng thêm `1 MSS` → sau mỗi `RTT`, `cwnd` tăng **gấp đôi** (tăng hàm mũ) cho tới khi `cwnd ≥ ssthresh`.
  - **Tránh tắc nghẽn (*Congestion Avoidance* / Additive Increase)**: khi `cwnd ≥ ssthresh`, tăng tuyến tính `+1 MSS` cho mỗi `RTT` (khi toàn bộ cửa sổ được ACK).
- **Phản ứng khi xảy ra tắc nghẽn**:
  - **Phát hiện bằng Timeout** (tắc nghẽn nặng): `ssthresh = cwnd / 2`, đặt lại `cwnd = 1 MSS`, quay về pha **Slow Start**.
  - **Phát hiện bằng 3 ACK trùng lặp** (tắc nghẽn nhẹ — *Fast Recovery*): `ssthresh = cwnd / 2`, đặt `cwnd = ssthresh`, chuyển sang pha **Congestion Avoidance** (tăng tuyến tính).

### Ví dụ: theo dõi `cwnd` trong kiểm soát tắc nghẽn TCP

Giả sử `MSS = 1`, ban đầu `cwnd = 1`, `ssthresh = 8`:

1. Pha **Slow Start**: qua các `RTT` liên tiếp, `cwnd` tăng `1 → 2 → 4 → 8` (chạm `ssthresh = 8`).
2. Pha **Congestion Avoidance**: `cwnd` tăng tuyến tính `8 → 9 → 10 → 11 → 12`.
3. Tại `cwnd = 12`, bên gửi nhận **3 ACK trùng lặp**: đặt `ssthresh = 12 / 2 = 6`, `cwnd = 6` và tiếp tục **Congestion Avoidance** (`6 → 7 → 8...`).
4. Nếu tại `cwnd = 12` xảy ra **Timeout**: đặt `ssthresh = 12 / 2 = 6`, `cwnd = 1` và quay lại **Slow Start** (`1 → 2 → 4 → 6`, rồi tăng tuyến tính `7 → 8...`).

### Lưu ý khi thi

- Phân biệt rạch ròi: **Kiểm soát luồng** dùng `rwnd` để bảo vệ **bên nhận**; **Kiểm soát tắc nghẽn** dùng `cwnd` để bảo vệ **mạng**; lượng dữ liệu gửi thực tế giới hạn bởi `min(rwnd, cwnd)`.
- Bẫy thường gặp: khi gặp **Timeout**, `cwnd` tụt về `1 MSS`; khi gặp **3 ACK trùng lặp**, `cwnd` chỉ giảm một nửa (`ssthresh = cwnd / 2`), **không** tụt về `1`.
- Trong TCP, `Seq#` tính theo **byte**, còn `Ack#` là **số thứ tự byte kế tiếp đang chờ** (ví dụ nhận 20 byte từ `seq=100` đến `119` thì trả `ACK = 120`).
- Nhớ các cờ đóng kết nối là `FIN` + `ACK` (hoặc `RST` khi hủy đột ngột), còn thiết lập kết nối là `SYN` + `ACK`.
- **UDP** không có kiểm soát tắc nghẽn và không tin cậy, nhưng vẫn có **checksum** phát hiện lỗi và **số hiệu cổng** để dồn/phân kênh.
