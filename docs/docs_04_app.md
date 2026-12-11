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
- L17 · `void stateChanged(State state, String message, List<Problem> problems)`
- L20 · `private static final long TICK_MS = 16`
- L21 · `private static final long BUDGET_NS = 8_000_000`
- L23 · `private final Listener listener`
- L24 · `private State state = State.STOPPED`
- L25 · `private CompiledCircuit compiled`
- L26 · `private Snapshot latest`
- L27 · `private long revision = -1`
- L28 · `private double targetTime`
- L29 · `private List<Problem> problems = List.of()`
- L31 · `SimulationController(Listener listener)`
- L33 · `State state()`
- L35 · `boolean isActive()`
- L37 · `Snapshot latest()`
- L39 · `CompiledCircuit compiled()`
- L41 · `boolean matches(long docRevision)`
- L43 · `void run(Circuit circuit, long docRevision)`
- L50 · `void pause()`
- L55 · `void reset(String message)`
- L63 · `void toggle(String componentId)`
- L74 · `void shutdown()`
- L76 · `void tick()`
- L102 · `private boolean ensureCompiled(Circuit circuit, long docRevision)`
- L117 · `private static SimulationException unexpected(RuntimeException e)`
- L122 · `private void fail(SimulationException e)`
- L130 · `private void setState(State s, String message)`
- L134 · `private void setState(State s, String message, List<Problem> list)`

`State` có STOPPED, RUNNING, PAUSED, FAILED. Constructor giữ Listener. `state/latest/compiled` trả trạng thái trực tiếp. `isActive` đúng cho RUNNING và PAUSED. `matches` không kiểm state hay latest. Ban đầu STOPPED, revision −1, targetTime 0, danh sách vấn đề rỗng, chưa có compiled/latest.

```mermaid
stateDiagram-v2
 [*] --> STOPPED
 STOPPED --> RUNNING: run hợp lệ
 RUNNING --> PAUSED: pause hoặc tới stopTime
 PAUSED --> RUNNING: run cùng revision
 RUNNING --> FAILED: tick hoặc toggle lỗi
 PAUSED --> FAILED: toggle lỗi
 FAILED --> STOPPED: reset hoặc biên dịch lại
 RUNNING --> STOPPED: reset
 PAUSED --> STOPPED: reset
```

- `run` bỏ qua khi đang RUNNING. `ensureCompiled` tái dùng nếu compiled khác null, revision trùng và state khác FAILED. Nếu không thì reset(null) **phát STOPPED trước**, compile(circuit.copy()). Lỗi biên dịch phát STOPPED với problems, không chạy. Thành công lưu compiled, revision, snapshot đầu và problems. Không gọi solveOperatingPoint. run gán targetTime=compiled.time() rồi phát RUNNING. Resume bỏ phần thời gian còn nợ.
- `pause` chỉ đổi từ RUNNING, giữ latest và compiled. `reset` xóa compiled/latest, revision về −1 và targetTime về 0, phát STOPPED với danh sách rỗng và thông báo tùy chọn. Không gọi lại reset trên đồ thị cũ. `shutdown` gọi reset(null).
- `toggle` chỉ chạy khi active và có compiled. Gọi compiled.toggle rồi lấy snapshot mới, kể cả khi PAUSED. Bắt SimulationException qua fail. Không tự phát stateChanged khi thành công, cũng không kiểm revision trong phương thức này.
- `setState` hai đối số chuyển tiếp danh sách cũ sang overload ba đối số. Ghi state, sao list rồi gọi Listener.stateChanged đồng bộ. `fail` xóa latest, gom culprit nếu khác null, chuyển hint null thành chuỗi rỗng, thay toàn bộ problems bằng một Problem.error, phát FAILED, giữ compiled và revision. `unexpected` biến RuntimeException thành SimulationException với culprit null.

**Ngân sách tick.** `TICK_MS = 16`, `BUDGET_NS = 8_000_000`. Nếu chưa RUNNING hoặc compiled null, trở về. Gọi $t$ là cc.time(), $h$ là timeStep, $T$ là targetTime cũ, $v$ là speed. Mỗi lần tick tính

$$
\Delta=v\frac{16}{1000},\qquad T'=\min(T+\Delta,\ t+\max(2h,4\Delta)).
$$

Nếu stopTime $s>0$ lấy thêm min với s. Đọc System.nanoTime trước vòng. Khi $t<T'-10^{-6}h$ và thời gian đã dùng dưới 8 ms, gọi cc.step() nguyên bước. Không cắt ngắn bước cuối. Sau vòng luôn chụp latest mới, kể cả không đi bước nào. Khi $s>0$ và $t\ge s-10^{-6}h$ phát PAUSED. Với h=10 µs và v=0.01, mỗi tick thêm 160 µs, thường 16 bước nếu đủ thời gian, giới hạn đuổi kịp 640 µs. Stop 25 µs có thể dừng ở 30 µs.

