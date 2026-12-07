## Bài 2. Cú pháp Java cơ bản và giới thiệu UML

Bài 2 nhắc lại quy tắc cú pháp nền tảng của Java và giới thiệu UML để phân tích, thiết kế trước khi lập trình.

### Từ khóa và định danh

- Không được dùng **từ khóa** làm định danh (tên biến, lớp, phương thức). Định danh phân biệt hoa/thường, không bắt đầu bằng chữ số.
- **Literal** đặc biệt: `null`, `true`, `false`.
- **Từ khóa** thường gặp: `abstract`, `class`, `extends`, `final`, `implements`, `interface`, `new`, `package`, `private`, `protected`, `public`, `static`, `super`, `this`, `throw`, `throws`, `try`, `catch`, `finally`, `void`...
- **Từ dành riêng** nhưng chưa dùng: `const`, `goto`.

### Biến, câu lệnh và phạm vi

- Phạm vi của biến được xác định bởi cặp ngoặc nhọn `{ }` bao quanh nơi khai báo; ra khỏi khối thì biến không còn dùng được.
- Chương trình kết hợp cấu trúc điều khiển (`if`, `switch`, `for`, `while`, `do-while`) với cấu trúc dữ liệu kiểu mảng.

### Hai nhóm kiểu dữ liệu

| Nhóm | Gồm | Đặc điểm |
|---|---|---|
| Nguyên thủy (primitive) | số nguyên (`byte`, `short`, `int`, `long`), số thực (`float`, `double`), `char`, `boolean` | Kích thước cố định, như nhau trên mọi nền tảng; giá trị nằm ngay trong biến |
| Tham chiếu (reference) | mảng, đối tượng (`String`, lớp tự viết...) | Biến chứa địa chỉ tới đối tượng; mặc định là `null` |

### Thứ tự ưu tiên toán tử (từ cao xuống thấp)

1. `[]`, `.`, `()`
2. `x++`, `x--`
3. một ngôi: `++x`, `--x`, `+x`, `-x`, `~`, `!`
4. `new`, ép kiểu `(type)x`
5. `*`, `/`, `%`
6. `+`, `-`
7. dịch bit `<<`, `>>`, `>>>`
8. so sánh `<`, `>`, `<=`, `>=`, `instanceof`
9. `==`, `!=`
10. `&`, rồi `^`, rồi `|`
11. `&&`, rồi `||`
12. điều kiện `?:`, rồi các phép gán `=`, `+=`...

### Ví dụ: lớp, mảng và danh sách tham số biến đổi

```java
class SinhVien {
    String ten;
    int[] diem;
    SinhVien(String ten, int... diem) { this.ten = ten; this.diem = diem; }
    double trungBinh() {
        int tong = 0;
        for (int d : diem) tong += d;
        return diem.length == 0 ? 0 : (double) tong / diem.length;
    }
}
public class Main {
    public static void main(String[] args) {
        SinhVien sv = new SinhVien("Bình", 8, 9, 7);
        System.out.println(sv.ten + ": " + sv.trungBinh());   // Bình: 8.0
    }
}
```

Lớp `SinhVien` tương ứng một ô lớp UML: tên lớp, thuộc tính và phương thức.

### Giới thiệu UML (Unified Modeling Language)

Phân tích và thiết kế bằng UML giúp chuyển yêu cầu thành bản thiết kế rõ ràng, tránh viết đi viết lại mã nguồn và thiếu kiến trúc.

- **Định nghĩa**: UML là ngôn ngữ mô hình hóa hợp nhất, mô tả hệ thống một cách trực quan và thống nhất.
- **Kỹ nghệ xuôi**: từ UML sinh mã nguồn (Java, C++), bảng cơ sở dữ liệu. **Kỹ nghệ ngược**: dựng mô hình từ mã nguồn có sẵn.
- **Các biểu đồ cơ bản**:
  - **Use case**: chức năng hệ thống theo tác nhân và use case.
  - **Hoạt động (activity)**: chuỗi hoạt động hoặc luồng điều khiển có thứ tự trong một use case.
  - **Lớp (class)**: phổ biến nhất, mô tả cấu trúc tĩnh gồm các lớp và quan hệ giữa chúng.
  - **Khác**: giao tiếp/cộng tác, trạng thái (state), thời gian (timing).

### Lưu ý khi thi

- Câu về ưu tiên toán tử: `*` `/` `%` trước `+` `-`; `&&` ưu tiên hơn `||`; phép gán thấp nhất. Khi không chắc, thêm dấu ngoặc.
- `int / int` cho kết quả nguyên: `7 / 2` là `3`; muốn `3.5` phải ép kiểu một vế như `(double) 7 / 2`.
- Biến cục bộ **không** có giá trị mặc định (phải gán trước khi dùng); thuộc tính của đối tượng thì có (`0`, `false`, `null`).
- Biến khai báo trong khối `{ }` không dùng được bên ngoài khối đó.
