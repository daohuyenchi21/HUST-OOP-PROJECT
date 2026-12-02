const fs = require("fs");

const questions = [];
const letters = "ABCD";
const midterm = ["midterm", "source-oop-tests"];
const finalExam = ["final", "source-oop-tests"];

function mcq(topic, content, options, answer, reasoning, hint, difficulty = 2, tags = midterm) {
  questions.push({
    topic, type: "MCQ", difficulty, tags, content, options, answer,
    hint,
    analysis: "Đối chiếu từng lựa chọn với quy tắc ngôn ngữ Java và nguyên lý OOP liên quan.",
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
    reasoning: statements.map(([text, answer, explanation], index) => `${String.fromCharCode(97 + index)}. ${answer ? "Đúng" : "Sai"}: ${explanation}`).join("\n"),
    solution: `Đáp án: ${pattern}.`
  });
}

mcq("OOP-05-XayDungLop", "Modifier nào có thể dùng để khai báo một trường của lớp Java?", ["abstract", "final", "native", "synchronized"], 1, "final có thể áp dụng cho field để ngăn gán lại sau khi khởi tạo.", "Phân biệt modifier dành cho field và modifier dành cho phương thức.", 1);
mcq("OOP-05-XayDungLop", "Từ khóa nào không thể dùng làm modifier cho một phương thức Java?", ["abstract", "protected", "private", "const"], 3, "const là từ khóa dự trữ nhưng không được Java sử dụng để khai báo phương thức.", "Java dùng final thay cho ý nghĩa hằng số.", 1);
mcq("OOP-05-XayDungLop", "Hai lớp cùng package, một lớp gọi phương thức private của lớp kia. Kết quả là gì?", ["Gọi được bình thường", "Lỗi biên dịch", "Lỗi khi chạy", "Chỉ cảnh báo"], 1, "private chỉ cho phép truy cập bên trong chính lớp khai báo, kể cả hai lớp cùng package.", "private có phạm vi hẹp hơn package-private.", 1);
mcq("OOP-07-KyThuatKeThua", "Lớp cha có protected int calculate(int x). Khai báo ghi đè nào hợp lệ ở lớp con?", ["private int calculate(int x)", "public int calculate(int x)", "public double calculate(int x)", "static int calculate(int x)"], 1, "Override được phép mở rộng quyền truy cập từ protected lên public và phải giữ kiểu trả về tương thích.", "Kiểm tra chữ ký, kiểu trả về và mức truy cập.");
mcq("OOP-07-KyThuatKeThua", "Lớp cha có public String getName(). Phương thức nào ở lớp con gây lỗi do kiểu trả về?", ["public String getName()", "public void getName(String s)", "public void getName()", "public String getTen()"], 2, "Cùng chữ ký getName() nhưng đổi kiểu trả về từ String sang void nên không thể override.", "Overload khác tham số; override giữ chữ ký.");
mcq("OOP-07-KyThuatKeThua", "Modifier nào ngăn một phương thức bị ghi đè ở lớp con?", ["protected", "final", "public", "transient"], 1, "Phương thức final được kế thừa nhưng không thể override.", "Tìm modifier khóa hành vi kế thừa.", 1);
mcq("OOP-04-KhoiTaoDT", "Cho Student(String name, int age). Constructor nào là overload hợp lệ?", ["int Student()", "Student(int age, String name)", "void Student(String name)", "Student(String name, int age)"], 1, "Student(int, String) là constructor và có danh sách tham số khác constructor ban đầu.", "Constructor không có kiểu trả về.");
mcq("OOP-04-KhoiTaoDT", "Muốn gọi một constructor khác trong cùng lớp, cú pháp nào đúng?", ["this(args);", "super.this(args);", "new this(args);", "constructor(args);"], 0, "this(args) gọi constructor khác của cùng lớp và phải là câu lệnh đầu tiên.", "Phân biệt this(...) và super(...).", 1);
mcq("OOP-04-KhoiTaoDT", "Trong constructor lớp con, lời gọi constructor lớp cha tường minh phải nằm ở đâu?", ["Bất kỳ vị trí nào", "Câu lệnh đầu tiên", "Câu lệnh cuối cùng", "Sau khi gán mọi field"], 1, "super(args) phải là câu lệnh đầu tiên của constructor lớp con.", "Java phải khởi tạo phần lớp cha trước.");
mcq("OOP-04-KhoiTaoDT", "Khi nào trình biên dịch Java cung cấp constructor mặc định?", ["Luôn luôn", "Khi lớp không khai báo constructor nào", "Khi mọi field là private", "Khi lớp là public"], 1, "Constructor mặc định chỉ được sinh nếu lớp không có bất kỳ constructor tự khai báo nào.", "Một phương thức void trùng tên lớp không phải constructor.", 1);
mcq("OOP-04-KhoiTaoDT", "Lớp cha chỉ có Super(int x), lớp con không khai báo constructor. Điều gì xảy ra?", ["Chạy bình thường", "Lỗi biên dịch vì super() không tồn tại", "Lỗi NullPointerException", "Java tự tạo Super()"], 1, "Constructor mặc định của lớp con ngầm gọi super(), nhưng lớp cha không có constructor không tham số.", "Xét lời gọi super() ngầm định.");
mcq("OOP-04-KhoiTaoDT", "Khi tạo một đối tượng lớp con, constructor nào bắt đầu thực thi trước?", ["Constructor lớp con", "Constructor lớp cha", "Cả hai đồng thời", "Không xác định"], 1, "Chuỗi khởi tạo đi từ lớp cha xuống lớp con.", "Phần kế thừa phải được khởi tạo trước.", 1);
mcq("OOP-02-JavaUML", "Cho final int z = 17; sau đó thực hiện z = -1;. Kết quả là gì?", ["z bằng -1", "Lỗi biên dịch", "ArithmeticException", "z vẫn bằng 17 và chỉ có cảnh báo"], 1, "Biến local final chỉ được gán một lần.", "final hạn chế phép gán lại.", 1);
mcq("OOP-02-JavaUML", "Kiểu nào sau đây có thể dùng trực tiếp trong switch của Java 17?", ["double", "long", "String", "float"], 2, "switch hỗ trợ String, nhưng không hỗ trợ long, float hoặc double.", "Nhớ các kiểu integral phù hợp, enum và String.");
mcq("OOP-02-JavaUML", "Sau khi gọi void change(int x) với một biến int, phép gán x bên trong phương thức ảnh hưởng thế nào đến biến gọi?", ["Biến gọi luôn đổi", "Biến gọi không đổi", "Chỉ đổi nếu x là final", "Gây lỗi biên dịch"], 1, "Java truyền bản sao giá trị int nên việc gán tham số không đổi biến bên ngoài.", "Mọi tham số Java đều truyền theo giá trị.");
mcq("OOP-02-JavaUML", "Phương thức nhận int[] a và thực hiện a[0]++. Điều gì xảy ra với mảng của bên gọi?", ["Phần tử đầu tăng", "Mảng không đổi", "Tham chiếu bên gọi thành null", "Lỗi vì mảng bất biến"], 0, "Bản sao tham chiếu vẫn trỏ tới cùng đối tượng mảng nên thay đổi phần tử được quan sát bên ngoài.", "Truyền tham trị của một tham chiếu vẫn chia sẻ đối tượng.");
mcq("OOP-02-JavaUML", "Với for (int value : array) value++;, mảng ban đầu thay đổi thế nào?", ["Mọi phần tử tăng", "Chỉ phần tử đầu tăng", "Không phần tử nào đổi", "Mảng bị xóa"], 2, "value là biến cục bộ nhận bản sao từng phần tử nguyên thủy.", "Enhanced for không cung cấp vị trí để gán ngược.");
mcq("OOP-02-JavaUML", "Cho String s = \"ab\" + \"12\"; String t = \"ab\" + 12; String u = new String(\"ab12\");. Kết quả s == t và s == u là gì?", ["true, true", "true, false", "false, true", "false, false"], 1, "s và t là hằng biểu thức cùng dùng chuỗi trong pool; u là đối tượng mới.", "== so sánh tham chiếu của String.");
mcq("OOP-02-JavaUML", "Cho Integer a = new Integer(10); int b = 10;. Biểu thức a == b cho kết quả gì?", ["true", "false", "Lỗi biên dịch", "Phụ thuộc JVM"], 0, "a được unbox thành int trước khi so sánh với b.", "Một toán hạng primitive có thể kích hoạt unboxing.");
mcq("OOP-04-KhoiTaoDT", "Từ khóa new chủ yếu thực hiện việc gì?", ["Chỉ khai báo biến", "Cấp phát đối tượng và gọi constructor", "Giải phóng bộ nhớ", "Nạp package"], 1, "new tạo đối tượng trên heap, khởi tạo nó qua constructor rồi trả về tham chiếu.", "Phân biệt khai báo tham chiếu và tạo đối tượng.", 1);
mcq("OOP-04-KhoiTaoDT", "Field int và field tham chiếu chưa được gán tường minh có giá trị mặc định nào?", ["1 và null", "0 và null", "0 và đối tượng rỗng", "Không có giá trị"], 1, "Field số nguyên mặc định bằng 0 và field tham chiếu mặc định bằng null.", "Quy tắc này áp dụng cho field, không áp dụng cho biến local.", 1);
mcq("OOP-05-XayDungLop", "Trong static main, gọi trực tiếp increase() là phương thức instance mà không có đối tượng. Kết quả?", ["Gọi được", "Lỗi biên dịch", "In giá trị mặc định", "Lỗi chỉ khi chạy"], 1, "Ngữ cảnh static không có this nên cần một đối tượng để gọi phương thức instance.", "static thuộc lớp, instance thuộc đối tượng.");
mcq("OOP-05-XayDungLop", "Một field static counter được tăng trong mỗi constructor. Hai đối tượng mới dùng counter như thế nào?", ["Mỗi đối tượng có counter riêng", "Cùng chia sẻ một counter", "counter luôn bằng 0", "Không thể truy cập trong constructor"], 1, "Field static thuộc lớp và được chia sẻ bởi mọi thể hiện.", "static chỉ có một bản cho mỗi class loader.", 1);
mcq("OOP-07-KyThuatKeThua", "Điều gì quyết định hai phương thức có overload hợp lệ?", ["Khác kiểu trả về", "Khác danh sách tham số", "Khác tên biến local", "Khác mức truy cập בלבד"], 1, "Overload được phân biệt bằng tên cùng danh sách tham số khác nhau; kiểu trả về không đủ.", "Xét chữ ký phương thức.");
mcq("OOP-07-KyThuatKeThua", "Hai khai báo method(int... a) và method(int[] a) trong cùng lớp có hợp lệ không?", ["Có, là overload", "Không, cùng chữ ký sau biên dịch", "Có nếu khác mức truy cập", "Chỉ hợp lệ trong abstract class"], 1, "Varargs int... được biểu diễn như int[] nên hai khai báo trùng chữ ký.", "Varargs được biên dịch thành mảng.");
mcq("OOP-02-JavaUML", "Java đánh giá toán hạng của biểu thức số học theo thứ tự nào?", ["Phải sang trái", "Trái sang phải", "Ngẫu nhiên", "Theo giá trị lớn trước"], 1, "Các toán hạng được đánh giá từ trái sang phải, dù độ ưu tiên vẫn quyết định cách nhóm phép toán.", "Tách thứ tự đánh giá khỏi độ ưu tiên toán tử.", 2);
mcq("OOP-04-KhoiTaoDT", "Khai báo void A() trong lớp A là gì?", ["Constructor", "Phương thức instance tên A", "Destructor", "Khối static"], 1, "Có kiểu trả về void nên đây là phương thức, không phải constructor.", "Constructor không khai báo kiểu trả về.", 1);
mcq("OOP-04-KhoiTaoDT", "A() gọi this(10), rồi lần lượt in 1 và 2. Sau đó phương thức void A() in 4 và 3. new A().A() in gì?", ["1 2 4 3", "2 1 3 4", "1 4 2 3", "Chỉ 1 2"], 0, "Constructor A(int) in 1, A() in 2; lời gọi phương thức A() tiếp tục in 4 rồi 3.", "Phân biệt constructor A() và phương thức void A().");
mcq("OOP-07-KyThuatKeThua", "Chuỗi lời gọi overload method(\"JAVA\") cuối cùng nối bao nhiêu lần từ JAVA nếu các tham số lần lượt là s1, s2=s1+s1, s3=s1+s2?", ["3 lần", "4 lần", "5 lần", "6 lần"], 3, "Kết quả s1+s2+s3 gồm 1 + 2 + 3 = 6 lần chuỗi JAVA.", "Đếm số bản sao trong từng tham số.");
mcq("OOP-03-TruuTuongDongGoi", "Setter mang lại lợi ích nào so với field public?", ["Luôn chạy nhanh hơn", "Có thể kiểm tra dữ liệu trước khi gán", "Cho phép đa kế thừa", "Tự động lưu database"], 1, "Setter tạo điểm kiểm soát để kiểm tra và bảo vệ bất biến của đối tượng.", "Đóng gói là kiểm soát truy cập trạng thái.", 1);
mcq("OOP-03-TruuTuongDongGoi", "Thành phần nào nên mô tả dịch vụ lớp cung cấp mà không buộc người dùng biết cài đặt?", ["Giao diện công khai", "Biến local", "Bytecode riêng", "Stack frame"], 0, "Giao diện công khai là hợp đồng sử dụng; chi tiết cài đặt được che giấu.", "Tách what khỏi how.", 1);
mcq("OOP-06-KetTapKeThua", "Lớp OTo chứa một field DongCo. Quan hệ phù hợp nhất giữa OTo và DongCo là gì?", ["Kế thừa", "Kết tập/bao chứa", "Ghi đè", "Nạp chồng"], 1, "OTo có một DongCo thay vì là một DongCo, nên đây là quan hệ has-a.", "Phân biệt is-a và has-a.");
mcq("OOP-06-KetTapKeThua", "OToTai extends OTo và OTo extends PhuongTien. Quan hệ giữa OToTai và PhuongTien là gì?", ["Không liên quan", "Kế thừa gián tiếp", "Chỉ kết tập", "Chỉ phụ thuộc"], 1, "Kế thừa có tính bắc cầu: OToTai là một PhuongTien thông qua OTo.", "Theo chuỗi extends.");
mcq("OOP-06-KetTapKeThua", "Java cho phép một lớp thực hiện bao nhiêu interface?", ["Tối đa một", "Tối đa hai", "Nhiều interface", "Không interface nào"], 2, "Một lớp có thể implements nhiều interface dù chỉ extends trực tiếp một lớp.", "Phân biệt đa kế thừa kiểu và đa kế thừa lớp.", 1);
mcq("OOP-07-KyThuatKeThua", "Điều gì xảy ra với new AbstractShape() nếu AbstractShape là abstract class?", ["Tạo đối tượng bình thường", "Lỗi biên dịch", "Trả về null", "Chỉ cảnh báo"], 1, "Abstract class không thể được khởi tạo trực tiếp.", "Cần một lớp cụ thể hoàn thiện phương thức abstract.", 1);
mcq("OOP-07-KyThuatKeThua", "Field khai báo trong interface mặc định có modifier nào?", ["private final", "public static final", "protected static", "public volatile"], 1, "Mọi field của interface ngầm là public static final.", "Field interface là hằng cấp kiểu.", 1);
mcq("OOP-06-KetTapKeThua", "Cho A a = new B(); cả A và B đều khai báo int i, lần lượt 10 và 20. a.i bằng bao nhiêu?", ["10", "20", "Lỗi biên dịch", "Phụ thuộc constructor"], 0, "Field được phân giải theo kiểu tham chiếu A, không dispatch động.", "Dynamic dispatch áp dụng cho phương thức instance, không cho field.");
mcq("OOP-08-DaHinh", "Cho A a = new B(); B override method(). Lời gọi a.method() chọn phiên bản nào?", ["A.method luôn luôn", "B.method theo đối tượng thực", "Cả hai cùng chạy", "Lỗi vì khác kiểu"], 1, "Phương thức instance override được dispatch động theo kiểu thực B.", "So sánh với cách truy cập field.", 2, finalExam);
mcq("OOP-08-DaHinh", "Phép gán Person p = new Manager(); được gọi là gì?", ["Downcast", "Upcast", "Overload", "Unboxing"], 1, "Tham chiếu lớp cha trỏ tới đối tượng lớp con là upcast an toàn.", "Đi từ kiểu cụ thể lên kiểu tổng quát.", 1, finalExam);
mcq("OOP-08-DaHinh", "Person p = new Employee(); sau đó Manager m = (Manager) p;. Điều gì xảy ra?", ["Luôn thành công", "Lỗi biên dịch", "ClassCastException khi chạy", "m nhận null"], 2, "Cast qua biên dịch nhưng đối tượng thực là Employee, không phải Manager.", "Downcast phải phù hợp kiểu thực.", 2, finalExam);

