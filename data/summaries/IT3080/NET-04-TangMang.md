## Chương 4. Tầng liên mạng

Tầng mạng đảm nhận chuyển tiếp gói tin (**datagram**) từ nút nguồn tới nút đích xuyên qua nhiều mạng khác nhau, bao gồm định địa chỉ IPv4/IPv6, phân mảnh, chuyển tiếp tại router, NAT, định tuyến nội/ngoại vùng và các giao thức bổ trợ (DHCP, ICMP, ARP).

### Tổng quan và Địa chỉ IPv4 (CIDR & Subnetting)

- **Vai trò**: truyền *host-to-host* qua các **router**. Giao thức chính là **IP** (hướng không liên kết, *best-effort*, không tin cậy, là giao thức được định tuyến — *routed protocol*).
- **Địa chỉ IPv4 (32 bit)**: viết dạng thập phân có chấm (4 octet `0..255`), chia làm `Network ID (n bit đầu)` + `Host ID (32 - n bit cuối)`.
- **Địa chỉ đặc biệt**:
  - **Địa chỉ mạng**: toàn bộ bit `Host ID = 0` (`0.0.0.0` đại diện mọi mạng).
  - **Địa chỉ quảng bá (*Broadcast*)**: toàn bộ bit `Host ID = 1` (`255.255.255.255` là broadcast cục bộ).
  - **Private IP (RFC 1918)**: `10.0.0.0/8`, `172.16.0.0/12` (`172.16.0.0` – `172.31.255.255`), `192.168.0.0/16` (`192.168.0.0` – `192.168.255.255`).
  - **Khác**: Loopback `127.0.0.0/8`, Link-local `169.254.0.0/16`, Multicast `224.0.0.0` – `239.255.255.255`.
- **Classful vs CIDR**: phân lớp cố định (A/B/C/D/E) gây lãng phí địa chỉ; **CIDR** (*Classless Inter-Domain Routing*) dùng mặt nạ `/n` linh hoạt:
  - `Địa chỉ mạng = IP AND Netmask` (giữ `n` bit đầu, đặt `32 - n` bit cuối thành `0`).
  - Số địa chỉ **máy trạm (Unicast)** dùng được trong mạng `/n`: `2^(32 - n) - 2` (trừ địa chỉ mạng và broadcast).
- **Chia mạng con (Subnet) & Gộp đường (*Route Aggregation*)**: mượn `k` bit đầu của phần Host ID để chia thành `2^k` mạng con với mặt nạ mới `/(n + k)`; ngược lại, nhiều mạng con liên tiếp cùng cổng ra có thể gộp thành một tiền tố chung ngắn hơn để thu gọn bảng định tuyến.

### Tiêu đề IPv4, Phân mảnh, Chuyển tiếp và NAT

