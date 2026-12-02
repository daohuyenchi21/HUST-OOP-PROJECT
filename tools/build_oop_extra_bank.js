// Sinh data/banks/IT3100/oop_bo_sung_44.json: câu hỏi bổ sung cho các chương OOP còn thiếu
// (chương 1, 9, 10, 11, 12 chưa có hoặc chỉ có 1 câu; chương 3, 6, 8 dưới 8 câu). Xem idea.md, Phần B, Bước 3.
// Chạy tại thư mục dự án: node tools/build_oop_extra_bank.js
// Chỉ thêm câu mới vào CUỐI danh sách để ID (oop-add-01…) của câu cũ không đổi.
const fs = require("fs");

const questions = [];
const letters = "ABCD";
const midterm = ["midterm", "theory"];
const finalTheory = ["final", "theory"];
const finalCode = ["final", "code-tracing"];

function mcq(topic, content, options, answer, reasoning, hint, difficulty = 2, tags = midterm) {
  questions.push({
    topic, type: "MCQ", difficulty, tags, content, options, answer,
    hint,
    analysis: "Xác định khái niệm OOP mà câu hỏi kiểm tra, rồi loại dần các lựa chọn sai.",
    reasoning,
    solution: `Đáp án ${letters[answer]}. ${reasoning}`
  });
}

function tf(topic, content, statements, hint, difficulty = 2, tags = midterm) {
  const pattern = statements.map(item => item[1] ? "Đúng" : "Sai").join(", ");
  questions.push({
    topic, type: "TF", difficulty, tags, content,
    statements: statements.map(([text, answer, explanation]) => ({ text, answer, explanation })),
    hint,
    analysis: "Đánh giá riêng từng mệnh đề, không suy luận đáp án của mệnh đề này từ mệnh đề khác.",
    reasoning: statements.map(([, answer, explanation], index) => `${String.fromCharCode(97 + index)}. ${answer ? "Đúng" : "Sai"}: ${explanation}`).join("\n"),
    solution: `Đáp án: ${pattern}.`
  });
}

// ---------------------------------------------------------------- Chương 1 – Tổng quan (8 câu)
const C1 = "OOP-01-TongQuan";
mcq(C1, "Trong lập trình hướng đối tượng, một đối tượng gồm những thành phần nào?",
  ["Chỉ có dữ liệu", "Chỉ có các hàm xử lý", "Trạng thái (thuộc tính) và hành vi (phương thức)", "Tên lớp và tên gói"], 2,
  "Đối tượng đóng gói cả trạng thái (dữ liệu) lẫn hành vi (các thao tác trên dữ liệu đó).",
  "Nghĩ tới một đối tượng ngoài đời: nó có đặc điểm và có thể làm gì.", 1);
mcq(C1, "Phát biểu nào mô tả đúng quan hệ giữa lớp và đối tượng?",
  ["Lớp là một thể hiện cụ thể của đối tượng", "Đối tượng là khuôn mẫu, lớp là thể hiện của khuôn mẫu đó",
   "Lớp là khuôn mẫu, đối tượng là một thể hiện cụ thể của lớp", "Lớp và đối tượng là hai tên gọi của cùng một khái niệm"], 2,
  "Lớp mô tả cấu trúc và hành vi chung; mỗi đối tượng được tạo từ lớp là một thể hiện (instance) cụ thể.",
  "Một lớp có thể tạo ra nhiều đối tượng.", 1);
mcq(C1, "Đâu KHÔNG phải là một trong bốn đặc trưng cơ bản của lập trình hướng đối tượng?",
  ["Đóng gói", "Kế thừa", "Đa hình", "Đệ quy"], 3,
  "Bốn đặc trưng là trừu tượng hóa, đóng gói, kế thừa và đa hình. Đệ quy là kỹ thuật lập trình chung, không riêng OOP.",
  "Nhớ lại 4 trụ cột của OOP.", 1);
mcq(C1, "Ngôn ngữ nào được xem là ngôn ngữ đầu tiên đưa ra khái niệm lớp và đối tượng?",
  ["Simula 67", "C", "Pascal", "FORTRAN"], 0,
  "Simula 67 (Na Uy, thập niên 1960) lần đầu đưa ra lớp, đối tượng và kế thừa. C, Pascal, FORTRAN là ngôn ngữ thủ tục.",
  "Ba lựa chọn còn lại đều là ngôn ngữ lập trình thủ tục.", 2);