tf("OOP-05-XayDungLop", "Xét các nhận định về modifier và thành viên lớp:", [
  ["Field có thể khai báo final.", true, "final ngăn field bị gán lại sau khi đã khởi tạo."],
  ["abstract là modifier hợp lệ cho mọi field.", false, "abstract áp dụng cho lớp và phương thức, không áp dụng cho field."],
  ["Một thành viên public có thể được truy cập từ package khác nếu lớp chứa nó cũng truy cập được.", true, "public là mức truy cập rộng nhất."],
  ["Thành viên private được truy cập trực tiếp từ mọi lớp cùng package.", false, "private chỉ truy cập trực tiếp trong chính lớp khai báo."]
], "Đối chiếu phạm vi truy cập và nơi từng modifier được phép xuất hiện.");

tf("OOP-03-TruuTuongDongGoi", "Xét các nhận định về đóng gói:", [
  ["Đặt field private giúp hạn chế thay đổi trạng thái tùy tiện.", true, "Lớp kiểm soát quyền đọc và ghi trạng thái."],
  ["Setter có thể kiểm tra tính hợp lệ của dữ liệu.", true, "Setter là điểm thích hợp để áp dụng validation."],
  ["Đóng gói đảm bảo chương trình luôn chạy nhanh hơn.", false, "Đây là lợi ích thiết kế, không phải cam kết hiệu năng."],
  ["Có thể thay đổi cài đặt bên trong mà giữ ổn định giao diện công khai.", true, "Mã sử dụng lớp chỉ phụ thuộc hợp đồng công khai."]
], "Tập trung vào bảo vệ trạng thái và giảm phụ thuộc.");

