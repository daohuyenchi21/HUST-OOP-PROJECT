## Chương 3. Tầng liên kết dữ liệu

Tầng liên kết dữ liệu chịu trách nhiệm đóng gói và truyền khung tin (**frame**) giữa hai nút mạng kế tiếp nhau trên cùng một liên kết vật lý, gồm địa chỉ MAC, phát hiện lỗi, điều khiển đa truy nhập và chuyển mạch LAN/VLAN/FTTx.

### Chức năng, Địa chỉ MAC và Kiểm soát lỗi

- **Hai tầng con**:
  - **LLC (*Logical Link Control*, IEEE 802.2)**: kết nối với tầng mạng, phân/dồn kênh (qua DSAP/SSAP) và kiểm soát luồng/lỗi (thực tế TCP/IP chỉ dùng chế độ *Unacknowledged connectionless* với U-frame).
  - **MAC (*Media Access Control*)**: đóng gói frame, định địa chỉ vật lý, phát hiện/sửa lỗi và điều khiển truy nhập đường truyền dùng chung.
- **Triển khai**: cài trên card mạng (**NIC**).
- **Địa chỉ MAC**: dài **48 bit** (6 byte hex, ví dụ `00:11:24:79:8e:82`), 3 byte đầu là mã nhà sản xuất (**OUI**); cố định, không phân cấp. Địa chỉ quảng bá LAN là `FF-FF-FF-FF-FF-FF`.
- **Kiểm soát lỗi (EDC)**:
  - **Parity**: parity đơn chỉ phát hiện lỗi lẻ bit (không sửa được); parity 2 chiều phát hiện và sửa được lỗi 1 bit.
  - **Checksum**: cộng bù 1 các đoạn `n` bit rồi đảo bit (dùng ở IP/TCP/UDP).
  - **CRC (*Cyclic Redundancy Check*)**: dùng phổ biến nhất ở tầng liên kết dữ liệu; phía gửi thêm `k` bit `0` vào frame `F` (`F_k`), chia modulo-2 (XOR) cho đa thức sinh `P` (bậc `k`) lấy phần dư `R` gắn vào sau `F`; phía nhận lấy `FR` chia `P`, dư `0` là truyền đúng.
- **Kiểm soát luồng Stop-and-Wait ARQ**: nguồn gửi 1 frame rồi chờ ACK (hoặc phát lại khi gặp NAK / hết timeout `≥ 1 RTT`); cần đánh số thứ tự để lọc frame trùng khi ACK bị mất. Tổng thời gian truyền: `T_tổng = Số frame × (T_transmit + RTT)`.

### Điều khiển truy nhập đường truyền (Multiple Access)

Áp dụng cho liên kết **điểm–đa điểm** (LAN bus, hub, mạng không dây) để tránh hoặc xử lý đụng độ (*collision*).

| Nhóm | Giao thức tiêu biểu | Nguyên lý và hiệu suất / đặc điểm |
|---|---|---|
| **Chia kênh** | **FDMA, TDMA, CDMA** | Chia theo tần số (FDMA), khe thời gian (TDMA) hoặc mã trực giao `C_m × C_k = 0` khi `m ≠ k` (CDMA). Công bằng khi tải cao, lãng phí khi tải thấp |
| **Truy nhập ngẫu nhiên** | **Pure Aloha** | Truyền ngay khi có dữ liệu; đụng độ rất cao, hiệu suất tối đa **18,4%** |
| **Truy nhập ngẫu nhiên** | **Slotted Aloha** | Đồng bộ khe thời gian, chỉ phát ở đầu slot; hiệu suất tối đa **36,8%** |
| **Truy nhập ngẫu nhiên** | **CSMA/CD** (Ethernet 802.3) | *Nghe trước khi nói* + **nghe trong khi nói** (*listen while talk*); thấy đụng độ thì phát **JAM**, dừng và chờ **backoff** ngẫu nhiên |
| **Truy nhập ngẫu nhiên** | **CSMA/CA** (Wi-Fi 802.11) | Không nghe được đụng độ trực tiếp trên sóng vô tuyến → **tránh đụng độ** bằng chờ kênh rỗi đủ **DIFS** + khoảng **backoff** ngẫu nhiên |
| **Lần lượt** | **Token Passing** (802.4, 802.5) | Luân chuyển **thẻ bài** (*token*) rỗi/bận trên vòng vật lý (Token Ring) hoặc vòng logic (Token Bus); không đụng độ |

### Thiết bị LAN, Switch, Ethernet, WLAN, VLAN và FTTx

