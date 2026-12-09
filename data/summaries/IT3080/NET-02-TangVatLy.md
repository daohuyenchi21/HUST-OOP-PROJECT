## Chương 2. Tầng vật lý

Tầng vật lý đảm nhận truyền và nhận dòng bit nhị phân dưới dạng tín hiệu điện, ánh sáng hoặc sóng điện từ trên đường truyền vật lý, gồm phương tiện truyền dẫn, chế độ truyền, mã hóa đường truyền (line coding) và điều chế tín hiệu.

### Đường truyền vật lý và chế độ truyền

- **Đường truyền hữu tuyến**:
  - **Cáp xoắn đôi**: gồm **UTP** (*Unshielded Twisted Pair*, không bọc kim, rẻ, phổ biến nhất) và **STP** (*Shielded Twisted Pair*, có bọc kim chống nhiễu tốt hơn); khoảng cách giới hạn khoảng `100 m` khi triển khai Ethernet.
  - **Cáp đồng trục**: lõi đồng – lớp điện môi – lưới kim loại – vỏ cách điện; `75 Ω` (RG-59, truyền hình cáp) và `50 Ω` (RG-58/RG-11, Thin/Thick Ethernet, khoảng cách ~`500 m`).
  - **Cáp quang**: cấu tạo `Core` (lõi thủy tinh/plastic) – `Cladding` (lớp phản xạ ánh sáng vào lõi) – `Jacket` (vỏ bọc). Suy hao rất thấp, cách ly điện từ tốt, khoảng cách lặp lớn (`> 10 km`), dùng làm xương sống mạng.
    - *Multimode stepped-index*: nhiều tia theo nhiều đường, xung dễ méo dạng.
    - *Multimode graded-index*: chiết suất giảm dần từ lõi ra ngoài, các tia hội tụ hơn, ít méo hơn.
    - *Single-mode*: tia truyền gần như song song trục, ít méo dạng nhất, đi xa nhất.
- **Đường truyền không dây**: sóng **radio** (`3 Hz – 300 GHz`: Wi-Fi, Bluetooth), **vi ba** (*microwave*: mặt đất, vệ tinh), **hồng ngoại** (tầm ngắn, không xuyên tường), *Free Space Optics*. Đặc tính *broadcast*, bán song công, chịu phản xạ, nhiễu và tán xạ.
- **Chế độ & hình thức truyền**:
  - **Đơn công (*Simplex*)**: chỉ truyền 1 chiều cố định.
  - **Bán song công (*Half-duplex*)**: truyền cả 2 chiều nhưng tại một thời điểm chỉ theo 1 chiều.
  - **Song công (*Full-duplex*)**: truyền đồng thời cả 2 chiều tại cùng thời điểm.
  - **Nối tiếp** (1 bit/lần trên 1 dây) vs **Song song** (nhiều bit cùng lúc trên nhiều dây).
- **Giao diện DTE–DCE**: định nghĩa trên 4 khía cạnh *Cơ – Điện – Chức năng – Thủ tục* (ví dụ chuẩn cổng nối tiếp **EIA-232-E / RS-232**, khoảng cách `< 15 m`).

### Tốc độ dữ liệu và Mã hóa đường truyền (Line Coding)

- **Tốc độ dữ liệu (`bps`)**: số bit dữ liệu truyền mỗi giây. **Tốc độ tín hiệu / điều chế (`baud`)**: số đơn vị tín hiệu (xung chữ nhật hoặc xung hình sin) truyền mỗi giây.
- **Hai tiêu chí đánh giá mã đường truyền**:
  1. **Đồng bộ đồng hồ**: tín hiệu có chuyển mức thường xuyên giúp bên nhận giữ đồng bộ thời gian của từng bit.
  2. **Thành phần một chiều (DC)**: cần triệt tiêu (giá trị trung bình điện áp bằng `0`) để bên nhận không xác định sai mức chuẩn.