tf("OOP-04-KhoiTaoDT", "Xét các nhận định về constructor:", [
  ["Constructor có cùng tên lớp và không có kiểu trả về.", true, "Đó là cú pháp nhận diện constructor."],
  ["Constructor được kế thừa như phương thức instance.", false, "Constructor không được kế thừa."],
  ["Constructor có thể được overload.", true, "Các constructor có thể khác danh sách tham số."],
  ["void ClassName() là constructor hợp lệ.", false, "Có void nên đó là phương thức."]
], "Kiểm tra tên, kiểu trả về và khả năng kế thừa.");

tf("OOP-04-KhoiTaoDT", "Xét constructor mặc định do trình biên dịch cung cấp:", [
  ["Chỉ được sinh khi lớp không khai báo constructor nào.", true, "Một constructor tự viết bất kỳ sẽ ngăn việc sinh mặc định."],
  ["Luôn có danh sách tham số rỗng.", true, "Constructor mặc định không nhận tham số."],
  ["Ngầm gọi super().", true, "Lời gọi constructor cha không tham số được chèn ở đầu."],
  ["Vẫn được sinh khi lớp đã có constructor nhận int.", false, "Khi đã có constructor tự viết, trình biên dịch không sinh thêm."]
], "Phân biệt constructor mặc định với constructor không tham số tự viết.");