mcq(C1, "Lập trình hướng thủ tục tổ chức chương trình xoay quanh (1)…, còn lập trình hướng đối tượng tổ chức xoay quanh (2)…",
  ["(1) các hàm – (2) các đối tượng", "(1) các đối tượng – (2) các hàm",
   "(1) các biến toàn cục – (2) các tệp", "(1) các vòng lặp – (2) các lớp con"], 0,
  "Hướng thủ tục chia bài toán thành các hàm; hướng đối tượng chia bài toán thành các đối tượng gồm cả dữ liệu và hành vi.",
  "So sánh đơn vị cơ bản của chương trình trong mỗi cách tiếp cận.", 1);
mcq(C1, "Các đối tượng trong chương trình hướng đối tượng tương tác với nhau chủ yếu bằng cách nào?",
  ["Truy cập trực tiếp vào thuộc tính của nhau", "Gửi thông điệp, tức là gọi phương thức của nhau",
   "Dùng lệnh goto để nhảy giữa các đối tượng", "Chia sẻ các biến toàn cục"], 1,
  "Đối tượng giao tiếp bằng thông điệp: đối tượng này gọi phương thức công khai của đối tượng kia, không đụng trực tiếp vào dữ liệu bên trong.",
  "Liên hệ với tính đóng gói.", 1);
tf(C1, "Xét các nhận định về lập trình hướng đối tượng:", [
  ["OOP giúp tăng khả năng tái sử dụng mã nhờ kế thừa và kết tập.", true, "Lớp mới dùng lại lớp có sẵn bằng cách kế thừa (is-a) hoặc chứa nó (has-a)."],
  ["Mỗi lớp chỉ được tạo ra đúng một đối tượng.", false, "Một lớp có thể tạo ra nhiều đối tượng; chỉ mẫu Singleton mới cố ý giới hạn một đối tượng."],
  ["Hai đối tượng cùng lớp có thể có trạng thái khác nhau.", true, "Mỗi đối tượng có bản sao thuộc tính riêng, ví dụ hai sinh viên có tên khác nhau."],
  ["Java là ngôn ngữ hướng đối tượng thuần túy vì không có kiểu dữ liệu nguyên thủy.", false, "Java vẫn có các kiểu nguyên thủy như int, double, boolean không phải là đối tượng."]
], "Phân biệt lớp (khuôn mẫu) với đối tượng (thể hiện).", 1);
tf(C1, "Xét các nhận định về đối tượng:", [
  ["Mỗi đối tượng có định danh (identity) riêng, phân biệt với đối tượng khác.", true, "Hai đối tượng có cùng trạng thái vẫn là hai đối tượng khác nhau."],
  ["Hành vi của đối tượng thường được cài đặt bằng các phương thức.", true, "Phương thức mô tả những gì đối tượng có thể làm."],
  ["Thuộc tính của đối tượng luôn phải là hằng số, không được thay đổi.", false, "Trạng thái của đối tượng thường thay đổi theo thời gian, ví dụ số dư tài khoản."],
  ["Đối tượng phần mềm có thể mô phỏng thực thể ngoài đời như sinh viên, tài khoản ngân hàng.", true, "Đây là ý tưởng cốt lõi của mô hình hóa hướng đối tượng."]
], "Đối tượng = định danh + trạng thái + hành vi.", 1);

// ---------------------------------------------------------------- Chương 3 – Trừu tượng hóa, đóng gói (+2)
const C3 = "OOP-03-TruuTuongDongGoi";
mcq(C3, "Để bảo đảm tính đóng gói cho thuộc tính balance (số dư) của lớp Account, cách làm phù hợp nhất là:",
  ["Khai báo public double balance", "Khai báo private double balance và cung cấp các phương thức deposit/withdraw có kiểm tra hợp lệ",
   "Khai báo static double balance", "Khai báo balance là biến cục bộ trong main"], 1,
  "Thuộc tính private chỉ được thay đổi qua phương thức của lớp, nhờ đó lớp kiểm soát được dữ liệu, ví dụ không cho rút quá số dư.",
  "Đóng gói = che giấu dữ liệu + cung cấp thao tác hợp lệ.", 1);
