## Bài 7. Một số kỹ thuật trong kế thừa

Bài 7 đi sâu vào ghi đè phương thức, từ khóa `super`, lớp trừu tượng và giao diện (interface) để giải quyết bài toán đa kế thừa trong Java.

### Ghi đè phương thức (overriding) và `super`

- **Ghi đè**: phương thức ở lớp con thay thế hoặc làm rõ phương thức cùng tên ở lớp cha. Ba điều kiện bắt buộc:
  1. Danh sách tham số **giống hệt** lớp cha.
  2. **Cùng kiểu trả về** với lớp cha (từ Java 5 cho phép kiểu con của kiểu trả về gốc, gọi là kiểu trả về hiệp biến).
  3. Chỉ định truy cập **không chặt hơn** lớp cha. Ví dụ ghi đè `protected` chỉ được dùng `protected` hoặc `public`, không được `private`.
- Nên gắn `@Override` để trình biên dịch kiểm tra giúp.
- **`this` và `super`**: dùng trong phương thức non-static và constructor. `this` tìm trong lớp hiện tại, `super` tìm trong lớp cha trực tiếp (`super(...)` gọi constructor cha, `super.tenPhuongThuc(...)` gọi phương thức cha).

### Lớp trừu tượng (abstract class)

- Khai báo bằng `abstract class`; **không thể tạo đối tượng** trực tiếp. Đóng vai trò khung chung ở mức khái niệm cho nhóm lớp con cụ thể.
- Thường có ít nhất một **phương thức trừu tượng** (`abstract`, chỉ khai báo, không có thân). Lớp con cụ thể **phải** cài đặt đủ các phương thức này, nếu không nó cũng phải là `abstract`.
- Vẫn có thể chứa phương thức thường, `protected`, `static`, thuộc tính `final` và không `final`, constructor.
- Trong UML, tên lớp trừu tượng và phương thức trừu tượng viết bằng *chữ nghiêng*.

### Đơn kế thừa, đa kế thừa và interface

- C++ cho phép **đa kế thừa**, dễ xung đột tên (bài toán *diamond*: hai lớp cha cùng có một phương thức). Java chỉ cho **đơn kế thừa** giữa các lớp, rồi dùng **interface** để đạt hiệu quả của đa kế thừa.
- **Interface** định nghĩa các phương thức mà lớp thực thi (`implements`) phải cài đặt. Hỗ trợ cả phương thức `default` và `static`. Một lớp có thể `implements` nhiều interface; một interface có thể `extends` nhiều interface.
- Nhược điểm: không tái sử dụng mã tự nhiên như kế thừa lớp, vì chủ yếu chỉ khai báo hợp đồng.

| | Lớp trừu tượng | Interface |
|---|---|---|
| Từ khóa | `abstract class`, `extends` | `interface`, `implements` |
| Số lượng kế thừa | Chỉ một lớp cha | Nhiều interface |
| Thuộc tính thường | Có | Không (chỉ hằng `static final`) |
| Dùng khi | Chia sẻ mã và trạng thái giữa lớp con | Quy định khả năng/hợp đồng chung |

### Ví dụ: lớp trừu tượng và interface

```java
abstract class DongVat { abstract String keu(); }
interface BietBoi { void boi(); }
class Vit extends DongVat implements BietBoi {
    @Override String keu() { return "Quạc quạc"; }
    @Override public void boi() { System.out.println("Vịt đang bơi"); }
}
public class Main {
    public static void main(String[] args) {
        Vit vit = new Vit();
        System.out.println(vit.keu());   // Quạc quạc
        vit.boi();                       // Vịt đang bơi
    }
}
```

Lớp con cài đặt phương thức trừu tượng và thực hiện hợp đồng của interface. Phương thức interface mặc định là `public`, nên khi cài đặt phải ghi `public`.

### Lưu ý khi thi

- `new DongVat()` với `DongVat` trừu tượng là **lỗi biên dịch**; nhưng `DongVat d = new Vit();` hợp lệ.
- Ghi đè (cùng chữ ký, ở lớp con) khác nạp chồng (cùng tên, khác tham số, thường trong cùng lớp).
- Phương thức `static`, `private` và `final` **không** ghi đè được.
- Thu hẹp quyền truy cập khi ghi đè (ví dụ `public` thành `protected`) là lỗi biên dịch.
