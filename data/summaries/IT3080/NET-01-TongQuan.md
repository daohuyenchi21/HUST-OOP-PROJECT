## Chương 1. Tổng quan về mạng máy tính và truyền thông

Chương 1 giới thiệu các khái niệm nền tảng của mạng máy tính, so sánh chuyển mạch kênh với chuyển mạch gói, cách tính độ trễ và kiến trúc phân tầng OSI / TCP/IP.

### Khái niệm cơ bản và phân loại mạng

- **Mạng máy tính**: tập hợp các nút đầu cuối (*host / end-system*), thiết bị mạng trung gian (*hub, switch, router*) kết nối qua đường truyền vật lý và giao tiếp theo một kiến trúc, giao thức xác định.
- **Thông số đường truyền**:
  - **Băng tần** (*frequency band*): dải tần số truyền tín hiệu hiệu quả.
  - **Băng thông** (*bandwidth*, `R`, đơn vị `bps`): tốc độ truyền tối đa của một liên kết.
  - **Thông lượng** (*throughput*): lượng dữ liệu truyền thành công qua một điểm trong một đơn vị thời gian; bị giới hạn bởi **nút thắt cổ chai** (*bottleneck*): `min(R_1, R_2, ..., R_n)`.
  - **BER** (*Bit Error Rate* = số bit lỗi ÷ tổng số bit truyền): phản ánh **độ tin cậy** của đường truyền (cùng với tỷ lệ mất gói).
  - **Độ suy hao**: mức suy giảm cường độ tín hiệu trên đường truyền.
- **Topology và phương thức truyền**:
  - **Topology vật lý**: Bus (trục), Ring (vòng), Star (sao), Mesh (lưới).
  - **Topology logic**: điểm–điểm (*point-to-point*) hoặc điểm–đa điểm / quảng bá (*broadcast*).
  - **Hướng đích**: *Unicast* (1–1), *Multicast* (1–nhóm), *Broadcast* (1–tất cả trong miền).
- **Phân loại theo phạm vi**: **PAN** (vài chục mét; Bluetooth, NFC) → **LAN** (vài km; Ethernet, Wi-Fi) → **MAN** (hàng trăm km) → **WAN** (hàng nghìn km; 3G/4G/5G, GPON) → **GAN** (toàn cầu; Internet — "mạng của các mạng" kết nối qua ISP, IXP, CDN).
- **Định tuyến vs Chuyển tiếp**: *Định tuyến* (routing) là xác định đường đi tới đích (tạo bảng chuyển tiếp); *Chuyển tiếp* (forwarding) là đẩy gói tin từ cổng vào sang cổng ra theo bảng đó.

### Chuyển mạch kênh và chuyển mạch gói

| Tiêu chí | Chuyển mạch kênh (*Circuit Switching*) | Chuyển mạch gói (*Packet Switching*) |
|---|---|---|
| Tài nguyên | Cấp phát **dành riêng** cho mỗi kết nối | **Chia sẻ** chung cho mọi người dùng |
| Pha hoạt động | 3 bước: Thiết lập kênh → Truyền → Hủy kênh | Không cần thiết lập trước; truyền theo gói (`header + payload`) |
| Cơ chế tại nút | Ghép kênh **TDM** (khe thời gian) hoặc **FDM** (băng tần) | **Lưu và chuyển tiếp** (*store-and-forward*) + hàng đợi FIFO |
| Ưu điểm | Trễ chuyển mạch thấp, đảm bảo QoS ổn định | Tận dụng băng thông tốt, phục vụ được nhiều người dùng hơn |
| Nhược điểm | Lãng phí khi kênh rỗi ("kênh trắng"), lỗi phải lập lại | Có trễ hàng đợi, **mất gói** khi tràn đệm, gói có thể đến lệch thứ tự |

### Độ trễ, RTT và MTU

Tổng trễ tại một nút mạng gồm 4 thành phần:

```text
d_nodal = d_proc + d_queue + d_trans + d_prop
```