- **So sánh thiết bị mạng**:
  - **Repeater / Hub** (tầng 1): lặp tín hiệu tới mọi cổng, dùng chung **1 miền đụng độ** và 1 miền quảng bá. Quy tắc mở rộng: tối đa `4` repeater trên một đoạn mạng.
  - **Bridge / Switch** (tầng 2): chuyển mạch *store-and-forward* dựa trên **bảng MAC tự học**, **chia nhỏ miền đụng độ** (mỗi cổng là một collision domain), nhưng vẫn chung miền quảng bá.
  - **Router** (tầng 3): định tuyến và chuyển tiếp theo **địa chỉ IP**, tách rời hoàn toàn các miền quảng bá (kết nối các LAN hoặc các VLAN).
- **Cơ chế Switch**:
  1. **Tự học**: ghi `(MAC nguồn, cổng vào, TTL)` vào bảng MAC khi nhận frame (cập nhật nếu đổi cổng).
  2. **Chuyển tiếp**: tra `MAC đích` — nếu có cổng ra khác cổng vào thì gửi đích danh; nếu cổng ra trùng cổng vào thì hủy; nếu chưa biết hoặc là `FF:FF:FF:FF:FF:FF` thì **quảng bá (*flood*)** ra mọi cổng trừ cổng vào.
- **Ethernet (IEEE 802.3)**: cấu trúc frame gồm `Preamble (7B)` + `SFD (1B: 10101011)` + `MAC đích (6B)` + `MAC nguồn (6B)` + `EtherType (2B)` + `Data` + `FCS (4B, mã CRC)`. Các tốc độ phổ biến: Ethernet `10 Mbps`, Fast Ethernet `100 Mbps` (`100BASE-TX/FX`), Gigabit Ethernet `1 Gbps` (`1000BASE-T` dùng cáp xoắn đôi).
- **WLAN (IEEE 802.11)**: gồm trạm `STA` kết nối qua `Access Point (AP)` tạo thành `BSS`, nhiều BSS nối qua `Distribution System` thành `ESS`; dùng PCF (tập trung) hoặc DCF (phân tán với **CSMA/CA**).
- **VLAN (IEEE 802.1Q)**: gom nhóm logic các miền quảng bá (*port-based*, *MAC-based*, *protocol-based*) không phụ thuộc vị trí vật lý. Chuẩn **802.1Q** thêm thẻ VLAN (`TPID`, `VID`...) vào frame Ethernet; **Access link** nối host (1 VLAN, gỡ tag khi chuyển ra host), **Trunk link** nối switch–switch/router (mang nhiều VLAN).
- **Mạng truy nhập quang (FTTx)**: `FTTCab` → `FTTC/FTTB` → `FTTH` (cáp quang tới `ONU`/`NIU`). **AON** (chủ động, Remote Node dùng điện, tới `100 km`) vs **PON** (thụ động, Splitter không dùng điện, tới `20 km`; downstream broadcast, upstream TDM/WDM — gồm `EPON`, `GPON`, `WPON`).

### Ví dụ: tính mã vòng CRC

Cho frame dữ liệu `F = 1101011011` và đa thức sinh `G(x) = x^4 + x + 1` (bậc `k = 4` → `P = 10011`):

1. Thêm `4` bit `0` vào cuối `F` được `F_k = 11010110110000`.
2. Chia modulo-2 (phép XOR không nhớ) `11010110110000` cho `10011` thu được số dư 4 bit `R = 1110`.
3. Chuỗi bit gửi đi là `FR = 11010110111110`. Bên nhận chia `FR` cho `10011`; nếu dư `0000` thì không phát hiện lỗi.

### Lưu ý khi thi

- Phân biệt **tầng 1 (Hub)** vs **tầng 2 (Switch)** vs **tầng 3 (Router)**: Switch tự học MAC nguồn, chỉ quảng bá khi chưa biết MAC đích hoặc gặp `FF:FF:FF:FF:FF:FF`, và **chia nhỏ miền đụng độ** chứ không chia miền quảng bá.
- Khi gói đi từ host A qua router R sang host B ở LAN khác: **IP nguồn/đích giữ nguyên** (nếu không NAT), còn **MAC nguồn/đích đổi mới trên mỗi chặng** (chặng 1: MAC A → MAC cổng vào R; chặng 2: MAC cổng ra R → MAC B).
- Nhớ cặp đôi: **Ethernet có dây (802.3)** dùng **CSMA/CD**; **Wi-Fi không dây (802.11)** dùng **CSMA/CA**; **Pure Aloha** `18,4%` vs **Slotted Aloha** `36,8%`.
- Tên chuẩn Ethernet `RBASECable`: `100BASE-TX` là **Fast Ethernet** (`100 Mbps`, cáp xoắn đôi); `1000BASE-T` là **Gigabit Ethernet** qua cáp xoắn đôi (UTP); `10BASE2/5` dùng cáp đồng trục.
- Trong **CRC**, luôn thêm đúng `k` bit `0` (với `k` là bậc cao nhất của `G(x)`) và dùng phép **XOR** (không phải phép trừ có mượn thông thường).