tf("OOP-04-KhoiTaoDT", "Xét các lời gọi this(...) và super(...) trong constructor:", [
  ["this(...) gọi constructor khác của cùng lớp.", true, "this(...) chuyển tới một overload trong cùng lớp."],
  ["super(...) gọi constructor lớp cha.", true, "super(...) khởi tạo phần lớp cha."],
  ["Có thể đặt this(...) sau một câu lệnh gán field.", false, "this(...) phải là câu lệnh đầu tiên."],
  ["Một constructor có thể gọi trực tiếp cả this(...) và super(...).", false, "Cả hai đều phải đứng đầu nên chỉ chọn một; chuỗi this cuối cùng sẽ gọi super."]
], "Cả this(...) và super(...) đều chịu quy tắc câu lệnh đầu tiên.");

tf("OOP-07-KyThuatKeThua", "Xét nạp chồng phương thức:", [
  ["Các overload có cùng tên và khác danh sách tham số.", true, "Tham số giúp trình biên dịch chọn phương thức."],
  ["Chỉ đổi kiểu trả về là đủ để overload.", false, "Kiểu trả về không phân biệt chữ ký overload."],
  ["Một overload có thể static và overload khác là instance nếu tham số khác nhau.", true, "static không ngăn overload khi chữ ký tham số khác."],
  ["int... và int[] tạo hai overload khác nhau.", false, "Varargs được biểu diễn bằng mảng và hai chữ ký trùng nhau."]
], "Xét chữ ký sau khi varargs được chuyển thành mảng.");