- `d_proc` (**trễ xử lý**): kiểm tra lỗi bit, tra bảng chuyển tiếp để chọn cổng ra (thường rất nhỏ, `< µs`).
- `d_queue` (**trễ hàng đợi**): thời gian chờ trong bộ đệm khi lưu lượng đến `L × a` tiến gần băng thông `R` (`La/R → 1` thì trễ tăng mạnh; `La/R > 1` thì tràn hàng đợi, mất gói).
- `d_trans` (**trễ truyền tải**): `L / R` (kích thước gói `L` tính bằng **bit** ÷ băng thông `R` tính bằng `bps`).
- `d_prop` (**trễ lan truyền**): `d / s` (độ dài đường truyền `d` ÷ tốc độ tín hiệu `s ≈ 2 × 10^8 m/s`).
- **RTT** (*Round Trip Time*): trễ khứ hồi 2 chiều từ lúc gửi gói đến lúc nhận phản hồi.
- **MTU** (*Maximum Transmission Unit*): kích thước gói tối đa trên đường truyền (ví dụ Ethernet ~1500 byte payload). Đặt MTU để **giảm xác suất gói chứa bit lỗi** (`1 - (1 - BER)^(L_bit)`) và giảm lượng dữ liệu phải truyền lại khi lỗi/mất gói. Không đặt MTU quá nhỏ vì tiêu đề chiếm tỷ lệ lớn làm giảm hiệu suất truyền: `H = payload / (header + payload)`.

### Kiến trúc phân tầng: OSI và TCP/IP

- **Nguyên lý phân tầng**: mỗi tầng dùng dịch vụ tầng dưới thông qua **SAP** (*Service Access Point* / API) và cung cấp dịch vụ cho tầng trên; các tầng thấp "trong suốt" với tầng trên.
- **Đóng gói (*Encapsulation*)**: bên gửi thêm tiêu đề (*header*) ở mỗi tầng thành đơn vị dữ liệu giao thức **PDU**; bên nhận xử lý và bóc tiêu đề (*decapsulation*) ngược lên.
- **Giao thức đồng cấp**: bộ quy tắc về khuôn dạng, ngữ nghĩa, thứ tự thông điệp; gồm **hướng liên kết** (tin cậy, có thiết lập–truyền–hủy) và **hướng không liên kết** (*best-effort*, không thiết lập trước).

| Tầng OSI (7 tầng, dưới → trên) | Tầng TCP/IP (5 tầng) | Thiết bị / Định danh tiêu biểu |
|---|---|---|
| 1. Vật lý (*Physical*) | 1. Vật lý | Hub, Repeater; truyền dòng bit |
| 2. Liên kết dữ liệu (*Data Link*) | 2. Liên kết dữ liệu | Switch, Bridge, NIC; địa chỉ **MAC (48 bit)** |
| 3. Mạng (*Network*) | 3. Mạng (IP duy nhất — "đồng hồ cát") | Router; địa chỉ **IP (32/128 bit)** |
| 4. Giao vận (*Transport*) | 4. Giao vận | Chỉ ở nút đầu cuối; **Số hiệu cổng (16 bit)** |
| 5. Phiên · 6. Trình diễn · 7. Ứng dụng | 5. Ứng dụng | Chỉ ở nút đầu cuối; **Tên miền** (`soict.hust.edu.vn`) |

### Ví dụ: tính thời gian truyền và nút cổ chai

Truyền file `10 MB` qua 3 liên kết nối tiếp `4 Mbps`, `1 Mbps`, `2 Mbps` (bỏ qua trễ lan truyền và trễ xử lý tại nút trung gian):

- Nút cổ chai có băng thông nhỏ nhất: `R_min = 1 Mbps = 10^6 bps`.
- Đổi kích thước sang bit: `10 MB = 10 × 8 = 80 Mbit = 80 × 10^6 bit`.
- Thời gian truyền xấp xỉ: `T = 80 Mbit ÷ 1 Mbps = 80 s`.

Một gói tin đi từ host A qua `k` router tới host B sẽ đi qua `k + 1` liên kết, tức đi qua `2 × (k + 1)` card mạng / giao diện (mỗi đầu liên kết là 1 giao diện; ví dụ qua 13 router là `2 × 14 = 28` giao diện).

### Lưu ý khi thi

- Đổi đúng đơn vị trước khi chia: `1 Byte = 8 bit`, `1 Mbps = 10^6 bps`, `1 km = 10^3 m`.
- **Băng thông** là dung lượng tối đa (bps), **độ trễ** là thời gian (s), còn **BER** và tỷ lệ mất gói mới đánh giá **độ tin cậy**.
- Phân biệt `d_trans = L/R` (phụ thuộc kích thước gói và băng thông) với `d_prop = d/s` (phụ thuộc khoảng cách và tốc độ lan truyền, không phụ thuộc kích thước gói).
- Nhớ đúng thứ tự 7 tầng OSI (từ dưới lên: *Vật lý → Liên kết → Mạng → Giao vận → Phiên → Trình diễn → Ứng dụng*) và TCP/IP gộp 3 tầng trên cùng thành **Ứng dụng**.
- Trên đường đi, chỉ **nút đầu cuối** cài đủ tầng Giao vận và Ứng dụng; **router** xử lý đến tầng Mạng, **switch** đến tầng Liên kết, **hub/repeater** ở tầng Vật lý.
