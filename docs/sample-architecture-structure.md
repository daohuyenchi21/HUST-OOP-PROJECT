# 🏗️ KIẾN TRÚC HƯỚNG ĐỐI TƯỢNG (OOP) – BTL MÔN LẬP TRÌNH HƯỚNG ĐỐI TƯỢNG

**Dự án:** SmartExam – Website quản lý và làm đề thi OOP (IT3100)  
**Thư mục:** `D:\Documents\hust-details\term-2026.1\OOP\PROJECT\sample-architecture-structure.md`  
**Ngôn ngữ:** Java 17 + HTML/CSS/JavaScript (frontend)  
**Mục tiêu:** Đề xuất cách áp dụng các tính chất & kỹ thuật OOP vào cấu trúc hiện tại để đạt chuẩn BTL OOP.

---

## 1. TỔ QUAN CẤU TRÚC HIỆN TẠI (từ README.md)

```
src/main/java/com/smartexam/
  model/      User, Question, Exam, Attempt...
  dao/        Truy cập SQLite và transaction
  service/    Import, Strategy sinh đề, chấm điểm, gợi ý
  web/        HttpServer, router, session cookie và handler
  util/       JSON, hash mật khẩu và validation
src/test/java/                 Unit, integration và bộ test "vàng"
public/                        8 màn hình web
data/samples/                  Dữ liệu mẫu TXT/JSON
smartexam.db                   SQLite database
```

Cấu trúc đã có phân層 (layering) cơ bản, nhưng để được đánh giá cao về **OOP** trong BTL, cần chứng minh rõ ràng 4 trụ cột: **Đóng gói (Encapsulation), Kế thừa (Inheritance), Đa hình (Polymorphism), Trừu tượng hóa (Abstraction)** kèm các **design pattern** phù hợp.

---

## 2. MAPING 4 TRỦ CỐT OOP VÀO DỰ ÁN SMARTEXAM

### 2.1. Đóng gói (Encapsulation)

**Ý nghĩa:** ĐẨN các dữ liệu bên trong class, chỉ để lộ thông qua phương thức (getter/setter), kiểm tra tính hợp lệ trước khi gán.

**Áp dụng vào SmartExam:**

| Lớp hiện tại | Trường cần private | Getter/Setter có kiểm tra |
|--------------|-------------------|---------------------------|
| `User` | `passwordHash`, `role`, `email` | `setEmail()` kiểm tra định dạng email; `setRole()` chỉ nhận `ADMIN`/`STUDENT` |
| `Question` | `content`, `options`, `correctAnswer`, `status` (`PENDING`/`APPROVED`) | `setContent()` không được để trống; `setStatus()` chỉ cho phép `PENDING → APPROVED` hoặc `APPROVED → PENDING` |
| `Exam` | `title`, `durationMinutes`, `questionList`, `status` | `setDurationMinutes()` phải > 0 và ≤ 180 phút |
| `Attempt` | `score`, `submittedAt`, `answers` | `setScore()` chỉ được gán 1 lần khi chấm xong, không được sửa sau đó |

**Ví dụ mã:**

```java
public class User {
    private String id;
    private String username;
    private String passwordHash;  // không public
    private Role role;            // enum Role { ADMIN, STUDENT }
    private LocalDateTime createdAt;

    public User(String username, String rawPassword, Role role) {
        this.username = validateUsername(username);
        this.passwordHash = PasswordUtil.hash(rawPassword);
        this.role = role;
        this.createdAt = LocalDateTime.now();
    }

    public boolean checkPassword(String rawPassword) {
        return PasswordUtil.verify(rawPassword, this.passwordHash);
    }

    // Không có setter cho passwordHash từ bên ngoài
    public Role getRole() { return role; }
    public String getUsername() { return username; }
}
```

---

### 2.2. Kế thừa (Inheritance)

**Ý nghĩa:** Tạo phân cấp class để tái utilizes code và thể hiện quan hệ "là một" (is-a).

**Áp dụng vào SmartExam:**

```
┌─────────────────────┐
│      Person         │  ← Lớp cơ sở (abstract hoặc concrete)
│ - id: String        │
│ - username: String  │
│ - email: String     │
└──────────┬──────────┘
           │ is-a
┌──────────▼──────────┐       ┌─────────────────────┐
│      Admin          │       │     Student         │
│ + manageQuestions() │       │ + takeExam(Exam)    │
│ + publishExam()     │       │ + viewResult()      │
└─────────────────────┘       └─────────────────────┘
```

**Ví dụ mã:**