tf("OOP-07-KyThuatKeThua", "Xét ghi đè phương thức:", [
  ["Phương thức lớp con phải có chữ ký tương ứng phương thức cha.", true, "Override thay thế cùng một hợp đồng phương thức."],
  ["Lớp con có thể giảm public xuống private.", false, "Override không được thu hẹp quyền truy cập."],
  ["Kiểu trả về có thể là kiểu con tương thích.", true, "Java hỗ trợ covariant return type."],
  ["@Override giúp trình biên dịch phát hiện sai chữ ký.", true, "Annotation yêu cầu phương thức thực sự override hoặc implement."]
], "Override phải giữ hợp đồng truy cập và kiểu.");

tf("OOP-07-KyThuatKeThua", "Xét private, static và final trong kế thừa:", [
  ["Phương thức final không thể bị override.", true, "final khóa cài đặt ở lớp cha."],
  ["Phương thức private được override động.", false, "private không được lớp con nhìn thấy để override."],
  ["Phương thức static bị che khuất thay vì override động.", true, "Static method được phân giải theo kiểu tham chiếu."],
  ["Constructor có thể bị override.", false, "Constructor không được kế thừa."]
], "Không phải mọi thành viên cùng tên ở lớp con đều là override.");

tf("OOP-06-KetTapKeThua", "Xét kế thừa lớp trong Java:", [
  ["Một lớp chỉ extends trực tiếp một lớp cha.", true, "Java dùng đơn kế thừa lớp."],
  ["Kế thừa biểu diễn quan hệ is-a.", true, "Đối tượng lớp con cũng là một đối tượng của lớp cha."],
  ["Lớp con truy cập trực tiếp mọi field private của lớp cha.", false, "private chỉ truy cập trong lớp khai báo."],
  ["Lớp con thừa hưởng các phương thức public không bị chặn bởi quy tắc khác.", true, "Public method là phần giao diện được kế thừa."]
], "Phân biệt thành viên tồn tại trong đối tượng với quyền truy cập trực tiếp.");

