## Bài 10. Ngoại lệ và xử lý ngoại lệ

Bài 10 trình bày mô hình xử lý lỗi hướng đối tượng của Java: tách luồng xử lý nghiệp vụ bình thường khỏi luồng xử lý lỗi.

### Khái niệm và cây phân cấp

- **Ngoại lệ (exception)**: lỗi xảy ra trong lúc chạy; phải được xử lý, nếu không chương trình kết thúc bất thường.
- Mọi lỗi được mô hình thành đối tượng thuộc cây kế thừa gốc là **`Throwable`**, lưu thông tin lỗi qua chuỗi mô tả:
  - `getMessage()`: lấy thông tin lỗi.
  - `printStackTrace()`: in tên, loại và vị trí lỗi.

```text
Throwable
 ├── Error                 (lỗi nặng của JVM, thường không xử lý)
 └── Exception
      ├── RuntimeException (không bắt buộc xử lý): NullPointerException, ArithmeticException...
      └── các ngoại lệ còn lại (checked): IOException... (bắt buộc bắt hoặc khai báo)
```

### Bắt và xử lý: `try / catch / finally`

- Khối `try` chứa mã có thể gây lỗi; `catch` bắt và xử lý; `finally` **chắc chắn được thực thi** dù có ngoại lệ hay không (dùng đóng file, socket, giải phóng tài nguyên).
- Có `try` thì bắt buộc phải có `catch` hoặc `finally` (hoặc cả hai).
- **Nhiều khối `catch`**: `ExceptionType1` đặt trước phải là lớp con hoặc ngang hàng với `ExceptionType2` đặt sau. Đặt lớp cha (như `Exception`) lên trước làm khối sau không bao giờ tới được và gây **lỗi biên dịch**.

### Ủy nhiệm, lan truyền và ngoại lệ tự định nghĩa

- **`throw`**: dùng trong thân phương thức để tung một đối tượng ngoại lệ.
- **`throws`**: ở phần khai báo phương thức, liệt kê các ngoại lệ có thể tung ra (với `RuntimeException`, mặc định được ủy nhiệm cho JVM nên không bắt buộc khai báo).
- **Lan truyền**: nếu phương thức không tự xử lý, ngoại lệ được đẩy ngược theo ngăn xếp lời gọi, ví dụ `C()`, rồi `B()`, rồi `A()`, rồi `main()`.
- **Quy tắc khi ghi đè**: phương thức ở lớp con chỉ được tung ngoại lệ **giống, là lớp con, hoặc là tập con** của các ngoại lệ lớp cha đã khai báo.
- **Ngoại lệ tự định nghĩa**: tạo lớp kế thừa từ lớp ngoại lệ có sẵn (kế thừa `Exception` thì là checked) để diễn tả lỗi đặc thù của bài toán.

### Ví dụ: ngoại lệ tự định nghĩa

```java
class KhongDuTienException extends Exception {
    KhongDuTienException(String msg) { super(msg); }
}
class Vi {
    void rut(int soTien) throws KhongDuTienException {
        if (soTien > 100) throw new KhongDuTienException("Số dư không đủ");
    }
}
public class Main {
    public static void main(String[] args) {
        try {
            new Vi().rut(150);
        } catch (KhongDuTienException e) {
            System.out.println(e.getMessage());        // Số dư không đủ
        } finally {
            System.out.println("Kết thúc giao dịch");  // luôn chạy
        }
    }
}
```

`throw` phát sinh lỗi; `throws` khai báo lỗi có thể chuyển cho nơi gọi xử lý.

### Lưu ý khi thi

- Phân biệt `throw` (tung **một đối tượng**, trong thân phương thức) và `throws` (**khai báo**, ở chữ ký phương thức).
- `finally` vẫn chạy cả khi `try` có `return`. Chỉ không chạy khi JVM bị dừng (ví dụ `System.exit`).
- Thứ tự `catch`: **cụ thể trước, tổng quát sau**.
- Checked exception (như `IOException`) phải được bắt hoặc khai báo `throws`, nếu không là lỗi biên dịch; `RuntimeException` thì không bắt buộc.
