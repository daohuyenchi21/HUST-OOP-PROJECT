## Bài 3. Trừu tượng hóa, xây dựng lớp và đóng gói

Bài 3 cụ thể hóa hai nguyên lý đầu của OOP, trừu tượng hóa và đóng gói, thành lớp, gói (package) và cơ chế che giấu dữ liệu trong Java.

### Trừu tượng hóa, lớp và gói

- **Trừu tượng hóa**: phụ thuộc góc nhìn của người phân tích, chỉ trích ra những thuộc tính và hành vi cần thiết để tạo thành **lớp**.
- **Package (gói)**: gom các lớp liên quan vào một không gian tên (ví dụ có sẵn: `java.lang`, `javax.swing`, `java.io`).
- Tên gói tự đặt phân cách bằng dấu `.`, quy ước viết chữ thường. Câu lệnh `package` nằm ở dòng đầu tiên của file nguồn và chỉ được có **một** câu như vậy.

### Đóng gói và che giấu dữ liệu

- **Đóng gói**: dữ liệu (thuộc tính) và hành vi (phương thức) nằm trong một lớp. Đối tượng như một **hộp đen**: bên ngoài chỉ thấy dịch vụ nó cung cấp, không thấy cách làm bên trong.
- **Hai khung nhìn** của đối tượng: bên **trong** (chi tiết thuộc tính, phương thức) và bên **ngoài** (các dịch vụ cung cấp, cách tương tác với hệ thống).
- **Che giấu dữ liệu**: khai báo thuộc tính `private`; bên ngoài truy cập gián tiếp qua phương thức `public`:
  - **Accessor** (`getter`): đọc giá trị.
  - **Mutator** (`setter`): thay đổi giá trị và kiểm soát tính hợp lệ của dữ liệu đầu vào.

### Phạm vi truy cập

| Phạm vi truy cập | `public` | `protected` | Mặc định (không ghi) | `private` |
| :--- | :---: | :---: | :---: | :---: |
| Cùng lớp | Có | Có | Có | Có |
| Cùng gói | Có | Có | Có | Không |
| Lớp con khác gói | Có | Có | Không | Không |
| Khác gói, không quan hệ | Có | Không | Không | Không |

`protected` chủ yếu phục vụ kế thừa (xem bài 6 và bài 7).

### Biểu diễn trong UML

- **Lớp**: hình chữ nhật 3 phần: tên lớp, thuộc tính, phương thức. Dấu `+` là `public`, `-` là `private`, `#` là `protected`.
- **Đối tượng**: viết `tên_đối_tượng : tên_lớp` kèm giá trị cụ thể của các thuộc tính.
- **Gói**: nhóm các lớp cùng không gian tên.

### Ví dụ: đóng gói tài khoản

```java
class TaiKhoan {
    private long soDu;
    TaiKhoan(long banDau) { soDu = banDau; }
    void nap(long tien) {
        if (tien <= 0) throw new IllegalArgumentException("Tiền phải dương");
        soDu += tien;
    }
    long xemSoDu() { return soDu; }
}
public class Main {
    public static void main(String[] args) {
        TaiKhoan tk = new TaiKhoan(500_000);
        tk.nap(100_000);
        System.out.println(tk.xemSoDu());   // 600000
    }
}
```

Số dư được giữ kín; phương thức nạp tiền kiểm tra dữ liệu trước khi cập nhật. Gán trực tiếp `tk.soDu = ...` từ lớp khác sẽ lỗi biên dịch.

### Lưu ý khi thi

- Đóng gói là **thuộc tính private + phương thức public kiểm soát truy cập**. Chỉ thêm getter/setter mà không kiểm tra gì thì đóng gói còn yếu.
- Lỗi hay gặp: truy cập thuộc tính `private` từ lớp khác (kể cả lớp con) gây lỗi biên dịch.
- Mặc định (không ghi chỉ định) nghĩa là **cùng gói** mới truy cập được, khác với `public`.