- **Tiêu đề IPv4 (tối thiểu 20 byte)**:
  - `Version` (4 bit: `0100` là IPv4), `HLEN` (4 bit, đơn vị **4 byte**, từ `5` đến `15`, tức `20..60 byte`), `DS` (QoS), `Total Length` (16 bit, tổng byte cả header + data, tối đa `65535`).
  - `Identification` (16 bit), `Flags` (3 bit: bit 2 là *Don't Fragment*, bit 3 là `MF` — *More Fragments*), `Fragment Offset` (13 bit, đơn vị **8 byte**).
  - `TTL` (8 bit, tối đa `255`): mỗi router đi qua giảm `TTL` đi `1`; nếu `TTL = 0` thì hủy gói và gửi ICMP Time Exceeded.
  - `Protocol` (8 bit, phân kênh lên tầng trên): `1 = ICMP`, `2 = IGMP`, `6 = TCP`, `17 = UDP`, `89 = OSPF`.
  - `Header Checksum`, `Source IP`, `Destination IP`, `Options`.
- **Phân mảnh (*Fragmentation*)**: khi gói vượt quá **MTU** của liên kết, router chia gói thành nhiều mảnh (dữ liệu mỗi mảnh trừ mảnh cuối phải chia hết cho **8 byte**), cùng `Identification`, các mảnh đầu có `MF = 1`, mảnh cuối `MF = 0`; gói chỉ được **hợp mảnh tại nút đích**.
- **Chuyển tiếp (*Longest Matching*)**: router so khớp IP đích với các tiền tố trong bảng chuyển tiếp và chọn mục khớp có mặt nạ `/n` **lớn nhất**; nếu không khớp mục nào thì đẩy ra cổng mặc định (`0.0.0.0/0`), không có thì hủy gói.
- **NAT / PAT**: chuyển đổi giữa IP private (LAN) và IP public (Internet): **Static NAT** (1–1 cố định cho server), **Dynamic NAT** (lấy từ pool public IP), **PAT / NAT Overloading** (nhiều IP private dùng chung 1 IP public nhờ ánh xạ thêm **số hiệu cổng**).

### Giao thức IPv6

- Địa chỉ **128 bit** (8 nhóm 4 chữ số hex phân cách `:`, rút gọn chuỗi `0` liên tiếp bằng `::` tối đa 1 lần); gồm `64-bit Network Prefix` + `64-bit Interface ID` (chuẩn EUI-64 từ MAC).
- 3 dạng địa chỉ: **Unicast**, **Anycast** (gửi tới nút gần nhất trong nhóm), **Multicast** (bắt đầu `FF` / `1111 1111`; **không có Broadcast**).
- Header cố định **40 byte**, đơn giản hơn IPv4: bỏ `Checksum`, **không phân mảnh tại router**, đổi `TTL` thành `Hop Limit`, dùng `Next Header` nối các tiêu đề mở rộng; tích hợp chuẩn IPSec và tự động cấu hình.

### Định tuyến: Nội vùng (RIP, OSPF) và Ngoại vùng (BGP)

- **Phân cấp**: Internet chia thành các hệ tự trị **AS** (*Autonomous System*, định danh bằng ASN). Trong một AS dùng **IGP** (*Interior Gateway Protocol*); giữa các AS dùng **EGP** (*Exterior Gateway Protocol*).

| Giao thức | Loại & Giải thuật | Độ đo chi phí | Đặc điểm chính |
|---|---|---|---|
| **RIP** (v1, v2) | IGP · **Distance Vector** (Bellman-Ford) | Số chặng (*hop count*, tối đa `15` ở v1) | Trao đổi bảng với hàng xóm mỗi `30 s`; có thể gặp **đếm tới vô cùng** (*count-to-infinity*) → chống bằng Split Horizon, Poison Reverse |
| **OSPF** | IGP · **Link State** (Dijkstra SPT) | Băng thông (`100 Mbps / bandwidth`) | Quảng bá **LSA** (*flooding*) toàn vùng, mỗi router tự tính cây ngắn nhất; hội tụ nhanh, hỗ trợ chia vùng cho mạng lớn |
| **BGP** (v4) | EGP · **Path Vector** (TCP cổng `179`) | **Chính sách** (`LOCAL_PREF`, `AS_PATH`, `ORIGIN`, `MED`...) | Quảng bá toàn bộ chuỗi `AS_PATH` (dễ phát hiện vòng lặp), quảng bá có chọn lọc; gồm **eBGP** (giữa các AS) và **iBGP** (trong cùng AS) |

### DHCP, ICMP và ARP

- **DHCP**: cấp tự động IP, Netmask, Default Gateway, DNS qua 4 bước (`Discover` broadcast → `Offer` → `Request` broadcast → `ACK`). Gia hạn thuê tại `0.5 × T` (unicast) và `0.875 × T` (broadcast). Khác mạng LAN cần **DHCP Relay** trên router.
- **ICMP** (`Protocol = 1`): báo lỗi (`Type 3` Destination Unreachable, `Type 11` Time Exceeded) và truy vấn. `ping` dùng Echo Request (`Type 8`) / Echo Reply (`Type 0`) để đo RTT; `traceroute`/`tracert` gửi gói với `TTL = 1, 2, 3...` để thu về `Type 11` từ từng router chặng.
- **ARP**: phân giải **IP → MAC** trong cùng LAN (`ARP Request` gửi **broadcast**, `ARP Reply` trả **unicast**). Gửi ra mạng khác thì gói cần MAC của **default gateway**.

### Ví dụ: phân mảnh IPv4 và chia mạng con

- **Phân mảnh**: Gói tin `4020 byte` (gồm `20 byte` header + `4000 byte` data) đi qua đường truyền `MTU = 1500 byte`. Phần data tối đa mỗi mảnh là `1500 - 20 = 1480 byte` (chia hết cho `8`):
  - Mảnh 1: `length = 1500` (`1480` data), `MF = 1`, `offset = 0`.
  - Mảnh 2: `length = 1500` (`1480` data), `MF = 1`, `offset = 1480 / 8 = 185`.
  - Mảnh 3: `length = 1060` (`1040` data còn lại + `20` header), `MF = 0`, `offset = 2960 / 8 = 370`.
- **Mạng con**: Khối `203.178.142.128/25` có `Netmask = 255.255.255.128`, địa chỉ mạng là `.128`, broadcast là `.255`, dùng được `2^7 - 2 = 126` host (`.129`..`.254`).

### Lưu ý khi thi

- Đừng quên trừ `2` khi tính số host khả dụng (`2^(32 - n) - 2`), và kiểm tra kỹ `172.16.0.0/12` chỉ kéo dài tới `172.31.255.255` (`172.32.x.x` là IP **công cộng**).
- `Fragment Offset` luôn tính theo đơn vị **8 byte**, và phần dữ liệu của các mảnh không phải mảnh cuối **bắt buộc** chia hết cho `8`.
- **Longest Matching**: khi nhiều dòng trong bảng định tuyến cùng khớp IP đích, chọn dòng có `/n` **lớn nhất**, bất kể thứ tự xuất hiện.
- Phân biệt rõ **ICMP** (tầng mạng, `ping`/`traceroute`), **ARP** (tìm MAC từ IP trong LAN), và **BGP** (dùng TCP cổng `179`, chọn đường ưu tiên `LOCAL_PREF` lớn hơn trước khi xét độ dài `AS_PATH` ngắn hơn).