tf(C3, "Xét các nhận định về trừu tượng hóa và đóng gói:", [
  ["Trừu tượng hóa là chọn ra các đặc điểm quan trọng và bỏ qua chi tiết không cần thiết.", true, "Ví dụ lớp SinhVien chỉ cần mã, tên, điểm, không cần màu tóc."],
  ["Đóng gói che giấu chi tiết cài đặt và chỉ lộ ra giao diện cần thiết.", true, "Bên ngoài chỉ biết gọi phương thức, không biết bên trong lưu dữ liệu thế nào."],
  ["Phương thức getter bắt buộc phải tồn tại cho mọi thuộc tính private.", false, "Chỉ tạo getter cho thuộc tính cần đọc từ bên ngoài; có thuộc tính hoàn toàn nội bộ."],
  ["Thuộc tính private có thể truy cập trực tiếp từ lớp khác trong cùng package.", false, "private chỉ cho phép truy cập bên trong chính lớp khai báo."]
], "Phân biệt hai khái niệm: chọn lọc đặc điểm và che giấu cài đặt.", 2);

// ---------------------------------------------------------------- Chương 6 – Kết tập, kế thừa (+1)
mcq("OOP-06-KetTapKeThua", "Lớp Car có một thuộc tính kiểu Engine. Quan hệ giữa Car và Engine là:",
  ["Kế thừa (is-a)", "Kết tập (has-a)", "Đa hình", "Nạp chồng phương thức"], 1,
  "Car chứa một Engine nên đây là quan hệ has-a (kết tập). Car không phải là một loại Engine nên không phải kế thừa.",
  "Thử đọc thành câu: \"Car là một Engine\" hay \"Car có một Engine\"?", 1);

// ---------------------------------------------------------------- Chương 8 – Đa hình (+3)
const C8 = "OOP-08-DaHinh";
mcq(C8, "Cho class Animal { void speak() { System.out.print(\"...\"); } } và class Dog extends Animal { void speak() { System.out.print(\"Gau\"); } }. Đoạn lệnh Animal a = new Dog(); a.speak(); in ra gì?",
  ["...", "Gau", "Lỗi biên dịch", "Ném ClassCastException"], 1,
  "Nhờ liên kết động, phương thức được chọn theo kiểu thực tế của đối tượng (Dog), không theo kiểu khai báo của biến (Animal).",
  "Kiểu thực tế của đối tượng được tạo bằng new là gì?", 2, finalCode);
mcq(C8, "Dog và Cat cùng kế thừa Animal. Đoạn lệnh Animal a = new Cat(); Dog d = (Dog) a; sẽ:",
  ["Lỗi biên dịch", "Biên dịch được, nhưng khi chạy ném ClassCastException", "Chạy bình thường", "Gán d = null"], 1,
  "Ép kiểu từ Animal xuống Dog hợp lệ lúc biên dịch, nhưng lúc chạy đối tượng thực là Cat nên JVM ném ClassCastException.",
  "Trình biên dịch chỉ biết kiểu khai báo; JVM mới biết kiểu thực tế.", 2, finalCode);
tf(C8, "Xét upcasting và downcasting trong Java:", [
  ["Upcasting (gán đối tượng lớp con cho biến kiểu lớp cha) luôn an toàn và không cần ép kiểu tường minh.", true, "Lớp con là một lớp cha nên phép gán luôn hợp lệ."],
  ["Qua biến kiểu lớp cha có thể gọi trực tiếp phương thức chỉ có ở lớp con.", false, "Trình biên dịch chỉ cho gọi phương thức có trong kiểu khai báo; phải downcast trước."],
  ["Nên kiểm tra bằng instanceof trước khi downcasting.", true, "instanceof giúp tránh ClassCastException khi kiểu thực tế không phù hợp."],
  ["Phương thức static cũng được liên kết động giống phương thức thể hiện.", false, "Phương thức static được liên kết tĩnh theo kiểu khai báo, không ghi đè được mà chỉ bị che (hiding)."]
], "Phân biệt kiểu khai báo và kiểu thực tế của đối tượng.", 2, finalTheory);

// ---------------------------------------------------------------- Chương 9 – Lập trình tổng quát (+7)
const C9 = "OOP-09-Generic";
mcq(C9, "Khai báo nào sau đây gây lỗi biên dịch?",
  ["List<Integer> a = new ArrayList<>();", "List<int> b = new ArrayList<>();",
   "Map<String, Integer> c = new HashMap<>();", "List<String> d = new LinkedList<>();"], 1,
  "Tham số kiểu của generic phải là kiểu tham chiếu; kiểu nguyên thủy int phải thay bằng lớp bao Integer.",
  "Generic có nhận kiểu nguyên thủy không?", 1, finalTheory);