```java
public abstract class Person {
    protected String id;
    protected String username;
    protected String email;

    public Person(String id, String username, String email) { ... }
    public abstract boolean canAccessBank();  // abstract method
}

public class Admin extends Person {
    public Admin(String id, String username, String email) {
        super(id, username, email);
    }

    @Override
    public boolean canAccessBank() {
        return true;
    }
}

public class Student extends Person {
    private String studentCode;

    public Student(String id, String username, String email, String studentCode) {
        super(id, username, email);
        this.studentCode = studentCode;
    }

    @Override
    public boolean canAccessBank() {
        return false;
    }
}
```

**Kế thừa nữa đối với câu hỏi:**

```
┌─────────────────────┐
│      Question       │  ← abstract
│ - id: String        │
│ - content: String   │
│ - score: double     │
└──────────┬──────────┘
           │
┌──────────▼──────────┐       ┌─────────────────────────────┐
│ MultipleChoiceQuestion│       │   TrueFalseQuestion         │
│ - options: String[]   │       │   (không cần mảng options)  │
│ - correctIndex: int   │       │ - correctAnswer: boolean    │
└─────────────────────┘       └─────────────────────────────┘
```

---

### 2.3. Đa hình (Polymorphism)

**Ý nghĩa:** Một interface/phương thức có nhiều hình thức triển khai tùy theo loại đối tượng.

**Áp dụng vào SmartExam:**

#### a) Chấm điểm đa hình theo loại câu hỏi

```java
public abstract class Question {
    public abstract double calculateScore(String userAnswer);
    public abstract boolean isAnswerCorrect(String userAnswer);
}

public class MultipleChoiceQuestion extends Question {
    @Override
    public double calculateScore(String userAnswer) {
        // Logic chấm MCQ: đúng thì cộng điểm, sai thì 0 (hoặc trừ điểm tùy quy định)
    }
}

public class TrueFalseQuestion extends Question {
    @Override
    public double calculateScore(String userAnswer) {
        // Logic chấm Đúng/Sai
    }
}
```

Khi chấm bài, `AttemptService` không cần biết câu hỏi là loại nào, chỉ gọi `question.calculateScore(answer)` → Java tự động dispatch đến đúng phương thức của lớp con.

#### b) Xử lý nhập câu hỏi đa hình (TXT vs JSON)

```java
public interface QuestionImporter {
    List<Question> importFrom(Path file) throws ImportException;
}

public class TxtQuestionImporter implements QuestionImporter { ... }
public class JsonQuestionImporter implements QuestionImporter { ... }

// Sử dụng:
QuestionImporter importer = importerFactory.create(fileExtension);
List<Question> questions = importer.importFrom(path);
```

---

### 2.4. Trừu tượng hóa (Abstraction)

**Ý nghĩa:** ĐẨN chi tiết triển khai, chỉ để lộ các thao tác cần thiết thông qua abstract class hoặc interface.

**Áp dụng vào SmartExam:**

| Trừu tượng (Interface/Abstract) | Triển khai cụ thể |
|--------------------------------|-------------------|
| `QuestionDao` | `SqliteQuestionDao`, `MockQuestionDao` (dùng cho test) |
| `ExamGeneratorStrategy` | `RandomStrategy`, `TopicBasedStrategy`, `DifficultyBalancedStrategy` |
| `PasswordEncoder` | `BCryptPasswordEncoder`, `Sha256PasswordEncoder` |
| `SessionStore` | `InMemorySessionStore`, `RedisSessionStore` (nâng cấp sau) |

**Ví dụ:**

```java
public interface QuestionDao {
    List<Question> findApprovedByCourse(String courseCode);
    void save(Question question);
    void updateStatus(String questionId, QuestionStatus status);
}

public class SqliteQuestionDao implements QuestionDao {
    // Triển khai truy vấn SQLite thực tế
}

public class MockQuestionDao implements QuestionDao {
    // Dùng trong JUnit test, không cần database thật
}
```

---

## 3. CÁC DESIGN PATTERN ĐỀ XUẤT CHO BTL OOP

Dưới đây là các pattern nên áp dụng vào SmartExam để thể hiện kỹ năng OOP cao:

| Pattern | Vai trò trong dự án | Lớp tham gia |
|---------|-------------------|--------------|
| **DAO (Data Access Object)** | Trừu tượng hóa truy cập database | `QuestionDao`, `UserDao`, `ExamDao`, `AttemptDao` |
| **Strategy** | Chọn thuật toán sinh đề, chấm điểm, mã hóa mật khẩu | `ExamGenerationStrategy`, `ScoringStrategy`, `PasswordEncoder` |
| **Factory** | Tạo đối tượng câu hỏi, importer, validator | `QuestionFactory`, `ImporterFactory` |
| **Singleton** | Quản lý kết nối database, config ứng dụng | `DatabaseConnection`, `AppConfig` |
| **Observer** | Thông báo khi đề được công bố hoặc kết quả được chấm xong | `ExamPublisher`, `AttemptListener` |
| **Command**| Đóng gói thao tác admin (duyệt câu, xóa đề) thành đối tượng | `ApproveQuestionCommand`, `DeleteExamCommand` |
| **Decorator** | Thêm tính năng cho câu hỏi (hint, giải thích, thời gian làm) | `HintedQuestion`, `TimedQuestion` |

### Ví dụ: Strategy sinh đề (Exam Generation Strategy)

```java
public interface ExamGenerationStrategy {
    List<Question> generate(List<Question> bank, int numQuestions, Set<String> topics);
}

public class RandomStrategy implements ExamGenerationStrategy {
    @Override
    public List<Question> generate(List<Question> bank, int numQuestions, Set<String> topics) {
        // Chọn ngẫu nhiên numQuestions câu từ bank
    }
}

public class TopicBalancedStrategy implements ExamGenerationStrategy {
    @Override
    public List<Question> generate(List<Question> bank, int numQuestions, Set<String> topics) {
        // Phân đều số câu theo từng topic (vd: 65% MCQ, 35% T/F)
    }
}

// ExamService không biết chi tiết chiến lược, chỉ gọi generate()
public class ExamService {
    private final ExamGenerationStrategy strategy;

    public ExamService(ExamGenerationStrategy strategy) {
        this.strategy = strategy;
    }

    public Exam createExam(String title, int numQuestions, Set<String> topics) {
        List<Question> questions = strategy.generate(questionDao.findAll(), numQuestions, topics);
        return new Exam(title, questions);
    }
}
```

---

## 4. ĐỀ XUẤT TÁCH RÀNG VÀ THỦ THUẬT OOP (Refactoring Roadmap)

### Bước 1: Xây dựng hệ thống lớp Model (Domain Layer)

```
model/
  ├── User.java                  (abstract hoặc concrete)
  ├── Admin extends User
  ├── Student extends User
  ├── Role.java                  (enum: ADMIN, STUDENT)
  ├── Question.java              (abstract)
  ├── MultipleChoiceQuestion extends Question
  ├── TrueFalseQuestion extends Question
  ├── Exam.java
  ├── Attempt.java
  ├── Answer.java                (câu trả lời của một học sinh)
  ├── QuestionStatus.java        (enum: PENDING, APPROVED, REJECTED)
  └── ExamStatus.java            (enum: DRAFT, PUBLISHED, CLOSED)
```

**Quy tắc:** Tất cả trường đều `private`, có constructor đầy đủ, getter công khai, setter có validation.

### Bước 2: Xây dựng DAO Layer

```
dao/
  ├── QuestionDao.java           (interface)
  ├── SqliteQuestionDao.java
  ├── UserDao.java               (interface)
  ├── SqliteUserDao.java
  ├── ExamDao.java               (interface)
  ├── SqliteExamDao.java
  ├── AttemptDao.java            (interface)
  └── SqliteAttemptDao.java
```

**Quy tắc:** Không để SQL và JDBC nằm trong `service` hoặc `web`. Tất cả truy cập DB phải qua DAO.

### Bước 3: Xây dựng Service Layer (Business Logic)

```
service/
  ├── ExamService.java
  ├── QuestionService.java
  ├── AuthService.java
  ├── AttemptService.java
  ├── ExamGenerationStrategy.java (interface)
  ├── RandomStrategy.java
  ├── TopicBalancedStrategy.java
  └── ScoringService.java
```

**Quy tắc:** Service chứa nghiệp vụ, DAO chỉ truy xuất dữ liệu. Web handler chỉ gọi Service.

### Bước 4: Xử lý ngoại lệ theo OOP

Thay vì in lỗi ra console, hãy tạo các lớp exception riêng:

```java
public class ExamException extends Exception { ... }
public class QuestionNotFoundException extends ExamException { ... }
public class UnauthorizedAccessException extends ExamException { ... }
public class InvalidAnswerException extends ExamException { ... }
```

---

## 5. MẪU CẤU TRÚC THƯ MỤC SAU KHI ÁP DỤNG OOP (đề xuất)