tf("OOP-06-KetTapKeThua", "Xét quan hệ has-a và vòng đời đối tượng:", [
  ["Một field DongCo trong OTo biểu diễn quan hệ has-a.", true, "OTo chứa hoặc tham chiếu tới DongCo."],
  ["Has-a luôn đồng nghĩa với extends.", false, "extends biểu diễn is-a."],
  ["Composition thường ràng buộc vòng đời thành phần chặt hơn aggregation.", true, "Thành phần composition thường thuộc sở hữu toàn phần."],
  ["Aggregation và inheritance là cùng một quan hệ UML.", false, "Chúng có ý nghĩa và ký hiệu khác nhau."]
], "Hỏi đối tượng là một loại khác hay chỉ chứa đối tượng khác.");

tf("OOP-07-KyThuatKeThua", "Xét abstract class:", [
  ["Abstract class có thể có constructor.", true, "Constructor khởi tạo phần trạng thái khi lớp con được tạo."],
  ["Abstract class có thể chứa phương thức concrete.", true, "Không bắt buộc mọi phương thức đều abstract."],
  ["Có thể new trực tiếp abstract class.", false, "Abstract class chưa phải kiểu cụ thể để khởi tạo."],
  ["Lớp concrete phải hoàn thiện các phương thức abstract còn thiếu.", true, "Nếu không, chính lớp đó cũng phải abstract."]
], "Abstract class vẫn là lớp, chỉ bị cấm khởi tạo trực tiếp.");