mcq(C9, "Trong lớp generic class Box<T>, câu lệnh nào KHÔNG hợp lệ?",
  ["private T value;", "public T get() { return value; }", "T item = new T();", "public void set(T v) { value = v; }"], 2,
  "Do cơ chế xoá kiểu (type erasure), lúc chạy không biết T là lớp nào nên không thể tạo đối tượng bằng new T().",
  "Lúc chạy chương trình, thông tin về T còn không?", 2, finalTheory);
mcq(C9, "Cho phương thức double sum(List<? extends Number> list). Lời gọi nào hợp lệ?",
  ["sum(new ArrayList<Integer>())", "sum(new ArrayList<String>())", "sum(new ArrayList<Object>())", "Cả ba lời gọi đều hợp lệ"], 0,
  "? extends Number nhận danh sách của Number hoặc lớp con của Number. Integer là lớp con của Number; String và Object thì không.",
  "Wildcard có cận trên (upper bound).", 2, finalTheory);
mcq(C9, "Cơ chế nào khiến thông tin kiểu generic bị xoá khi biên dịch, nên lúc chạy List<String> và List<Integer> dùng chung một lớp?",
  ["Autoboxing", "Type erasure (xoá kiểu)", "Reflection", "Nạp chồng phương thức"], 1,
  "Trình biên dịch kiểm tra kiểu generic rồi xoá đi (type erasure); bytecode chỉ còn kiểu thô List.",
  "Generic trong Java chỉ tồn tại ở thời điểm biên dịch.", 2, finalTheory);
mcq(C9, "Muốn sắp xếp danh sách Student theo nhiều tiêu chí khác nhau (theo tên, theo điểm) mà không sửa lớp Student, nên dùng:",
  ["Cho Student cài đặt Comparable<Student>", "Viết các lớp hoặc biểu thức lambda cài đặt Comparator<Student>",
   "Ghi đè phương thức equals()", "Ghi đè phương thức toString()"], 1,
  "Comparable chỉ định nghĩa một thứ tự tự nhiên và phải sửa lớp Student; Comparator tách tiêu chí so sánh ra ngoài nên có thể có nhiều tiêu chí.",
  "Cách nào không cần sửa lớp Student?", 2, finalTheory);
mcq(C9, "Cấu trúc dữ liệu nào lưu cặp khóa–giá trị và không cho phép hai khóa trùng nhau?",
  ["ArrayList", "HashSet", "HashMap", "LinkedList"], 2,
  "Map (ví dụ HashMap) ánh xạ khóa tới giá trị; đặt giá trị mới cho khóa đã có sẽ ghi đè giá trị cũ.",
  "Chỉ một lựa chọn lưu theo cặp.", 1, finalTheory);
tf(C9, "Xét wildcard và phương thức generic trong Java:", [
  ["List<Object> là kiểu cha của List<String>.", false, "Generic không hiệp biến: List<String> không phải là List<Object> dù String là Object."],
  ["Biến kiểu List<? super Integer> có thể nhận một List<Number>.", true, "Number là lớp cha của Integer nên thỏa cận dưới ? super Integer."],
  ["Có thể add một Integer vào biến kiểu List<? extends Number>.", false, "Không biết danh sách thực sự chứa kiểu con nào của Number nên trình biên dịch cấm add."],
  ["Có thể khai báo phương thức generic static <T> T first(List<T> list).", true, "Tham số kiểu <T> đặt trước kiểu trả về khai báo một phương thức generic."]
], "Nhớ quy tắc PECS: extends để đọc, super để ghi.", 3, finalTheory);

// ---------------------------------------------------------------- Chương 10 – Ngoại lệ (+7)
const C10 = "OOP-10-Exception";
mcq(C10, "Ngoại lệ nào sau đây là checked exception (bắt buộc bắt hoặc khai báo throws)?",
  ["NullPointerException", "ArithmeticException", "IOException", "ArrayIndexOutOfBoundsException"], 2,
  "IOException kế thừa Exception nhưng không kế thừa RuntimeException nên là checked. Ba lựa chọn còn lại là RuntimeException (unchecked).",
  "Ngoại lệ nào không phải là lớp con của RuntimeException?", 1, finalTheory);
