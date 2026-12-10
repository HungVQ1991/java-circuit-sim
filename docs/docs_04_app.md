# 04 · App — JavaFX, vòng đời tài liệu và kết xuất sơ đồ

## 1. Vai trò kiến trúc và đồ thị phụ thuộc

Trong `settings.gradle.kts`, dự án `circuitsim` gồm ba module, dùng Foojay resolver 1.0.0. `build.gradle.kts` ở gốc cấu hình Java **25**, UTF-8, `-Xlint:all,-serial,-this-escape`, Maven Central, JUnit BOM 5.14.5, Jupiter và launcher chạy qua JUnit Platform. `app/build.gradle.kts` dùng `implementation(project(":core"))`, `core/build.gradle.kts` dùng `java-library` và `api(project(":engine"))` nên App thấy cả kiểu Engine. `engine/build.gradle.kts` chỉ có chú thích, nhận plugin Java từ gốc. Chiều phụ thuộc biên dịch là **:app → :core → :engine**. Bản ZIP mang mã commit `f64a26dab73e5dbcd9373598b6b9593b073daf65`. Các số dòng dưới đây tính từ 1 trong bản ZIP, tính cả chú thích. Các danh sách khai báo giữ tên và kiểu tham số, lược thân hàm và annotation. Trường của record là final, có accessor cùng tên. `final` trên tham chiếu không khóa nội dung đối tượng.

`app/build.gradle.kts` áp dụng application và `org.openjfx.javafxplugin` 0.1.0, JavaFX 25.0.5 với `javafx.controls` và `javafx.fxml`. Tên chương trình CircuitSim, mainClass `circuitsim.app.Launcher`, JVM nhận `--enable-native-access=javafx.graphics`. Chạy từ gốc bằng `./gradlew :app:run`. Tất cả kiểu ở đây thuộc `circuitsim.app`. Các lớp top-level public gồm `Launcher`, `CircuitSimApp` và ba controller FXML (`MainController`, `PalettePane`, `PropertiesPane` — để `public` cho `FXMLLoader` và Scene Builder). Các tệp bố cục `main.fxml`, `palette.fxml`, `properties.fxml` và `app.css` nằm trong `app/src/main/resources/circuitsim/app/`.

```mermaid
flowchart TD
 A[CircuitSimApp] -->|FXMLLoader: main.fxml| M[MainController]
 P[PalettePane] -->|beginPlace| C[SchematicCanvas]
 C -->|edit, preview, commit| D[Document]
 V[PropertiesPane] -->|updateComponent| D
 D -->|changed| M
 M -->|check| K[CircuitCompiler]
 M -->|run, tick| S[SimulationController]
 S -->|compile| K
 S -->|stateChanged| M
 S --> T[Snapshot]
 T --> C
 T --> V
```

Đường đọc và ghi tách biệt. Document giữ mạch đang sửa. SimulationController sở hữu phiên biên dịch từ bản sao. Canvas vẽ hình học bằng mạch đang sửa và lấy chỉ số net cho số đo từ phiên biên dịch tương ứng.

## 2. Cấu trúc dữ liệu và bất biến

| Trạng thái | Chủ sở hữu | Quy tắc |
|---|---|---|
| circuit, revision, selectedParts, selectedWires | Document | revision theo thay đổi cấu trúc, không tăng khi sửa PROPERTY hoặc SELECTION. |
| compiled, revision, latest, targetTime, problems, state | SimulationController | matches chỉ kiểm có compiled và đúng revision. FAILED có thể giữ compiled nhưng latest=null. |
| shownSnapshot, spaceDown, uiTimer, các control | MainController | So identity để tránh vẽ lại khi paused. Không dùng equality theo nội dung. |
| connectivityRevision, connectivity, zoom, pan, tool, gesture | SchematicCanvas | Cache topology gắn revision. Điểm lưới và tọa độ pixel không dùng lẫn nhau. |
| readingUpdaters, valueRefreshers | PropertiesPane | Hai danh sách callback có vòng đời bằng form đang hiển thị, xóa trong rebuild. |
| Readings, NONE | Symbols | Đối tượng đọc của lần vẽ gắn với một snapshot hoặc giá trị thiếu. |

