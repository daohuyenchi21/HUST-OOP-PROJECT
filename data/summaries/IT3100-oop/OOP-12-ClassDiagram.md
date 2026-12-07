## Bài 12. Phân tích thiết kế hướng đối tượng và biểu đồ lớp

Bài 12 tổng kết quy trình phân tích, thiết kế hệ thống trước khi lập trình và hệ thống hóa các quan hệ trong biểu đồ lớp UML.

### Phân tích thiết kế hướng đối tượng (OOAD)

- **Mục đích**: chuyển yêu cầu bài toán thành bản thiết kế rõ ràng trước khi lập trình, giúp các thành viên hợp tác và tích hợp module hiệu quả.
- **Hai giai đoạn**:
  - **OOA** (phân tích): tạo mô hình khái niệm theo yêu cầu khách hàng.
  - **OOD** (thiết kế): bổ sung chi tiết (thuộc tính, phương thức, quan hệ giữa các lớp) theo công nghệ cụ thể; cho ra biểu đồ tĩnh và biểu đồ động.
- **Nguyên lý thiết kế**: tuân thủ thiết kế đã lập và áp dụng **Occam's Razor**: lớp đơn giản nhất là lớp tốt nhất, hãy bắt đầu từ cái đơn giản.

### Biểu đồ lớp và thẻ CRC

- **Biểu đồ lớp** (class diagram): khung nhìn tĩnh, chỉ ra các lớp và quan hệ giữa chúng trong thiết kế logic.
- **Thẻ CRC** (Class – Responsibility – Collaboration): kỹ thuật tìm thành viên và quan hệ bằng cách ghi ba thông tin: **tên lớp**, **trách nhiệm** (hàm thành phần) và **các lớp cộng tác**.

### Năm mối quan hệ giữa các lớp

| Quan hệ | Ý nghĩa | Ví dụ |
|---|---|---|
| **Association** (liên kết, `use-a`) | Liên hệ ngữ nghĩa/cấu trúc giữa các thể hiện của hai lớp (có tên, hướng, vai trò) | `GiaoVien` dạy `LopHoc` |
| **Aggregation** (kết tập, `has-a`) | Toàn thể – bộ phận; bộ phận có thể **tồn tại độc lập** | `Car` và `Door`, `Department` và `Professor` |
| **Composition** (hợp thành) | Kết tập với **sở hữu mạnh, vòng đời trùng khớp**; hủy toàn thể thì bộ phận mất theo | `University` và `Department`, `Folder` và `File`, `House` và `Room` |
| **Inheritance / Generalization** (kế thừa, tổng quát hóa) | Lớp con chia sẻ cấu trúc và hành vi của lớp cha (`is-a`) | `HinhVuong` kế thừa `TuGiac` |
| **Dependency** (phụ thuộc) | Quan hệ client – supplier: dùng qua biến cục bộ, tham số phương thức, tham chiếu toàn cục hoặc trường dữ liệu | `HoaDon` dùng `PhuongThucThanhToan` làm tham số |

Ký hiệu thường dùng: liên kết là đường thẳng; kết tập có hình thoi **rỗng** ở phía toàn thể; hợp thành có hình thoi **đặc**; kế thừa là mũi tên tam giác rỗng về lớp cha; phụ thuộc là mũi tên đứt nét.

### Bội số quan hệ (multiplicity)

Cho biết liên kết là bắt buộc hay tùy chọn và số thể hiện tối thiểu – tối đa của một lớp ứng với một thể hiện của lớp kia.

| Ký hiệu | Nghĩa |
|---|---|
| `1` | Chính xác 1 |
| `0..*` hoặc `*` | 0 hoặc nhiều |
| `1..*` | 1 hoặc nhiều |
| `0..1` | 0 hoặc 1 |
| `2..4` | Từ 2 đến 4 |

### Ví dụ: một lớp học có nhiều sinh viên

```java
import java.util.ArrayList;
import java.util.List;
class SinhVien { final String ma; SinhVien(String ma) { this.ma = ma; } }
class LopHoc {
    private final List<SinhVien> ds = new ArrayList<>();
    void them(SinhVien sv) { ds.add(sv); }
    int siSo() { return ds.size(); }
}
public class Main {
    public static void main(String[] args) {
        LopHoc lop = new LopHoc();
        lop.them(new SinhVien("2026001"));
        lop.them(new SinhVien("2026002"));
        System.out.println("Sĩ số: " + lop.siSo());   // Sĩ số: 2
    }
}
```

Một lớp học liên kết với nhiều sinh viên (`0..*`). Khi thiết kế, cần xác định đây chỉ là liên kết/kết tập hay có quyền sở hữu vòng đời (hợp thành). Ở đây sinh viên vẫn tồn tại khi lớp bị hủy, nên là kết tập.

### Lưu ý khi thi

- Phân biệt kết tập và hợp thành bằng câu hỏi: **bộ phận còn tồn tại khi toàn thể bị hủy không?** Còn là kết tập, mất theo là hợp thành.
- Đọc bội số theo từng đầu: `Lớp 1 ... 0..* SinhVien` nghĩa là một lớp có từ 0 đến nhiều sinh viên.
- Nhận dạng quan hệ từ mã nguồn: thuộc tính kiểu lớp khác (liên kết/kết tập/hợp thành), `extends`/`implements` (kế thừa/thực thi), chỉ dùng làm tham số hoặc biến cục bộ (phụ thuộc).