mcq(C10, "Đoạn lệnh sau in ra gì? try { System.out.print(\"A\"); int x = 5 / 0; System.out.print(\"B\"); } catch (ArithmeticException e) { System.out.print(\"C\"); } finally { System.out.print(\"D\"); }",
  ["ABD", "ACD", "AC", "ABCD"], 1,
  "In A, phép chia cho 0 ném ArithmeticException nên bỏ qua B, nhảy vào catch in C, cuối cùng finally luôn chạy và in D.",
  "Sau khi ngoại lệ xảy ra, các lệnh còn lại trong try có chạy không?", 2, finalCode);
mcq(C10, "Thứ tự các khối catch nào gây lỗi biên dịch?",
  ["catch (FileNotFoundException e) rồi catch (IOException e)", "catch (IOException e) rồi catch (FileNotFoundException e)",
   "catch (ArithmeticException e) rồi catch (Exception e)", "catch (NullPointerException e) rồi catch (RuntimeException e)"], 1,
  "FileNotFoundException là lớp con của IOException. Nếu bắt IOException trước thì khối catch lớp con phía sau không bao giờ tới được, nên trình biên dịch báo lỗi.",
  "Lớp con phải được bắt trước lớp cha.", 2, finalTheory);
mcq(C10, "Muốn tạo ngoại lệ checked tự định nghĩa InvalidScoreException, lớp này nên:",
  ["extends Exception", "extends RuntimeException", "implements Throwable", "extends Error"], 0,
  "Kế thừa Exception (không qua RuntimeException) tạo ra ngoại lệ checked. Throwable là lớp, không phải interface; Error dành cho lỗi nghiêm trọng của JVM.",
  "Checked hay unchecked phụ thuộc vào lớp cha.", 2, finalTheory);
mcq(C10, "Từ khóa nào dùng trong chữ ký phương thức để khai báo phương thức có thể ném ngoại lệ?",
  ["throw", "throws", "try", "catch"], 1,
  "throws đặt ở chữ ký phương thức để khai báo; throw là câu lệnh ném một đối tượng ngoại lệ cụ thể.",
  "Phân biệt throw và throws.", 1, finalTheory);
mcq(C10, "Cấu trúc try-with-resources tự động đóng tài nguyên khi tài nguyên đó:",
  ["Là lớp final", "Cài đặt interface AutoCloseable (hoặc Closeable)", "Có constructor không tham số", "Được khai báo static"], 1,
  "Mọi đối tượng cài đặt AutoCloseable khai báo trong ngoặc của try sẽ được gọi close() tự động khi khối try kết thúc.",
  "Phương thức nào được gọi tự động?", 2, finalTheory);
tf(C10, "Xét cơ chế xử lý ngoại lệ trong Java:", [
  ["Khối finally vẫn được thực thi kể cả khi trong try có lệnh return.", true, "finally chạy trước khi phương thức thực sự trả về (trừ khi gọi System.exit)."],
  ["Các Error như OutOfMemoryError nên được bắt và xử lý trong chương trình thông thường.", false, "Error báo lỗi nghiêm trọng của môi trường chạy, chương trình thường không xử lý được."],
  ["RuntimeException và các lớp con của nó là unchecked exception.", true, "Trình biên dịch không bắt buộc bắt hoặc khai báo throws cho chúng."],
  ["Một khối try luôn phải đi kèm ít nhất một khối catch.", false, "Có thể dùng try-finally hoặc try-with-resources mà không có catch."]
], "Nhớ cây kế thừa Throwable → Error / Exception → RuntimeException.", 2, finalTheory);

// ---------------------------------------------------------------- Chương 11 – JavaFX (8 câu)
const C11 = "OOP-11-JavaFX";
mcq(C11, "Lớp chính của một ứng dụng JavaFX phải kế thừa lớp nào và ghi đè phương thức nào?",
  ["JFrame và main()", "Application và start(Stage)", "Scene và show()", "Stage và init()"], 1,
  "Ứng dụng JavaFX kế thừa javafx.application.Application và ghi đè phương thức trừu tượng start(Stage primaryStage).",
  "JFrame thuộc thư viện Swing, không phải JavaFX.", 1, finalTheory);
