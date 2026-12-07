## Bài 4. Khởi tạo và sử dụng đối tượng

Bài 4 theo dõi vòng đời của đối tượng: khai báo, cấp phát bộ nhớ trên Stack/Heap, so sánh, cho đến khi bị hủy.

### Phương thức khởi tạo (constructor) và khởi tạo đối tượng

- Đối tượng được thao tác qua **tham chiếu** (giống con trỏ). Biến tham chiếu chưa khởi tạo có giá trị `null`; gọi phương thức qua `null` gây `NullPointerException`.
- Từ khóa `new` cấp phát đối tượng mới và **tự động gọi constructor** tương ứng.
- Constructor trùng tên lớp, không có kiểu trả về (kể cả `void`). Nếu lớp không viết constructor nào thì Java cấp sẵn constructor mặc định không tham số; hễ đã viết một constructor có tham số thì constructor mặc định **không** còn tự có.

Cú pháp kết hợp khai báo và khởi tạo:

```java
TenLop tenDoiTuong = new TenLop(dsThamSo);
```

### Bộ nhớ Stack và Heap

- Giá trị của kiểu **nguyên thủy** được ghi trực tiếp trong **Stack**.
- **Đối tượng** được cấp phát trong **Heap**; biến tham chiếu nằm trên Stack và trỏ tới đối tượng đó.

### So sánh: `==` và `equals()`

- Với **kiểu nguyên thủy**: `==` so sánh hai giá trị.
- Với **đối tượng**: `==` kiểm tra tính **đồng nhất**, tức hai biến có cùng trỏ tới một đối tượng trên Heap hay không.
- `equals()` kế thừa từ `Object`. Các lớp có sẵn như `Integer`, `String` đã ghi đè để so sánh **nội dung**. Với lớp tự viết, nếu chưa ghi đè thì `equals()` hoạt động giống hệt `==`.

### Hủy đối tượng

- JVM tự **dọn rác** (garbage collection) những đối tượng không còn tham chiếu nào.
- `finalize()` gắn với vòng đời hủy đối tượng nhưng đã **lỗi thời** (deprecated) trong Java hiện đại; không dùng nó để giải phóng tài nguyên, hãy dùng `try-with-resources` hoặc đóng tài nguyên tường minh.

### Ví dụ: tạo đối tượng và so sánh

```java
class Sach {
    final String ma;
    Sach(String ma) { this.ma = ma; }
    @Override public boolean equals(Object o) {
        return o instanceof Sach s && ma.equals(s.ma);
    }
}
public class Main {
    public static void main(String[] args) {
        Sach a = new Sach("J01"), b = new Sach("J01");
        System.out.println(a == b);       // false: khác đối tượng
        System.out.println(a.equals(b));  // true: cùng mã sách
    }
}
```

`new` tạo đối tượng; `==` so tham chiếu, còn `equals` được định nghĩa để so mã sách.

### Lưu ý khi thi

- Gán `b = a` chỉ sao chép **tham chiếu**: hai biến cùng trỏ một đối tượng, sửa qua biến này thì biến kia thấy.
- Lớp tự viết chưa ghi đè `equals()` thì `a.equals(b)` vẫn là `false` dù hai đối tượng có nội dung giống nhau.
- Khi ghi đè `equals()` nên ghi đè cả `hashCode()` để dùng đúng trong `HashSet`, `HashMap`.
- `String`: `new String("a") == new String("a")` là `false`, còn `.equals` là `true`.