Ngân sách chỉ kiểm giữa các bước. Không bao gồm snapshot, vẽ, listener hay compile. `AnimationTimer.handle(now)` bỏ qua now, vì thế tốc độ thực phụ thuộc số pulse, không bù theo thời gian thực trôi qua. Hai catch của tick chỉ bao quanh vòng step, không bao quanh snapshot. Lỗi runtime ngoài vòng, trong toggle hoặc ensureCompiled không tự chuyển hết sang FAILED.

### `app/src/main/java/circuitsim/app/CircuitSimApp.java`

- L12 · `public final class CircuitSimApp extends Application`
- L13 · `private MainController controller`
- L16 · `public void start(Stage stage) throws IOException`
- L31 · `public void stop()`

`start` nạp `main.fxml` qua `FXMLLoader` (`Objects.requireNonNull(getClass().getResource("main.fxml"))`), lấy `MainController` từ `loader.getController()`, tạo `Scene` 1280×800 rồi gọi `controller.attachScene(stage, scene)`. Đặt tiêu đề `CircuitSim`, gắn `setOnCloseRequest` gọi `controller.shutdown()`, sau đó `stage.show()`. `stop()` ủy quyền cho `controller.shutdown()` nếu `controller` khác `null`. Toàn bộ logic UI và điều phối mô phỏng nằm trong `MainController`.

### `app/src/main/java/circuitsim/app/MainController.java`

- L38 · `public final class MainController`
- L39 · `private final Document doc = new Document()`
- L40 · `private SimulationController sim`
- L41 · `private SchematicCanvas canvas`
- L42 · `private Snapshot shownSnapshot`
- L43 · `private boolean spaceDown`
- L44 · `private AnimationTimer uiTimer`
- L46–L59 · Các trường `@FXML`: `runButton`, `wireButton`, `voltagesButton`, `stateLabel`, `timeLabel`, `status`, `canvasHost`, `bottomTabs`, `problemsTab`, `problems`, `palette` (`VBox`), `paletteController` (`PalettePane`), `propsScroll` (`ScrollPane`), `propertiesController` (`PropertiesPane`)
- L62 · `@FXML private void initialize()`
- L93 · `void attachScene(Stage stage, Scene scene)`
- L131 · `@FXML private void onToggleRun()`
- L136 · `@FXML private void onReset()`
- L143 · `@FXML private void onNewCircuit()`
- L152 · `@FXML private void onWireTool()`
- L158 · `@FXML private void onRotate()`
- L163 · `@FXML private void onDelete()`
- L168 · `@FXML private void onCheck()`
- L173 · `@FXML private void onToggleVoltages()`
- L178 · `@FXML private void onZoomOut()`
- L183 · `@FXML private void onZoomIn()`
- L188 · `@FXML private void onFit()`
- L192 · `private void toggleRun()`
- L201 · `private void simulationStateChanged(SimulationController.State state, String message, List<Problem> list)`
- L224 · `private void startTimers()`
- L241 · `private void documentChanged(Document.Change change, String componentId)`
- L264 · `private void showProblems(List<Problem> list)`
- L276 · `void shutdown()`
- L284 · `private static final class ProblemCell extends ListCell<Problem>`

**Khởi tạo và gắn Scene.** Bố cục cửa sổ (toolbar, `SplitPane` dọc 0.68, `SplitPane` ngang 0.16 / 0.8, `TabPane` chứa tab `Problems` không cho đóng, `ListView` có placeholder, `ScrollPane` `fitToWidth` bọc `properties.fxml`, thanh trạng thái dưới cùng) được khai báo trong `main.fxml`.

- `initialize` đặt `SplitPane.setResizableWithParent` cho `palette` và `propsScroll` là `false`, tạo `SimulationController` nối `simulationStateChanged`, tạo `SchematicCanvas(doc, sim)` rồi đặt vào `canvasHost`. Gọi `propertiesController.init(doc, sim)` và `paletteController.setOnPick(canvas::beginPlace)`. Gắn `ProblemCell` factory và lambda `selectProblem`: chọn item hoặc click đều lọc ID qua `circuit.find`, gọi `doc.select` chỉ với phần tử tồn tại và xóa chọn dây; click trả focus cho canvas. Kết nối status sink, listener đồng bộ `wireButton` với `Tool.WIRE`, và đăng ký `documentChanged`. Không gọi `check` lúc mới khởi tạo.
- Các handler `@FXML` trên toolbar nối `Run/Pause`, `Reset`, `New`, `Wire`, `Rotate`, `Delete`, `Check`, `Voltages`, `−`, `+`, `Fit`. `Check` chỉ gọi `CircuitCompiler.check` trên mạch hiện tại. `Voltages` ban đầu bật (`selected="true"` trong FXML). Zoom quanh tâm với hệ số `1.25` hay nghịch đảo. `Wire` bật vào `beginWireTool`, tắt về `selectTool`. `Run` có `minWidth="80.0"`.
- `attachScene` gắn filter `KEY_PRESSED`/`KEY_RELEASED` cho `Space` và listener mất focus trên `Stage`, gọi `startTimers()`, sau đó `Platform.runLater` để `canvas.fit()` và `canvas.requestFocus()`.

