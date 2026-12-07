## Bài 6. Kết tập và kế thừa

Bài 6 trình bày hai cơ chế tái sử dụng mã nguồn quan trọng nhất của OOP, **kết tập** (aggregation) và **kế thừa** (inheritance), cùng thứ tự khởi tạo đối tượng.

### Kết tập (aggregation)

- **Bản chất**: quan hệ toàn thể – bộ phận (`has-a`): một lớp chứa đối tượng của lớp khác làm thuộc tính. Ví dụ `TuGiac` gồm 4 `Diem`, `PhongBan` chứa mảng `NhanVien`.
- **Thứ tự khởi tạo**: các đối tượng thành phần được khởi tạo **trước** (constructor của lớp thành phần chạy trước), rồi mới xong constructor của lớp chứa.

### Kế thừa (inheritance)

- **Định nghĩa**: tạo **lớp con** (subclass, lớp dẫn xuất) từ **lớp cha** (superclass, lớp cơ sở) theo quan hệ `is-a-kind-of`. Ví dụ `HinhVuong` là một loại `TuGiac`.
- Hai cơ chế chi tiết hóa ở lớp con:
  - **Extension**: thêm thuộc tính hoặc hành vi mới.
  - **Redefinition / method overriding**: sửa lại hành vi kế thừa từ lớp cha.
- **Cú pháp**: `<Lớp con> extends <Lớp cha>`. Lớp cha khai báo `final` thì không thể có lớp dẫn xuất.
- Java chỉ cho **một** lớp cha trực tiếp (đơn kế thừa). Mọi lớp đều dẫn xuất từ `Object`.

### Thứ tự khởi tạo trong kế thừa

- Lớp cha luôn được khởi tạo **trước** lớp con; câu lệnh đầu tiên trong constructor lớp con luôn là lời gọi constructor lớp cha.
- Hai cách gọi:
  - **Ngầm định**: tự gọi constructor mặc định (không tham số) của lớp cha nếu có.
  - **Tường minh**: `super(danh_sách_tham_số);` ở dòng đầu constructor lớp con. **Bắt buộc** khi lớp cha có constructor có tham số mà không có constructor mặc định.

### Ví dụ: kế thừa và thứ tự khởi tạo

```java
class Hinh { Hinh() { System.out.println("Khởi tạo Hinh"); } }
class HinhTron extends Hinh {
    private final double banKinh;
    HinhTron(double r) { super(); banKinh = r; }
    double dienTich() { return Math.PI * banKinh * banKinh; }
}
public class Main {
    public static void main(String[] args) {
        HinhTron h = new HinhTron(2);      // in "Khởi tạo Hinh" trước
        System.out.println(h.dienTich());  // 12.566...
    }
}
```

`HinhTron` là một loại `Hinh`; constructor lớp cha chạy trước lớp con.

### Chọn kết tập hay kế thừa

| | Kết tập | Kế thừa |
|---|---|---|
| Quan hệ | `has-a` (có một) | `is-a` (là một loại) |
| Ví dụ | `Xe` có `DongCo` | `Oto` là một `Xe` |
| Mức ràng buộc | Lỏng, dễ thay thành phần | Chặt, lớp con phụ thuộc lớp cha |

### Lưu ý khi thi

- Cho ví dụ có `new LopCon()` in nhiều dòng: thứ tự là **constructor lớp cha trước, lớp con sau**; với kết tập, các thành phần xây xong trước lớp chứa.
- Lớp cha chỉ có constructor có tham số mà lớp con không gọi `super(...)` thì **lỗi biên dịch**.
- Không viết `super(...)` ở giữa constructor; nó phải là câu lệnh đầu tiên (và không dùng chung với `this(...)` trong cùng một constructor).