mcq(C11, "Trong JavaFX, quan hệ chứa nhau nào là đúng?",
  ["Scene chứa Stage, Stage chứa các Node", "Stage chứa Scene, Scene chứa cây các Node (scene graph)",
   "Node chứa Stage", "Pane chứa Stage"], 1,
  "Stage là cửa sổ, Scene là nội dung đặt trong cửa sổ, còn Scene chứa cây các Node (nút gốc thường là một Pane).",
  "Hình dung: sân khấu (Stage) – cảnh diễn (Scene) – diễn viên (Node).", 1, finalTheory);
mcq(C11, "Để xử lý sự kiện khi người dùng bấm vào Button btn, cách viết đúng là:",
  ["btn.setOnAction(e -> { ... });", "btn.onClick(e -> { ... });", "btn.addListener(\"click\", ...);", "btn.setAction(...);"], 0,
  "Button phát ActionEvent khi được bấm; đăng ký bộ xử lý bằng setOnAction(EventHandler<ActionEvent>), có thể viết bằng lambda.",
  "Tên phương thức bắt đầu bằng setOn….", 1, finalTheory);
mcq(C11, "Layout nào sắp xếp các Node con thành một hàng ngang?",
  ["VBox", "HBox", "GridPane", "StackPane"], 1,
  "HBox (Horizontal Box) xếp theo hàng ngang; VBox xếp theo cột dọc; GridPane xếp theo lưới; StackPane xếp chồng lên nhau.",
  "H là Horizontal.", 1, finalTheory);
mcq(C11, "Layout nào chia vùng hiển thị thành 5 khu vực: top, bottom, left, right, center?",
  ["FlowPane", "BorderPane", "HBox", "TilePane"], 1,
  "BorderPane có các phương thức setTop, setBottom, setLeft, setRight, setCenter cho 5 khu vực.",
  "Nghĩ tới bố cục có viền (border) quanh vùng giữa.", 1, finalTheory);
mcq(C11, "Trong ứng dụng JavaFX dùng FXML, mã xử lý sự kiện thường được đặt ở đâu?",
  ["Ngay trong file FXML", "Trong lớp Controller được gắn với file FXML qua thuộc tính fx:controller",
   "Trong file CSS", "Trong phương thức main"], 1,
  "FXML mô tả giao diện (view); lớp Controller chứa các trường @FXML và phương thức xử lý sự kiện, tách giao diện khỏi logic.",
  "Liên hệ với mô hình MVC.", 2, finalTheory);
mcq(C11, "Phương thức nào được gọi trong main() để khởi động một ứng dụng JavaFX?",
  ["Application.launch(args)", "Stage.show()", "Platform.exit()", "Scene.start()"], 0,
  "launch() khởi tạo môi trường JavaFX, tạo đối tượng Application rồi gọi init() và start(Stage).",
  "Phương thức này là static của lớp Application.", 1, finalTheory);
tf(C11, "Xét các nhận định về JavaFX:", [
  ["Cửa sổ chính (primary Stage) được truyền vào phương thức start().", true, "JavaFX tạo sẵn primary Stage và truyền vào start(Stage)."],
  ["Phải gọi stage.show() thì cửa sổ mới hiển thị.", true, "Stage chỉ xuất hiện trên màn hình sau khi gọi show()."],
  ["Một Node có thể đồng thời thuộc nhiều nút cha trong scene graph.", false, "Mỗi Node chỉ có một nút cha; thêm vào cha mới sẽ gỡ khỏi cha cũ."],
  ["Có thể dùng CSS để định dạng giao diện JavaFX.", true, "JavaFX hỗ trợ CSS với các thuộc tính có tiền tố -fx-."]
], "Nhớ vòng đời: launch → init → start → stop.", 2, finalTheory);

// ---------------------------------------------------------------- Chương 12 – Biểu đồ lớp (8 câu)
const C12 = "OOP-12-ClassDiagram";
mcq(C12, "Trong biểu đồ lớp UML, ký hiệu '-' đặt trước một thuộc tính biểu thị phạm vi truy cập nào?",
  ["public", "private", "protected", "package"], 1,
  "Quy ước UML: + là public, - là private, # là protected, ~ là package.",
  "Dấu trừ: \"bị giấu đi\".", 1, finalTheory);
mcq(C12, "Ký hiệu '#' đặt trước một thành viên của lớp trong UML biểu thị:",
  ["public", "private", "protected", "static"], 2,
  "# là protected. Thành viên static được biểu diễn bằng cách gạch chân, không dùng ký hiệu riêng.",
  "Nhớ bảng ký hiệu + - # ~.", 1, finalTheory);
