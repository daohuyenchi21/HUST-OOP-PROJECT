## Bài 9. Lập trình tổng quát (Generics) và Collections

Bài 9 giới thiệu kỹ thuật lập trình tổng quát để mã nguồn không phụ thuộc kiểu dữ liệu cụ thể, cùng Java Collections Framework và ký tự đại diện (wildcard).

### Lớp tổng quát và phương thức tổng quát

- **Lập trình tổng quát** (generic programming): tổng quát hóa thuật toán và cấu trúc dữ liệu để dùng cho nhiều kiểu khác nhau, kể cả kiểu sẽ có sau này, mà vẫn được kiểm tra kiểu lúc biên dịch.
- **Lớp tổng quát**: khai báo `TenLop<kiểu_1, kiểu_2...>`, ví dụ `Information<T>`. **Không** dùng kiểu nguyên thủy (như `int`) làm tham số kiểu; dùng lớp bao `Integer`.
- **Quy ước đặt tên tham số kiểu**:

| Ký hiệu | Ý nghĩa |
|---|---|
| `E` | Phần tử của Collection |
| `K` | Khóa của Map |
| `V` | Giá trị của Map |
| `T` | Kiểu thông thường |
| `S`, `U` | Các kiểu thông thường khác |

- **Phương thức tổng quát**: tự khai báo tham số kiểu riêng (như `<T> void in(T x)`), viết được trong cả lớp tổng quát lẫn lớp thường.

### Java Collections Framework

Bộ thư viện cấu trúc dữ liệu chuẩn, xây dựng trên lập trình tổng quát. Gồm ba phần: **Interfaces** (`Collection`, `Set`, `List`, `Map`), **Implementations** (các lớp cài đặt sẵn) và **Algorithms** (phương thức tĩnh sắp xếp, tìm kiếm).

| Giao diện | Đặc điểm | Lớp thực thi |
|---|---|---|
| `List` | Tuần tự, có chỉ số, **cho phép trùng** | `ArrayList` (mảng động), `LinkedList` (danh sách liên kết) |
| `Set` | Tập hợp, **không trùng** | `HashSet` (bảng băm), `LinkedHashSet` (giữ thứ tự chèn), `TreeSet` (cây, có thứ tự) |
| `Map` | Cặp khóa – giá trị, **khóa không trùng** | `HashMap`, `LinkedHashMap`, `TreeMap` |

- Duyệt phần tử bằng `Iterator` (hoặc vòng `for-each`); sắp xếp theo tiêu chí riêng bằng `Comparator`.
- `Map` không kế thừa `Collection` nhưng vẫn thuộc framework.

### Ký tự đại diện (wildcard)

- **Vấn đề**: dù `Child` kế thừa `Parent`, `ArrayList<Child>` **không** phải là con của `ArrayList<Parent>`, nên không ép kiểu được.
- **Giải pháp**: ký tự đại diện `?`.
  - `?`: một kiểu bất kỳ. Không thể `add` phần tử vào `ArrayList<?>` vì không biết kiểu cụ thể.
  - `? extends Type`: tập các kiểu con của `Type` (thường dùng để **đọc**).
  - `? super Type`: tập các kiểu cha của `Type` (thường dùng để **ghi**).

### Ví dụ: lớp tổng quát và danh sách

```java
import java.util.ArrayList;
import java.util.List;
class Hop<T> {
    private T giaTri;
    void dat(T x) { giaTri = x; }
    T lay() { return giaTri; }
}
public class Main {
    public static void main(String[] args) {
        Hop<String> hop = new Hop<>();
        hop.dat("Java");
        List<Integer> diem = new ArrayList<>(List.of(8, 9, 10));
        System.out.println(hop.lay() + " " + diem);   // Java [8, 9, 10]
    }
}
```

Kiểu `T` giúp tái sử dụng lớp `Hop` mà vẫn kiểm tra kiểu ngay khi biên dịch.

### Lưu ý khi thi

- `Hop<int>` là **lỗi biên dịch**; phải là `Hop<Integer>`.
- `List<Object> ds = new ArrayList<String>();` là lỗi biên dịch (generic không có quan hệ kế thừa theo kiểu tham số).
- Cần `Set` không trùng và có thứ tự sắp xếp: `TreeSet`; cần giữ thứ tự thêm vào: `LinkedHashSet`; cần tra cứu nhanh theo khóa: `HashMap`.
- Đối tượng đưa vào `HashSet` hoặc làm khóa `HashMap` cần ghi đè cả `equals()` lẫn `hashCode()`.
