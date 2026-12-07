## Bài 11. Lập trình giao diện đồ họa với JavaFX

Bài 11 giới thiệu cách xây dựng giao diện đồ họa bằng JavaFX: cấu trúc Scene Graph, các Layout Pane, mô hình xử lý sự kiện và SceneBuilder.

### Kiến trúc ứng dụng và UI controls

- Lớp chính **kế thừa `javafx.application.Application`** và ghi đè `start(Stage primaryStage)`.
- **Stage**: cửa sổ chính. **Scene**: chứa toàn bộ nội dung trình bày của một **Scene Graph** (mỗi `Scene` gắn vào duy nhất một `Stage`).
- **Node**: đối tượng đồ họa trong Scene Graph, gồm:
  - **Branch / Parent node**, như `Group`: chứa danh sách node con.
  - **Leaf node**: hình học 2D/3D như `Circle`, hoặc điều khiển UI như `Button`, `TextArea`.
- **Ba thành phần của giao diện người dùng**: **UI elements** (phần tử người dùng tương tác trực tiếp), **Layouts** (cách sắp xếp) và **Behavior** (xử lý sự kiện khi tương tác).

### Layout Pane (`javafx.scene.layout`)

Thay vì đặt tọa độ thủ công, dùng các lớp Layout kế thừa từ `Pane` để tự sắp xếp các node con.

| Layout | Cách sắp xếp |
|---|---|
| `HBox` / `VBox` | Theo hàng ngang / cột dọc |
| `FlowPane` | Liên tiếp trên một dòng, hết chỗ tự xuống dòng |
| `GridPane` | Lưới hàng và cột; phần tử nằm trên một ô hoặc nhiều ô gộp |
| `BorderPane` | 5 vùng `TOP`, `BOTTOM`, `LEFT`, `RIGHT`, `CENTER`; vùng nào trống thì vùng khác chiếm chỗ |

### Mô hình xử lý sự kiện

- **Phân loại**: **Foreground events** (tương tác trực tiếp như `MouseEvent`, `KeyEvent`, `DragEvent`) và **Background events** (do hệ điều hành, lỗi phần mềm/phần cứng, hết giờ).
- **Bốn bước xử lý**:
  1. **Target selection**: xác định *event target* (node đang focus hoặc ở vị trí chuột).
  2. **Route construction**: tạo chuỗi *event dispatch chain* từ `Stage` tới node đích.
  3. **Event capturing**: sự kiện đi từ trên xuống (root tới đích), chạy các **event filter**.
  4. **Event bubbling**: sự kiện nổi lên (đích về root), chạy các **event handler**; gọi `consume()` thì sự kiện dừng lại.

### SceneBuilder và FXML

Tách giao diện (file `.fxml`) khỏi logic nghiệp vụ (lớp **Controller** viết bằng Java); nạp giao diện bằng `FXMLLoader`. SceneBuilder là công cụ kéo thả để tạo file `.fxml`.

### Ví dụ: nút bấm và nhãn

```java
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
public class Main extends Application {
    @Override public void start(Stage stage) {
        Label nhan = new Label("Chưa nhấn nút");
        Button nut = new Button("Chào");
        nut.setOnAction(e -> nhan.setText("Xin chào JavaFX!"));
        stage.setScene(new Scene(new VBox(10, nhan, nut), 280, 120));
        stage.show();
    }
    public static void main(String[] args) { launch(args); }
}
```

Cần cài JavaFX SDK để chạy. `Stage` là cửa sổ, `Scene` chứa giao diện, `VBox` xếp thành phần theo cột, nút gọi hàm xử lý khi được nhấn.

### Lưu ý khi thi

- Thứ tự sự kiện: **capturing đi xuống, bubbling đi lên**; filter chạy ở pha capturing, handler ở pha bubbling.
- Một `Scene` chỉ gắn vào một `Stage`; một node chỉ có một cha trong Scene Graph.
- Muốn tách giao diện khỏi mã xử lý: dùng FXML + Controller.
- Chọn layout: biểu mẫu hai cột dùng `GridPane`; khung ứng dụng có thanh trên và dưới dùng `BorderPane`.
