## Bài 1. Tổng quan về lập trình hướng đối tượng và Java

Bài 1 đặt nền móng tư duy cho cả môn: mô hình lập trình hướng đối tượng, bốn nguyên lý cốt lõi và cơ chế chạy độc lập nền tảng của Java.

### Khái niệm cốt lõi

- **Lập trình hướng đối tượng (OOP)**: mô hình hóa hệ thống thành nhiều đối tượng tương tác với nhau; các thành phần của bài toán được thể hiện dưới dạng "đối tượng".
- **Công nghệ đối tượng (OOT)**: tập hợp các quy tắc (trừu tượng hóa, đóng gói, đa hình) hướng dẫn xây dựng phần mềm, cùng ngôn ngữ, cơ sở dữ liệu và công cụ hỗ trợ (dùng trong Client/Server, Web, hệ nhúng, thời gian thực).
- **Đối tượng (object)**: thực thể cụ thể mà ta có thể nhìn thấy hoặc cảm nhận. Mọi đối tượng đều gồm **trạng thái** (state, lưu bằng thuộc tính) và **hành vi** (behaviour, thể hiện bằng phương thức).
- **Lớp (class)**: bản thiết kế chung của một nhóm đối tượng cùng thuộc tính và hành vi; đối tượng là một **thể hiện** (instance) của lớp.

### Bốn nguyên lý cơ bản

1. **Trừu tượng hóa**: mô hình hóa đối tượng theo những đặc trưng phù hợp với góc nhìn của bài toán, bỏ qua chi tiết không cần.
2. **Đóng gói (encapsulation)**: che giấu chi tiết thực hiện bên trong, chỉ cung cấp giao diện ra bên ngoài; thay đổi nội bộ không ảnh hưởng nơi dùng.
3. **Thừa kế (inheritance)**: sắp xếp các mức trừu tượng thành cấu trúc cây; các phần tử cùng cấp có cùng mức trừu tượng.
4. **Đa hình (polymorphism)**: *one name, many forms* (một tên, nhiều dạng), thể hiện qua nạp chồng và ghi đè phương thức.

### Mô hình dịch và thực thi của Java

Java không biên dịch thẳng ra mã máy của một nền tảng cụ thể mà đi qua **bytecode** và **máy ảo**.

- **WORA** (*Write Once, Run Anywhere*): mã nguồn `.java` được trình biên dịch `javac` dịch thành **bytecode** (`.class`); JVM trên từng hệ điều hành đổi bytecode thành mã máy khi chạy, có hỗ trợ trình biên dịch **JIT** (Just-In-Time).
- **Vai trò của JVM**: nạp file `.class`, kiểm tra, thực thi, quản lý bộ nhớ và dọn rác (garbage collection).
- **Tính năng nổi bật**: thông dịch, đa luồng (nhiều tác vụ chạy đồng thời) và khả chuyển (portable): kích thước kiểu nguyên thủy như nhau trên mọi nền tảng.

Quy trình ngắn gọn:

```text
Main.java  --javac-->  Main.class (bytecode)  --java (JVM)-->  kết quả
```

### Ví dụ: đối tượng có trạng thái và hành vi

```java
class Den {
    private boolean bat;                       // trạng thái
    void batDen() { bat = true; }              // hành vi
    String trangThai() { return bat ? "Đang bật" : "Đang tắt"; }
}
public class Main {
    public static void main(String[] args) {
        Den den = new Den();
        den.batDen();
        System.out.println(den.trangThai());   // Đang bật
    }
}
```

Đèn có trạng thái bật/tắt và cung cấp hành vi bật, xem trạng thái.

### Lưu ý khi thi

- Phân biệt **lớp** (khuôn, định nghĩa một lần) với **đối tượng** (thể hiện cụ thể, tạo bằng `new`, có thể có nhiều).
- Nhớ đủ tên bốn nguyên lý và gắn đúng ví dụ: `private` + getter/setter là đóng gói; `extends` là thừa kế; overload/override là đa hình.
- **JDK** gồm công cụ phát triển (như `javac`) và JRE; **JRE** gồm JVM và thư viện chuẩn; **JVM** chỉ chạy bytecode. Bytecode độc lập nền tảng, còn JVM thì phụ thuộc nền tảng.