| Phương pháp mã hóa | Quy tắc biểu diễn bit | Đồng bộ & Thành phần DC |
|---|---|---|
| **NRZ-L** | `0` và `1` ứng hai mức điện áp cố định; không đổi mức trong suốt bit | Kém đồng bộ khi nhiều `0`/`1` liên tiếp; có thành phần DC; `1 baud = 1 bps` |
| **NRZ-I** | Vi sai: `0` không chuyển mức, `1` chuyển mức ở đầu bit | Kém đồng bộ khi chuỗi `0` dài; ít phụ thuộc cực tín hiệu |
| **Bipolar AMI** | 3 mức: `0` = không tín hiệu; `1` = có tín hiệu và **đảo cực** giữa các bit `1` liên tiếp | Triệt tiêu DC (`= 0`), phát hiện được lỗi đơn; mất đồng bộ khi nhiều `0` liên tiếp |
| **Pseudoternary** | Ngược AMI: `1` = không tín hiệu; `0` = có tín hiệu và đảo cực luân phiên | Triệt tiêu DC (`= 0`); mất đồng bộ khi nhiều `1` liên tiếp |
| **Manchester** | Luôn chuyển mức ở **giữa bit** (`0`: cao→thấp / sườn âm; `1`: thấp→cao / sườn dương) | **Tự đồng bộ tốt**, không có thành phần DC; dùng trong Ethernet; `2 baud = 1 bps` |
| **Manchester vi sai** | Luôn chuyển mức ở giữa bit (chỉ để đồng bộ); đầu bit `0` có chuyển mức, `1` không | Tự đồng bộ tốt, chống nhiễu vi sai tốt; `2 baud = 1 bps` |

### Điều chế số sang tín hiệu liên tục

Dùng khi truyền dữ liệu số qua kênh liên tục (ví dụ đường điện thoại `300 Hz – 3400 Hz`, sóng vô tuyến, cáp quang) bằng sóng mang `A cos(2πft + φ)`:

- **ASK** (*Amplitude Shift Keying* — khóa dịch biên độ): thay đổi biên độ sóng mang; dễ nhiễu. Biến thể dùng trong cáp quang là **OOK (*On-Off Keying*)**: bit `1` bật xung sáng (NRZ hoặc RZ), bit `0` tắt.
- **FSK** (*Frequency Shift Keying* — khóa dịch tần số): dùng 2 tần số khác nhau cho `0` và `1`; tỷ lệ lỗi thấp hơn ASK.
- **PSK** (*Phase Shift Keying* — khóa dịch pha): dùng độ lệch pha (hoặc chuyển pha vi sai); tận dụng dải thông hiệu quả hơn khi mã hóa nhiều bit trên một ký hiệu.
- **QAM** (*Quadrature Amplitude Modulation*): kết hợp thay đổi cả **biên độ và pha**, biểu diễn bằng bản đồ chòm sao (*constellation*), truyền nhiều bit trong 1 baud.

### Ví dụ: tính tốc độ điều chế (baud) và mã hóa chuỗi bit

- Cho chuỗi bit `0 1 1 0`:
  - **NRZ-L** (quy ước `1 = +V`, `0 = -V`): `-V | +V | +V | -V`.
  - **Bipolar AMI**: `0 | +V | -V | 0` (hai bit `1` liên tiếp đảo cực `+V` rồi `-V`).
  - **Manchester**: `(+V→-V) | (-V→+V) | (-V→+V) | (+V→-V)` — mỗi bit có 2 nửa xung → nếu tốc độ dữ liệu là `10 Mbps` thì tốc độ tín hiệu là `20 Mbaud`.
- Nếu điều chế pha/biên độ gộp `4 bit` vào một ký hiệu (`16-QAM` hoặc `16-PSK`) ở tốc độ dữ liệu `9600 bps`, tốc độ điều chế là `9600 ÷ 4 = 2400 baud`.

### Lưu ý khi thi

- Lý do **Manchester** được dùng rộng rãi trong LAN là nhờ **luôn có chuyển mức ở giữa mỗi chu kỳ bit**, giúp bên nhận **tự đồng bộ đồng hồ** và triệt tiêu thành phần một chiều.
- Đổi trả tốc độ bit (`bps`) ↔ tốc độ tín hiệu (`baud`): với NRZ là `1:1`; với **Manchester** cần **2 đơn vị tín hiệu cho 1 bit** nên `baud = 2 × bps`; với điều chế `M` mức (`log2(M)` bit/ký hiệu) thì `baud = bps ÷ log2(M)`.
- Phân biệt các loại cáp quang: **Single-mode** có độ méo xung thấp nhất và truyền xa nhất; **UTP** không có lớp bọc kim chống nhiễu còn **STP** có bọc kim.
- Trong **Bipolar AMI**, khi nhận thấy hai bit `1` liên tiếp có **cùng cực tính** (không đảo cực), bộ thu phát hiện được ngay đã có lỗi truyền (hoặc vi phạm quy tắc mã).