tf("OOP-07-KyThuatKeThua", "Xét interface Java:", [
  ["Một lớp có thể implements nhiều interface.", true, "Java hỗ trợ nhiều hợp đồng interface."],
  ["Field interface ngầm là public static final.", true, "Field interface là hằng cấp kiểu."],
  ["Interface có constructor để tạo đối tượng.", false, "Interface không được khởi tạo."],
  ["Một interface có thể extends interface khác.", true, "Interface hỗ trợ kế thừa interface."]
], "Interface mô tả hợp đồng và không trực tiếp tạo đối tượng.");

tf("OOP-02-JavaUML", "Xét cơ chế truyền tham số trong Java:", [
  ["Tham số primitive nhận bản sao giá trị.", true, "Thay đổi tham số không đổi biến primitive bên gọi."],
  ["Tham số object nhận bản sao của tham chiếu.", true, "Hai bản sao tham chiếu có thể trỏ cùng đối tượng."],
  ["Gán tham số object sang đối tượng mới làm biến bên gọi đổi theo.", false, "Chỉ bản sao tham chiếu cục bộ bị gán lại."],
  ["Sửa field của đối tượng qua tham số có thể được bên gọi quan sát.", true, "Cả hai tham chiếu cùng trỏ tới đối tượng đó."]
], "Java luôn pass-by-value, kể cả giá trị được sao chép là một tham chiếu.");

tf("OOP-02-JavaUML", "Xét String và wrapper:", [
  ["== trên hai String so sánh tham chiếu.", true, "Nội dung nên so sánh bằng equals."],
  ["new String(\"x\") luôn buộc biến trỏ tới đối tượng mới.", true, "Biểu thức new tạo một đối tượng String mới."],
  ["Integer có thể được unbox khi so sánh với int.", true, "Java chuyển wrapper thành primitive trong ngữ cảnh phù hợp."],
  ["Mọi Integer cùng giá trị luôn có cùng tham chiếu.", false, "Điều này không được đảm bảo, đặc biệt với new hoặc ngoài cache."]
], "Tách nội dung, tham chiếu, boxing và unboxing.");

tf("OOP-05-XayDungLop", "Xét thành viên static và instance:", [
  ["Field static được chia sẻ giữa các đối tượng.", true, "Field thuộc lớp chứ không thuộc từng instance."],
  ["Phương thức static có this.", false, "Không có instance ngầm trong ngữ cảnh static."],
  ["Phương thức instance có thể đọc field static.", true, "Thành viên static vẫn truy cập được từ mã của lớp."],
  ["Có thể gọi trực tiếp phương thức instance từ main mà không có đối tượng.", false, "Cần một receiver instance."]
], "Xác định thành viên thuộc lớp hay thuộc đối tượng.");

