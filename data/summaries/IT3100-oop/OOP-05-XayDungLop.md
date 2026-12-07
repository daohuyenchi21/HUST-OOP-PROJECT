## Bài 5. Các kỹ thuật xây dựng lớp và sử dụng đối tượng

Bài 5 mở rộng kỹ thuật thiết kế lớp: nạp chồng, thành viên tĩnh và hằng, cách truyền tham số và các gói tiện ích chuẩn.

### Chữ ký và nạp chồng phương thức (overloading)

- **Chữ ký (signature)** của phương thức gồm **tên**, **số lượng** và **kiểu** của các tham số. Kiểu trả về **không** thuộc chữ ký.
- **Nạp chồng**: nhiều phương thức **cùng tên, khác chữ ký** trong một lớp, ví dụ `myMethod(int a, long b)` và `myMethod(long a, int b)`. Tránh các lời gọi nhập nhằng vì sẽ gây lỗi biên dịch.
- **Nạp chồng constructor**: cho phép khởi tạo đối tượng theo nhiều cách tùy tham số truyền vào. Trong constructor có thể dùng `this(...)` ở dòng đầu để gọi constructor khác của cùng lớp.

### Thành viên `static` và thành viên hằng `final`

- **`static` (thành viên lớp)**: thuộc về lớp, **dùng chung** cho mọi đối tượng. Đổi giá trị biến `static` qua một đối tượng thì mọi đối tượng khác cũng thấy.
- Phương thức `static` **chỉ** truy cập được thuộc tính `static` và gọi được phương thức `static` của lớp; trong nó không có `this`.
- **`final`**: thuộc tính không đổi giá trị sau khi gán, phương thức không bị ghi đè, lớp không bị kế thừa. Hằng số dùng chung của lớp thường khai báo `static final`.

### Truyền tham số

- Java **luôn truyền theo giá trị**. Với đối tượng, giá trị được truyền là **bản sao của tham chiếu**: phương thức và nơi gọi cùng trỏ tới một đối tượng, nên thay đổi trạng thái qua tham số (như `std.setYear(2000)`) tác động lên đối tượng gốc.
- Gán lại tham số sang đối tượng khác (`std = new Student()`) chỉ đổi tham chiếu cục bộ, không ảnh hưởng nơi gọi.
- **Danh sách tham số biến đổi** (`varargs`): cú pháp `int... arr`; nhận một mảng hoặc một loạt tham số rời. Phải là tham số cuối cùng.

### Các gói thư viện cơ bản

| Gói | Nội dung |
|---|---|
| `java.lang` | Import ngầm định: `Object`, `String`, `Math`, các lớp bao (`Integer`...) |
| `java.util` | Framework tập hợp, sự kiện, ngày giờ |
| `java.io` | Vào/ra luồng dữ liệu, file |
| `javax.swing` | Giao diện đồ họa Swing, ví dụ `JOptionPane` |

### Ví dụ: nạp chồng, hằng và varargs

```java
class TienIch {
    static final double VAT = 0.1;
    static int cong(int a, int b) { return a + b; }
    static double cong(double a, double b) { return a + b; }
    static int tong(int... ds) {
        int kq = 0;
        for (int n : ds) kq += n;
        return kq;
    }
}
public class Main {
    public static void main(String[] args) {
        System.out.println(TienIch.cong(2, 3));        // 5
        System.out.println(TienIch.cong(2.5, 3.1));    // 5.6
        System.out.println(TienIch.tong(1, 2, 3));     // 6
    }
}
```

Hai phương thức `cong` khác kiểu tham số; `VAT` là hằng dùng chung của lớp.

### Lưu ý khi thi

- Hai phương thức chỉ khác **kiểu trả về** thì **không** phải nạp chồng, mà là lỗi biên dịch.
- Phương thức `static` không gọi trực tiếp được phương thức hoặc thuộc tính thường (non-static) của lớp.
- Câu hỏi truyền tham số: nhớ phân biệt "đổi **nội dung** đối tượng" (thấy ở nơi gọi) với "gán lại **tham chiếu**" (không thấy).
- Kiểu nguyên thủy truyền vào phương thức chỉ là bản sao giá trị; sửa trong phương thức không đổi biến gốc.