```
src/main/java/com/smartexam/
  model/
    User.java
    Admin.java
    Student.java
    Role.java
    Question.java
    MultipleChoiceQuestion.java
    TrueFalseQuestion.java
    Exam.java
    Attempt.java
    Answer.java
    QuestionStatus.java
    ExamStatus.java
  dao/
    QuestionDao.java
    SqliteQuestionDao.java
    UserDao.java
    SqliteUserDao.java
    ExamDao.java
    SqliteExamDao.java
    AttemptDao.java
    SqliteAttemptDao.java
    DatabaseConnection.java      (Singleton)
  service/
    ExamService.java
    QuestionService.java
    AuthService.java
    AttemptService.java
    ScoringService.java
    strategy/
      ExamGenerationStrategy.java
      RandomStrategy.java
      TopicBalancedStrategy.java
      DifficultyBalancedStrategy.java
  web/
    HttpServer.java
    router/
      Route.java
      Router.java
    handler/
      LoginHandler.java
      ExamHandler.java
      QuestionHandler.java
      AttemptHandler.java
    middleware/
      AuthMiddleware.java
      RoleMiddleware.java
  util/
    PasswordEncoder.java         (interface)
    BcryptPasswordEncoder.java
    JsonUtil.java
    ValidationUtil.java
  exception/
    ExamException.java
    QuestionNotFoundException.java
    UnauthorizedAccessException.java
```

---

## 6. CHECKLIST ĐÁNH GIÁ BTL OOP

Khi nộp BTL, sinh viên có thể tự kiểm tra với danh sách sau:

| Tiêu chí | Có/Không | Ghi chú |
|----------|----------|---------|
| Có ít nhất 3 cấp kế thừa (ví dụ: `Person → User → Admin/Student`) | | |
| Có ít nhất 2 abstract class hoặc interface (`QuestionDao`, `ExamGenerationStrategy`) | | |
| Có quá-load (overloading) hoặc ghi đè (overriding) rõ ràng | | `@Override` được sử dụng |
| Tất cả trường dữ liệu nhạy cảm là `private` | | Có getter/setter hợp lý |
| Có áp dụng ít nhất 2 design pattern (DAO, Strategy, Factory...) | | |
| Có xử lý ngoại lệ bằng các lớp custom exception | | Không để `Exception` chung chung |
| Có unit test cho các lớp OOP (JUnit) | | `src/test/java/` |
| Phân tách rõ Model – DAO – Service – Web | | Không viết SQL trong handler |
| Có dokumentation mô tả thiết kế OOP | | File này hoặc `DESIGN.md` |

---

## 7. LỢI ÍCH KHI ÁP DỤNG OOP VÀO SMARTEXAM

1. **Dễ mở rộng:** Thêm loại câu hỏi mới (ví dụ: Tự luận) chỉ cần tạo lớp mới kế thừa `Question`, không sửa code cũ (Open/Closed Principle).
2. **Dễ kiểm thử:** Dùng `MockQuestionDao` thay `SqliteQuestionDao` trong JUnit test, không cần database thật.
3. **Bảo mật cao:** Mật khẩu không bao giờ được để public; quyền truy cập được kiểm tra trong lớp `User` và middleware.
4. **Không dính liền (Loose coupling):** Service không phụ thuộc vào implementation của DAO, chỉ phụ thuộc vào interface.
5. **Đẹp code, dễ bảo trì:** Mỗi class có trách nhiệm duy nhất (Single Responsibility Principle).

---

> **Hiện trạng so với đề xuất (2026-12-04):** phần lớn tài liệu này là đề xuất thiết kế. Trong mã nguồn thực tế: `User` trừu tượng với `Admin`/`Student`
> và `Question` trừu tượng với `MultipleChoiceQuestion`/`TrueFalseQuestion` (đa hình khi chấm điểm) đã có; **Strategy** sinh đề là `ExamGenerator` với
> `RandomExamGenerator`, `TopicExamGenerator`, `BalancedExamGenerator`, `WeaknessExamGenerator`; **Factory** là `ExtractorFactory`;
> các DAO là lớp cụ thể (`QuestionDao`, `ExamDao`...) dùng chung lớp `Database` hỗ trợ hai dialect (SQLite, Postgres), nên các lớp `Sqlite*Dao`
> và interface DAO trong mục 4–5 chưa được tách. Chi tiết hiện trạng: [`plan.md`](plan.md) mục 3 và mục 12–14.

> **Lưu ý:** File `PROJECT\README.md` hiện tại là tóm tắt dùng cho người dùng cuối. File này (`sample-architecture-structure.md`) là bổ trợ về **thiết kế hướng đối tượng**, sử dụng làm tài liệu tham khảo khi phân tích, thiết kế và triển khai BTL OOP.