tf("OOP-02-JavaUML", "Xét các quan hệ và ký hiệu cơ bản trong UML lớp:", [
  ["Kế thừa thường dùng mũi tên tam giác rỗng hướng tới lớp cha.", true, "Đó là ký hiệu generalization."],
  ["Multiplicity 1..* nghĩa là ít nhất một.", true, "Cận dưới là 1 và cận trên không giới hạn."],
  ["Composition dùng hình thoi đặc ở phía whole.", true, "Hình thoi đặc biểu diễn sở hữu vòng đời chặt."],
  ["Private thường ký hiệu bằng dấu +.", false, "Dấu - là private; dấu + là public."]
], "Nhớ generalization, multiplicity, composition và visibility.");

tf("OOP-04-KhoiTaoDT", "Xét quá trình tạo và thu hồi đối tượng Java:", [
  ["new cấp phát và khởi tạo đối tượng.", true, "Constructor chạy trong quá trình tạo đối tượng."],
  ["Biến tham chiếu chứa toàn bộ dữ liệu đối tượng.", false, "Biến giữ tham chiếu tới đối tượng."],
  ["Garbage collector có thể thu hồi đối tượng không còn reachable.", true, "Khả năng reachability quyết định đối tượng đủ điều kiện thu gom."],
  ["Lập trình viên phải gọi destructor cho mọi đối tượng.", false, "Java không có destructor theo mô hình C++."]
], "Phân biệt tham chiếu, đối tượng và quản lý bộ nhớ tự động.");

tf("OOP-08-DaHinh", "Xét đa hình và ép kiểu:", [
  ["Tham chiếu lớp cha có thể trỏ tới đối tượng lớp con.", true, "Đây là upcast."],
  ["Override instance được chọn theo kiểu thực khi chạy.", true, "Dynamic dispatch dùng lớp thực của đối tượng."],
  ["Downcast luôn an toàn nếu code biên dịch.", false, "Có thể phát sinh ClassCastException."],
  ["Field bị che khuất được chọn động như method override.", false, "Field được phân giải theo kiểu tham chiếu."]
], "Phân biệt dispatch phương thức, truy cập field và cast.", 2, finalExam);

tf("OOP-10-Exception", "Xét xử lý ngoại lệ trong Java:", [
  ["finally thường chạy dù có ngoại lệ.", true, "finally dành cho công việc dọn dẹp sau try/catch."],
  ["Checked exception phải được catch hoặc khai báo throws.", true, "Trình biên dịch kiểm tra checked exception."],
  ["RuntimeException luôn bắt buộc khai báo throws.", false, "Unchecked exception không có yêu cầu đó."],
  ["catch giúp tách mã xử lý lỗi khỏi mã nghiệp vụ trong try.", true, "Đây là lợi ích của cơ chế exception."]
], "Phân biệt checked, unchecked và vai trò finally.", 2, finalExam);

tf("OOP-09-Generic", "Xét generic trong Java:", [
  ["Có thể khai báo generic class.", true, "Ví dụ class Box<T>."],
  ["Có thể khai báo generic method.", true, "Type parameter có thể thuộc riêng phương thức."],
  ["Một lớp chỉ được có một type parameter.", false, "Có thể khai báo nhiều tham số kiểu như Map<K,V>."],
  ["Có thể ràng buộc T extends Person.", true, "Upper bound giới hạn kiểu được chấp nhận."]
], "Generic hỗ trợ nhiều type parameter và bound.", 2, finalExam);

const expected = 60;
if (questions.length !== expected) throw new Error(`Expected ${expected} questions, got ${questions.length}`);

const output = process.argv[2] || "data/samples/oop_source_bank_60.json";
fs.writeFileSync(output, JSON.stringify({
  source: "PROJECT/data/OOP Tests (OOP_20202, OOP_test1, Test 1, Test 2, final exams)",
  count: questions.length,
  // ID cố định (oop-src-01…) để sửa câu bằng cách nhập lại file mà không tạo câu trùng.
  // Chỉ thêm câu mới vào CUỐI danh sách, không chèn vào giữa, để ID của câu cũ không đổi.
  questions: questions.map((question, index) => ({ id: `oop-src-${String(index + 1).padStart(2, "0")}`, ...question }))
}, null, 2) + "\n");
console.log(`Wrote ${questions.length} questions to ${output}`);