**Space là phím dùng chung.** Filter KEY_PRESSED tại Scene bỏ qua khi có shortcut, Control, Alt, Meta hoặc focus ở TextInputControl, ButtonBase, ComboBoxBase, ListView, TreeView. Shift không bị loại riêng. Lần nhấn đầu đặt spaceDown và setSpaceHeld(true), lặp phím chỉ consume. KEY_RELEASED khi spaceDown gọi setSpaceHeld(false), nếu trả false thì toggleRun. Mất focus Stage khi đang giữ thì xóa cờ và nhả pan, không toggle. Không có ngưỡng thời gian giữ phím.

**Phối hợp dữ liệu**

1. `toggleRun` pause nếu đang chạy, nếu không thì xóa shownSnapshot khi không active rồi run với doc.revision hiện tại. `onReset` reset controller, xóa shownSnapshot và check lại mạch. `onNewCircuit` reset, bỏ shownSnapshot, selectTool, load mạch rỗng và fit. Không có hộp thoại lưu trong đường gọi này.
2. `documentChanged` với STRUCTURE hoặc PROPERTY khi state khác STOPPED đều reset sim và xóa shownSnapshot. STRUCTURE check rồi `propertiesController.rebuild()`. PROPERTY `propertiesController.refreshValues()` rồi check. SELECTION chỉ rebuild. Cuối cùng redraw trong cả ba nhánh. componentId không được dùng để thu hẹp cập nhật. Đây là lý do thay thuộc tính vẫn hủy phiên dù revision không tăng.
3. `simulationStateChanged` cập nhật stateLabel, runButton và status. FAILED hoặc danh sách có ERROR gọi showProblems và chọn tab. RUNNING/PAUSED cũng showProblems. STOPPED không lỗi không tự xóa ListView tại đây. STOPPED đưa thời gian về 0, FAILED giữ text thời gian cuối. Cả hai redraw và `propertiesController.refreshReadings()`.
4. `startTimers` tạo một AnimationTimer. Mỗi handle gọi tick rồi so `s != shownSnapshot` theo tham chiếu. Nếu khác, lưu s, redraw, `propertiesController.refreshReadings()` và cập nhật nhãn thời gian qua Values.format khi s khác null. Khi PAUSED mà toggle, snapshot mới vẫn hiển thị ở pulse sau.
5. `showProblems` bỏ selection của ListView, setAll, cập nhật số lượng trong tên tab, hợp nhất ID của **cả warning và error** để setHighlighted. Chỉ khi có ERROR mới đặt tab đậm bằng style inline. `ProblemCell.updateItem` gọi super, xóa text/graphic ở ô rỗng. Ô có dữ liệu tạo nhãn loại rộng tối thiểu 80, message và hint wrap trong VBox, HBox spacing 8 padding 2, dùng graphic thay text.
6. `stop` của `CircuitSimApp` gọi `controller.shutdown()` giống close request. Dừng timer rồi đặt null, sim khác null thì shutdown. Gọi lặp vẫn có thể phát thêm STOPPED vì sim không được đặt null.

### `app/src/main/java/circuitsim/app/PalettePane.java`

- L20 · `public final class PalettePane`
- L21 · `private record Folder(String category, int count)`
- L23 · `private final TreeItem<Object> root = new TreeItem<>()`
- L25 · `@FXML private TreeView<Object> tree`
- L26 · `private Consumer<String> onPick = id -> {}`
- L29 · `@FXML private void initialize()`
- L51 · `void setOnPick(Consumer<String> onPick)`
- L55 · `private static boolean isInside(Node node, Node container)`
- L60 · `private final class PartCell extends TreeCell<Object>`
- L61 · `PartCell()`
- L73 · `protected void updateItem(Object item, boolean empty)`

Không còn kế thừa `VBox`: bố cục (`VBox` spacing 6, padding 8, prefWidth 210, nhãn `Parts` và `TreeView`) nằm trong `palette.fxml`. `initialize` gắn `root` cho `tree`, ẩn root, gán `PartCell` factory và duyệt `Parts.all()` nhóm bằng `LinkedHashMap` theo category, giữ thứ tự xuất hiện, tạo `Folder(category, count)` và các lá `PartDef`. Tất cả folder mở lúc đầu. Enter trên lá gọi `onPick.accept(id)`, trên folder đảo `expanded`, rồi consume. Nếu thiếu item hoặc phím khác thì bỏ qua. `setOnPick` gán callback từ `MainController` (truyền `null` sẽ quay về no-op an toàn để mở độc lập trong Scene Builder).