Trong luồng chạy này, handler JavaFX, listener đồng bộ, solve, chụp snapshot và vẽ đều chạy trên JavaFX Application Thread. Không có worker, khóa, hàng đợi đổi thread hoặc kiểm tra isFxApplicationThread. `Platform.runLater` chỉ hoãn fit và focus. Một bước giải dài vẫn chặn toàn bộ giao diện. Các field final kiểu control, collection và Canvas vẫn có nội dung thay đổi. Các khai báo bên dưới cho biết tham chiếu nào có thể thay thế.

## 3. Phân tích từng tệp và phương thức

### `app/src/main/java/circuitsim/app/Launcher.java`

- L5 · `public final class Launcher`
- L6 · `private Launcher()`
- L8 · `public static void main(String[] args)`

Constructor private ngăn tạo launcher. `main` chuyển nguyên args cho Application.launch(CircuitSimApp.class,args). JavaFX quản lý start và stop.

### `app/src/main/java/circuitsim/app/Document.java`

- L13 · `final class Document`
- L14 · `enum Change`
- L20 · `interface Listener`
- L21 · `void changed(Change change, String componentId)`
- L24 · `private Circuit circuit = new Circuit()`
- L25 · `private final Set<String> selectedParts = new LinkedHashSet<>()`
- L26 · `private final Set<Wire> selectedWires = new LinkedHashSet<>()`
- L27 · `private final List<Listener> listeners = new ArrayList<>()`
- L28 · `private long revision`
- L30 · `Circuit circuit()`
- L32 · `long revision()`
- L34 · `void addListener(Listener l)`
- L36 · `private void fire(Change c, String id)`
- L40 · `void load(Circuit c)`
- L48 · `void edit(Consumer<Circuit> change)`
- L55 · `void preview(Circuit c)`
- L61 · `void commit()`
- L67 · `void updateComponent(Component updated)`
- L72 · `Set<String> selectedParts()`
- L74 · `Set<Wire> selectedWires()`
- L76 · `boolean isSelected(String id)`
- L78 · `boolean isSelected(Wire w)`
- L80 · `boolean hasSelection()`
- L82 · `void select(Set<String> parts, Set<Wire> wires)`
- L90 · `void clearSelection()`
- L92 · `Component singleSelectedPart()`
- L97 · `private void dropStaleSelection()`

`circuit` trả chính mạch sống. `revision` là long ban đầu 0. `addListener` append vào ArrayList, không khử trùng và không có remove. `fire` lặp List.copyOf(listeners) theo thứ tự. Listener thêm trong lần phát không chạy ngay trong lượt đó. Không bắt ngoại lệ hoặc chặn gọi lồng. `Listener.changed` nhận Change và ID chỉ có ý nghĩa với PROPERTY.

| Phương thức | Tác động trước khi fire | Change |
|---|---|---|
| `load` | Gán trực tiếp Circuit, xóa cả hai tập chọn, tăng revision | STRUCTURE, null |
| `edit` | Chạy Consumer tại chỗ, tăng revision, dropStaleSelection | STRUCTURE, null |
| `preview` | Thay mạch bằng tham chiếu được đưa vào, tăng revision, giữ lựa chọn cũ tạm thời | STRUCTURE, null |
| `commit` | Tăng revision, lọc lựa chọn, không sao thêm mạch | STRUCTURE, null |
| `updateComponent` | Circuit.replace bằng ID, không tăng revision | PROPERTY, updated.id() |
| `select` | Clear rồi addAll vào hai LinkedHashSet, kể cả khi tập không đổi | SELECTION, null |
| `clearSelection` | Gọi select với hai tập rỗng | SELECTION, null |

`selectedParts/selectedWires` trả Set.copyOf. Hai overload `isSelected` kiểm theo ID hoặc bằng nhau theo giá trị Wire. `hasSelection` là OR. `singleSelectedPart` cần đúng một ID, không dây và còn tìm thấy component. `dropStaleSelection` loại ID mất rồi retainAll những dây bằng giá trị với dây còn trong circuit. Không tự chọn dây mới sau reroute.

`edit` không so mạch trước/sau nên no-op vẫn tăng revision. Nếu consumer ném sau sửa một phần, revision và listener chưa được cập nhật. `updateComponent` về kỹ thuật có thể thay cả x, y, type nhưng chỉ an toàn cho thuộc tính không làm thay đổi topology. Nếu dùng cho di chuyển, cache Connectivity của canvas có thể cũ. Mọi thay đổi topology phải đi qua STRUCTURE.

### `app/src/main/java/circuitsim/app/SimulationController.java`

- L13 · `final class SimulationController`
- L14 · `enum State`
- L16 · `interface Listener`