mcq(C12, "Quan hệ kế thừa (generalization) giữa lớp con và lớp cha được vẽ bằng:",
  ["Đường liền nét, đầu mũi tên tam giác rỗng chỉ vào lớp cha", "Đường nét đứt, mũi tên mở",
   "Đường liền nét, hình thoi đặc", "Đường liền nét không có mũi tên"], 0,
  "Generalization dùng đường liền với tam giác rỗng hướng về lớp cha.",
  "Mũi tên luôn chỉ về phía lớp tổng quát hơn.", 1, finalTheory);
mcq(C12, "Quan hệ hợp thành (composition), trong đó thành phần không tồn tại độc lập với tổng thể, được ký hiệu bằng:",
  ["Hình thoi rỗng ở phía tổng thể", "Hình thoi đặc (tô đen) ở phía tổng thể", "Tam giác rỗng", "Mũi tên nét đứt"], 1,
  "Composition dùng hình thoi đặc, aggregation dùng hình thoi rỗng; hình thoi luôn nằm ở phía lớp tổng thể.",
  "Ràng buộc chặt hơn thì ký hiệu \"đặc\" hơn.", 2, finalTheory);
mcq(C12, "Lớp cài đặt một interface (realization) được biểu diễn bằng:",
  ["Đường liền nét với tam giác rỗng", "Đường nét đứt với tam giác rỗng chỉ vào interface",
   "Hình thoi rỗng", "Đường liền nét với mũi tên mở"], 1,
  "Realization giống generalization nhưng dùng đường nét đứt.",
  "So sánh với ký hiệu kế thừa.", 2, finalTheory);
mcq(C12, "Bội số (multiplicity) \"1..*\" ở một đầu của liên kết có nghĩa là:",
  ["Đúng một", "Không hoặc một", "Ít nhất một, có thể nhiều", "Bất kỳ số lượng nào kể cả 0"], 2,
  "1..* có cận dưới là 1 và không giới hạn cận trên. \"Bất kỳ số lượng nào kể cả 0\" được viết là 0..* hoặc *.",
  "Đọc cận dưới và cận trên.", 1, finalTheory);
mcq(C12, "Một lớp trong biểu đồ lớp UML thường gồm 3 ngăn. Thứ tự từ trên xuống là:",
  ["Tên lớp – thuộc tính – phương thức", "Thuộc tính – tên lớp – phương thức",
   "Phương thức – thuộc tính – tên lớp", "Tên lớp – phương thức – thuộc tính"], 0,
  "Ngăn trên cùng là tên lớp, ngăn giữa là thuộc tính, ngăn dưới là phương thức (thao tác).",
  "Tên lớp luôn ở trên cùng.", 1, finalTheory);
tf(C12, "Xét các ký hiệu trong biểu đồ lớp UML:", [
  ["Kết tập (aggregation) được vẽ bằng hình thoi rỗng ở phía lớp tổng thể.", true, "Hình thoi rỗng: thành phần có thể tồn tại độc lập."],
  ["Tên của lớp trừu tượng thường được viết nghiêng hoặc kèm ghi chú {abstract}.", true, "Đây là quy ước UML cho lớp và phương thức trừu tượng."],
  ["Thành viên static được biểu diễn bằng cách gạch chân.", true, "UML gạch chân thuộc tính và phương thức có phạm vi lớp (static)."],
  ["Bội số 0..1 nghĩa là phải có ít nhất một đối tượng.", false, "0..1 nghĩa là không có hoặc có tối đa một đối tượng."]
], "Ôn lại bảng ký hiệu quan hệ và bội số.", 2, finalTheory);

const expected = 44;
if (questions.length !== expected) throw new Error(`Expected ${expected} questions, got ${questions.length}`);

const output = process.argv[2] || "data/banks/IT3100/oop_bo_sung_44.json";
fs.writeFileSync(output, JSON.stringify({
  course: "IT3100",
  source: "SmartExam – câu bổ sung cho các chương OOP còn thiếu (12/2026), cần nhóm rà soát",
  count: questions.length,
  questions: questions.map((question, index) => ({ id: `oop-add-${String(index + 1).padStart(2, "0")}`, ...question }))
}, null, 2) + "\n");
console.log(`Wrote ${questions.length} questions to ${output}`);
