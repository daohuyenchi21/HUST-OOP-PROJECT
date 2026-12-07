## Bài 8. Đa hình (polymorphism)

Bài 8 làm rõ cách ép kiểu đối tượng trên cây kế thừa, cách Java gắn lời gọi phương thức với mã thực thi và bản chất của đa hình.

### Chuyển đổi kiểu: upcasting và downcasting

Chỉ chuyển đổi được kiểu tham chiếu khi hai lớp nằm trên **cùng một cây kế thừa**.

| | Upcasting | Downcasting |
|---|---|---|
| Hướng | Lên lớp cha (lớp dẫn xuất xem như lớp cơ sở) | Xuống lớp con (lớp cơ sở xem như lớp dẫn xuất) |
| Ví dụ | `Person p = new Employee();` | `Employee ee = (Employee) p;` |
| Cách viết | **Tự động** | Phải **ép kiểu tường minh** |
| Rủi ro | Chỉ gọi được các phương thức có ở lớp cơ sở | Lỗi lúc chạy (`ClassCastException`) nếu đối tượng thực không tương thích |

**Toán tử `instanceof`**: kiểm tra đối tượng có phải thể hiện của một lớp hay không (`true`/`false`; nếu đối tượng là `null` thì trả về `false`). Dùng để kiểm tra an toàn trước khi downcasting.

### Liên kết tĩnh và liên kết động

Cơ chế quyết định đoạn mã nào được chạy khi có lời gọi phương thức.

| Tiêu chí | Liên kết tĩnh (static / early binding) | Liên kết động (dynamic / late binding) |
| :--- | :--- | :--- |
| Thời điểm quyết định | Lúc biên dịch | Lúc thực thi |
| Cơ chế | Chỉ có một phiên bản được chọn | Gọi phiên bản phù hợp với **đối tượng thực tế** |
| Trong Java | Áp dụng cho phương thức `static` (và `private`, `final`); nhanh hơn | **Mặc định** cho phương thức thông thường |

### Bản chất của đa hình

- **Định nghĩa**: che giấu các cài đặt khác nhau dưới một giao diện chung; các đối tượng khác nhau hiểu cùng một thông điệp theo cách riêng của mình nhờ **liên kết động**.
- Ví dụ: mảng `Person[]` chứa `Person`, `Employee`, `Manager`; gọi `p.getDetail()` trên từng phần tử sẽ chạy phiên bản của đúng kiểu thực.
- Lợi ích: mã nguồn tổng quát, thêm lớp con mới không phải sửa mã chỗ gọi.

### Ví dụ: đa hình và ép kiểu an toàn

```java
class NhanVien { String moTa() { return "Nhân viên"; } }
class QuanLy extends NhanVien {
    @Override String moTa() { return "Quản lý"; }
    void duyet() { System.out.println("Đã duyệt"); }
}
public class Main {
    public static void main(String[] args) {
        NhanVien nv = new QuanLy();         // upcasting tự động
        System.out.println(nv.moTa());      // Quản lý (liên kết động)
        if (nv instanceof QuanLy ql) ql.duyet();   // kiểm tra rồi mới ép xuống
    }
}
```

Phương thức ghi đè được chọn theo kiểu **đối tượng thực tế**; `instanceof` kiểm tra trước khi ép kiểu xuống.

### Lưu ý khi thi

- Với `NhanVien nv = new QuanLy();`: **kiểu khai báo** (`NhanVien`) quyết định gọi được phương thức nào (`nv.duyet()` lỗi biên dịch); **kiểu thực** (`QuanLy`) quyết định phiên bản nào chạy.
- Phương thức `static` không đa hình: gọi qua kiểu khai báo.
- Thuộc tính không đa hình: truy cập thuộc tính trùng tên luôn theo **kiểu khai báo**.
- Downcasting sai kiểu biên dịch được nhưng chạy sẽ ném `ClassCastException`; dùng `instanceof` để tránh.
