# 04 · App — JavaFX, vòng đời tài liệu và kết xuất sơ đồ

## 1. Vai trò kiến trúc và đồ thị phụ thuộc

Trong `settings.gradle.kts`, dự án `circuitsim` gồm ba module, dùng Foojay resolver 1.0.0. `build.gradle.kts` ở gốc cấu hình Java **25**, UTF-8, `-Xlint:all,-serial,-this-escape`, Maven Central, JUnit BOM 5.14.5, Jupiter và launcher chạy qua JUnit Platform. `app/build.gradle.kts` dùng `implementation(project(":core"))`, `core/build.gradle.kts` dùng `java-library`, `api(project(":engine"))` và `implementation("com.fasterxml.jackson.core:jackson-databind:2.18.3")` nên App thấy cả kiểu Engine. `engine/build.gradle.kts` chỉ có chú thích, nhận plugin Java từ gốc. Chiều phụ thuộc biên dịch là **:app → :core → :engine**. Bản ZIP mang mã commit `f64a26dab73e5dbcd9373598b6b9593b073daf65`. Các số dòng dưới đây tính từ 1 trong bản ZIP, tính cả chú thích. Các danh sách khai báo giữ tên và kiểu tham số, lược thân hàm và annotation. Trường của record là final, có accessor cùng tên. `final` trên tham chiếu không khóa nội dung đối tượng.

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
| Readings, NONE, RENDERERS | Symbols | Đối tượng đọc của lần vẽ gắn với một snapshot hoặc giá trị thiếu; `RENDERERS` (`Map<String, Renderer>`) ánh xạ ID linh kiện sang renderer tương ứng. |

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

- `run` bỏ qua khi đang RUNNING. `ensureCompiled` tái dùng nếu compiled khác null, revision trùng và state khác FAILED. Nếu không thì reset(null) **phát STOPPED trước**, compile(circuit.copy()). Lỗi biên dịch phát STOPPED với problems, không chạy. Thành công lưu compiled, revision, snapshot đầu và problems. `run` gán `targetTime = compiled.time()` rồi phát RUNNING. Resume bỏ phần thời gian còn nợ.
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

`PartCell` chỉ nhận click trái trên ô có dữ liệu và isStillSincePress. Lá kích hoạt công cụ đặt. Folder chỉ đảo khi điểm pick không nằm trong disclosure node. `isInside` đi ngược parent và so identity để tránh đảo hai lần khi nhấn mũi tên. `updateItem` xóa graphic, tooltip, class palette-folder mỗi lần tái sử dụng rồi chọn text rỗng, tên nhóm kèm số lượng hoặc tên part kèm tooltip. Cách đặt được cài đặt là click chọn rồi click canvas.

### `app/src/main/java/circuitsim/app/PropertiesPane.java`

- L26 · `public final class PropertiesPane`
- L28 · `@FXML private VBox container`
- L29 · `private Document doc`
- L30 · `private SimulationController sim`
- L31 · `private final List<Runnable> readingUpdaters = new ArrayList<>()`
- L32 · `private final List<Runnable> valueRefreshers = new ArrayList<>()`
- L34 · `void init(Document doc, SimulationController sim)`
- L40 · `void rebuild()`
- L58 · `private static Label title(String text)`
- L65 · `private static Label muted(String text)`
- L72 · `private static Label error()`
- L81 · `private static void showError(Label l, Node field, String message)`
- L93 · `private void showComponent(Component c)`
- L196 · `void refreshValues()`
- L200 · `private String read(Function<Snapshot, String> f)`
- L210 · `private void commit(Component c, String key, String value)`
- L216 · `private String currentProp(Component c, PropertyDef p, String fallback)`
- L222 · `void refreshReadings()`

Không còn kế thừa `VBox`: gốc `VBox` (spacing 8, padding 8, prefWidth 250) và hai nhãn hướng dẫn mặc định nằm trong `properties.fxml` để xem trực quan ngay trong Scene Builder. `MainController` gọi `init(doc, sim)` để gắn dữ liệu rồi chạy `rebuild`. Mỗi `rebuild` xóa `container.getChildren()` và cả hai danh sách `Runnable`. Một part đơn mở `showComponent`. Chọn nhiều hoặc có dây chỉ hiện số lượng và gợi ý. Không chọn thì hiện hướng dẫn hậu tố. `title/muted` tạo `Label` wrap với class tương ứng. `error` tạo nhãn ban đầu ẩn và unmanaged. `showError` đồng bộ text, managed, visible, thêm class invalid một lần hoặc loại bỏ khi message null.

**showComponent.** Tra PartDef, tiêu đề ID và name, tạo GridPane hgap 6 vgap 4. Mỗi thuộc tính có labelFor, editor, unit, hàng lỗi trải ba cột. Lấy chuỗi từ component hoặc defaultValue.

| Kiểu | Ghi | Làm mới |
|---|---|---|
| BOOLEAN | CheckBox dùng Boolean.parseBoolean, onAction commit true/false | setSelected từ currentProp |
| CHOICE | ComboBox chứa choices, onAction commit giá trị | setValue từ currentProp |
| NUMBER, POSITIVE | TextField 8 cột, prompt mặc định. Enter hoặc mất focus chạy apply | Bỏ qua khi focus, nếu không thay text và xóa lỗi |

apply strip chuỗi, nếu trùng currentProp chỉ xóa lỗi. Nếu khác gọi validate và showError, chỉ commit khi trả null. `commit` tra lại ID để sửa bản component mới nhất, bỏ qua khi đã xóa hoặc bằng giá trị hiện thời. `currentProp` lấy giá trị/mặc định của bản mới, nếu mất component dùng fallback lúc tạo form. `refreshValues` chạy valueRefreshers. Việc so chuỗi ngăn nhiều lần ghi lại khi control phát action trong refresh. Kiểm tra liên thuộc tính như vPos>vNeg thuộc compiler, nên hai ô riêng có thể hợp lệ mà Problems vẫn báo lỗi.

Không có thuộc tính thì hiện lời nhắc. Hai loại switch có hướng dẫn click. Sau separator là GridPane số đo hgap 8 vgap 3. Mỗi pin chụp chỉ số riêng trong lambda, dùng cc.connectivity().netOf(id,pin) rồi đọc Logic.symbol hoặc điện áp qua Values.format kèm netName. Có hàng Current nếu không digital, không ground, không voltage-probe. `refreshReadings` gọi mọi readingUpdater ngay khi dựng xong và khi được yêu cầu. `read` trả — nếu latest null, sai revision hoặc callback ném RuntimeException. Nếu chỉ thấy —, kiểm cả exception bị nuốt trong read. Gợi ý chiều dòng vào chân đầu phù hợp linh kiện hai cực. Riêng OpAmp trả dòng nhánh output, chân đầu là đầu vào không đảo.

### `app/src/main/java/circuitsim/app/SchematicCanvas.java`

- L36 · `final class SchematicCanvas extends Pane`
- L37 · `static final double GRID = 16`
- L39 · `enum Tool`
- L41 · `private static final Color BACKGROUND = Color.WHITE`
- L42 · `private static final Color GRID_DOT = Color.web("#c8ccd4")`
- L43 · `private static final Color INK = Color.web("#1d2330")`
- L44 · `private static final Color SELECTED = Color.web("#1f6feb")`
- L45 · `private static final Color PROBLEM = Color.web("#d64545")`
- L46 · `private static final Color WIRE = Color.web("#3a4250")`
- L48 · `private final Canvas canvas = new Canvas()`
- L49 · `private final Document doc`
- L50 · `private final SimulationController sim`
- L51 · `private double zoom = 1.25`
- L52 · `private double panX = 60`
- L53 · `private double panY = 60`
- L55 · `private Tool tool = Tool.SELECT`
- L56 · `private boolean stickyWireTool`
- L57 · `private String placeType`
- L58 · `private int placeRotation`
- L59 · `private Point mouseGrid = new Point(0, 0)`
- L60 · `private boolean mouseInside`
- L62 · `private List<Point> wirePoints`
- L63 · `private boolean wireByDrag`
- L65 · `private Circuit dragBase`
- L66 · `private Point dragStart`
- L67 · `private int lastDragDx`
- L68 · `private int lastDragDy`
- L69 · `private boolean dragging`
- L70 · `private Set<String> dragParts = Set.of()`
- L71 · `private Set<Wire> dragWires = Set.of()`
- L72 · `private Component pendingToggle`
- L74 · `private double[] band`
- L75 · `private double panMouseX`
- L76 · `private double panMouseY`
- L77 · `private boolean panning`
- L78 · `private MouseButton panButton`
- L79 · `private boolean spaceHeld`
- L80 · `private boolean spacePanned`
- L82 · `private Set<String> highlighted = Set.of()`
- L83 · `private boolean showVoltages = true`
- L84 · `private Consumer<String> status`
- L85 · `private Runnable toolListener`
- L87 · `private long connectivityRevision = -1`
- L88 · `private Connectivity connectivity`
- L90 · `SchematicCanvas(Document doc, SimulationController sim)`
- L109 · `void setStatusSink(Consumer<String> sink)`
- L111 · `void setToolListener(Runnable r)`
- L113 · `Tool tool()`
- L115 · `void setHighlighted(Set<String> ids)`
- L120 · `void setShowVoltages(boolean show)`
- L125 · `double zoom()`
- L127 · `void beginPlace(String type)`
- L138 · `void beginWireTool()`
- L148 · `void selectTool()`
- L153 · `void zoomBy(double factor)`
- L157 · `void fit()`
- L174 · `private double scale()`
- L176 · `private double worldX(double sx)`
- L178 · `private double worldY(double sy)`
- L180 · `private Point snap(double sx, double sy)`
- L184 · `private static double clampZoom(double z)`
- L186 · `private void zoomAround(double sx, double sy, double factor)`
- L195 · `private Connectivity connectivity()`
- L203 · `private Component hitComponent(double wx, double wy)`
- L213 · `private Wire hitWire(double wx, double wy)`
- L224 · `private static double distanceToSegment(double x, double y, Point a, Point b)`
- L231 · `private Point pinNear(double wx, double wy)`
- L243 · `private boolean isConnectionPoint(Point p)`
- L252 · `private static double[] circuitBounds(Circuit c)`
- L272 · `private void placePart(String type, Point at, int rotation)`
- L278 · `void deleteSelection()`
- L286 · `void rotateSelection()`
- L301 · `private void moveSelection(int dx, int dy)`
- L311 · `private void toggle(Component c)`
- L321 · `private void addRoute(Point to)`
- L328 · `private void finishWire()`
- L343 · `boolean cancelOperation()`
- L369 · `private Cursor toolCursor()`
- L371 · `boolean setSpaceHeld(boolean held)`
- L384 · `private void pressed(MouseEvent e)`
- L430 · `private void pressSelect(MouseEvent e, double wx, double wy, Point gp)`
- L477 · `private void dragged(MouseEvent e)`
- L520 · `private void released(MouseEvent e)`
- L574 · `private void moved(MouseEvent e)`
- L581 · `private void scrolled(ScrollEvent e)`
- L587 · `private void keyPressed(KeyEvent e)`
- L613 · `private CompiledCircuit liveCircuit()`
- L617 · `private Symbols.Readings readings()`
- L623 · `public Logic logic(Component c, int pin)`
- L625 · `public double voltage(Component c, int pin)`
- L627 · `public double current(String id)`
- L629 · `public Boolean switchOn(String id)`
- L633 · `private String describe(double wx, double wy)`
- L668 · `private static String describeNet(CompiledCircuit cc, Snapshot s, int net)`
- L677 · `protected void layoutChildren()`
- L685 · `void redraw()`
- L690 · `private void paint(GraphicsContext g, double width, double height, double zoom, double panX, double panY)`
- L825 · `private static void drawPart(GraphicsContext g, Component c, Symbols.Readings r, Color ink, double s, double panX, double panY, double alpha)`
- L836 · `private static void drawCaption(GraphicsContext g, Component c, Symbols.Readings r, Color ink, double s, double panX, double panY)`
- L854 · `private void drawNodeVoltages(GraphicsContext g, CompiledCircuit cc, Snapshot snap, double s, double panX, double panY)`

Pane chứa một Canvas, minSize 200×150, nhận focus. Constructor gắn pressed, dragged, released, moved, scrolled, keyPressed. Mouse entered chỉ bật mouseInside, exited tắt và redraw. `setStatusSink/setToolListener` thay callback rỗng mặc định. `tool/zoom` trả trạng thái. `setHighlighted` sao tập ID rồi vẽ lại. `setShowVoltages` đổi cờ và vẽ lại, không tắt số đo của probe.

**Không gian tọa độ và hit-test**

`GRID = 16`, zoom ban đầu 1.25, panX=panY=60 px. `scale` trả $s=16z$ px/ô. `worldX/worldY` là phép nghịch đảo của

$$
p_{\rm screen}=p_{\rm pan}+s p_{\rm world},\qquad
p_{\rm world}=(p_{\rm screen}-p_{\rm pan})/s.
$$

`snap` dùng Math.round từng thành phần rồi ép int, nên −0.5 về 0. `clampZoom` kẹp [0.25,4], tương ứng 4…64 px/ô. `zoomAround` giữ nguyên điểm thế giới dưới con trỏ bằng cách tính w trước, cập nhật zoom, đặt pan mới bằng $p_{\rm screen}-s'w$, redraw và báo phần trăm. `zoomBy` dùng tâm Pane. `scrolled` bỏ deltaY=0, còn lại nhân 1.15 hoặc nghịch đảo tại con trỏ rồi consume. Ví dụ (140,100) ban đầu ứng với (4,2). Zoom ×1.25 quanh đó cho s=25 và pan=(40,50).

`circuitBounds` hợp worldBounds của mọi component với mọi đỉnh dây, trả null nếu rỗng. `fit` bỏ qua khi kích thước không dương. Rỗng khôi phục zoom và pan ban đầu. Còn lại lấy $w=\max(1,x_1-x_0+4)$, h tương tự, $z=\mathrm{clampZoom}(\min(W/(16w),H/(16h)))$, dịch tâm hộp về tâm Pane rồi redraw. Hộp không tính caption, zoom tối thiểu có thể khiến mạch lớn vẫn bị cắt.

| Phương thức | Vùng và thứ tự xét |
|---|---|
| `pinNear` | Duyệt component và chân từ đầu. Cả hai sai lệch tuyệt đối ≤ max(0.35,6/s). Vùng vuông, trả điểm đầu thỏa. |
| `hitComponent` | Duyệt component từ cuối để ưu tiên phần tử vẽ sau. worldBounds nới 0.3 ô mỗi phía, kể cả phần rỗng trong hộp. |
| `hitWire` | Duyệt dây và đoạn từ đầu, lấy dây đầu có khoảng cách ≤ max(0.3,5/s). Không tối ưu khoảng cách nhỏ nhất. |
| `isConnectionPoint` | Point trùng chân hoặc Wire.contains trên đoạn bất kỳ. Dùng để kết thúc dây tại điểm lưới chính xác. |

`distanceToSegment` đặt $d=b-a$, $u=\mathrm{clamp}(((p-a)\cdot d)/(d\cdot d),0,1)$ hoặc 0 nếu đoạn suy biến, trả $\lVert p-a-ud\rVert_2$ qua hypot. `connectivity` dựng Connectivity.of khi cache null hoặc revision đổi, rồi lưu connectivityRevision. Kết nối để vẽ chấm đến từ cache này. Kết nối để lấy giá trị đến từ compiled.

**Công cụ và lệnh chỉnh sửa**

- `beginPlace` hủy thao tác, đặt PLACE, lưu placeType, placeRotation=0. `beginWireTool` hủy thao tác, đặt WIRE với stickyWireTool=true. Cả hai đặt CROSSHAIR, báo toolListener, lấy focus rồi redraw. `selectTool` cancelOperation rồi redraw.
- `placePart` gọi Edits.place trong doc.edit, dùng mảng một phần tử để nhận ID từ lambda, sau đó select riêng ID. `deleteSelection` chụp tập chọn, bỏ qua khi trống, edit xóa rồi clearSelection.
- `rotateSelection` trong PLACE chỉ tăng góc ghost modulo 4. Ở chế độ khác cần có part, gọi Edits.rotate rồi chỉ giữ dây cũ vẫn tồn tại theo equals. `moveSelection` cho phím mũi tên chụp hai tập, edit Edits.move, dịch từng dây đã chọn bằng translate để tạo tập chọn tương ứng.
- `toggle` khi active gọi sim.toggle và không sửa model. Khi STOPPED hoặc FAILED chọn khóa closed cho switch, on cho logic-switch, đảo Boolean.parseBoolean rồi updateComponent. Trường hợp FAILED listener sẽ reset phiên. Đổi lúc paused tác động phiên hiện tại, Reset sẽ bỏ thay đổi đó.
- `addRoute` bỏ đích bằng điểm cuối. Đi chéo thì thêm góc (x đích, y cũ) trước. `finishWire` nếu có ít nhất hai điểm thì Wire.route chuẩn hóa và edit thêm dây khi khác null. Xóa wirePoints, wireByDrag. WIRE không sticky quay lại SELECT, đồng bộ cursor và listener. Sticky WIRE chờ tuyến mới. Enter và chuột phải chỉ hoàn tất các điểm đã ghi, không tự thêm phần xem trước tới mouseGrid.

**Chuỗi sự kiện chuột**

1. `pressed` lấy focus, tính world và snap, lưu mouseGrid. Pan ưu tiên khi giữ Space, nút giữa, hoặc nút phải ngoài WIRE, với điều kiện dragBase và band đều null và không wireByDrag. Ngoại lệ chuột phải trong PLACE không giữ Space thì hủy. Khi pan lưu panButton, panMouseX/Y, cursor CLOSED_HAND nếu Space, còn lại MOVE. Chuột phải WIRE ngoài nhánh pan hoàn tất tuyến đang có hoặc hủy công cụ nếu chưa có tuyến.
2. Nút chính trong PLACE đặt part tại gp, giữ Shift để đặt tiếp. WIRE bắt đầu bằng gp, các lần sau addRoute, kết thúc nếu double-click hoặc gp là điểm kết nối. SELECT chuyển cho `pressSelect`. Chế độ WIRE dùng snap, không dùng ngưỡng pinNear để hút đích.
3. `pressSelect` ưu tiên pinNear, nếu có thì lấy đúng chân làm đầu dây và wireByDrag=true. Nếu không, xét component trước wire. Chỉ ghi pendingToggle khi trúng đúng loại switch và không Shift. Shift đảo tư cách thành viên. Không Shift trên mục đã chọn giữ nguyên nhóm, trúng mục mới thay toàn nhóm. Phát select. Nếu không vừa bỏ chọn và tập còn phần tử, chụp dragBase=circuit.copy(), dragStart=gp, dragParts, dragWires, đặt delta 0. Vùng trống xóa chọn nếu không Shift và khởi tạo band bốn tọa độ pixel.
4. `dragged` cập nhật mouseGrid. Pan cộng chênh pixel liên tiếp và đánh dấu spacePanned nếu giữ Space. Kéo dây từ chân chỉ redraw. Với dragBase, delta luôn tính từ dragStart. Nếu delta không đổi thì bỏ qua. Khi đổi, đặt dragging=true và xóa pendingToggle. Delta trở về 0 thì preview dragBase và khôi phục tập cũ. Còn lại copy lại dragBase, Edits.move trên bản mới, doc.preview và select các dây đã dịch. Không cộng dồn phép định tuyến của frame trước. Nếu đang khoanh vùng thì cập nhật hai tọa độ cuối band.
5. `released` kết thúc pan đúng nút, trả cursor theo spaceHeld. Ngoài pan chỉ nhận nút chính. Nếu wireByDrag và gp khác chân đầu, addRoute rồi finishWire. Nếu cùng chân, chuyển sang WIRE không sticky, chờ click tiếp. Nhấn gần chân nhưng snap sang điểm khác ở zoom nhỏ có thể tạo dây ngắn.
6. Khi có dragBase và đã kéo tới delta khác 0, gọi commit. Nếu đã kéo về gốc thì preview gốc lại. Nếu còn pendingToggle thì toggle. Xóa trạng thái drag. Band đổi min/max pixel sang world, dùng Shift **lúc nhả** để quyết định hợp thêm với chọn cũ. Chọn part nếu toàn bounds nằm trong, chọn dây nếu mọi đỉnh nằm trong, tính cả biên. Bỏ band và phát select.

`cancelOperation` trả cờ có wirePoints, tool khác SELECT, band, dragging hoặc panning. Nếu có dragBase và đã kéo thì preview bản gốc, select tập gốc. Xóa dragBase, dragging, delta, pendingToggle, panning, panButton, dây nháp, band, stickyWireTool và placeType. Quay về SELECT, cursor DEFAULT rồi báo listener. Không hoàn tác revision hay khôi phục phiên chạy đã bị reset bởi preview. Không hoàn pan đã dịch. `toolCursor` chọn DEFAULT cho SELECT, còn lại CROSSHAIR. `setSpaceHeld` trả cờ spacePanned trước đó, ghi held, xóa cờ panned, cập nhật OPEN_HAND hoặc cursor công cụ khi không pan. Nhả Space khi đang pan kết thúc pan luôn.

**Phím và hover.** `keyPressed` bỏ qua shortcut hoặc Alt, consume phím đã xử lý. Escape hủy, nếu cancel trả false thì clearSelection. R xoay, W vào WIRE sticky, Delete/Backspace xóa, Enter kết thúc dây đã có, mũi tên dịch một ô, Plus/Equals/Add và Minus/Subtract zoom 1.25 hoặc nghịch đảo. `moved` bật mouseInside, cập nhật mouseGrid, status từ describe, chỉ redraw nếu công cụ khác SELECT hoặc đang có wirePoints.

`liveCircuit` chỉ trả compiled khi matches. `readings` đòi thêm latest khác null, nếu thiếu dùng Symbols.NONE. Adapter ẩn danh giữ snapshot và connectivity của đúng phiên. logic/voltage dùng netOf(id,pin), current dùng ID và switchOn đọc switches.get. `describe` ưu tiên component rồi dây, không ưu tiên chân như pressSelect. Khi live, dây dùng indexOf rồi `describeNet` lấy netName kèm symbol nếu logic khác null, còn lại định dạng V. Probe đọc chân 0, lamp đọc logic, part khác hiển thị dòng nếu không NaN. Khi thiếu dữ liệu thì tên kèm gợi ý switch hoặc hướng dẫn theo tool. Status hover có thể ghi đè thông báo trạng thái.

**Thứ tự vẽ.** `layoutChildren` chỉ đổi kích thước Canvas và redraw khi chiều rộng/cao khác Pane. `redraw` lấy GraphicsContext2D rồi gọi `paint` với zoom và pan hiện tại. Không có cơ chế chỉ vẽ lại vùng thay đổi.

1. Reset transform bằng Affine đơn vị, tô trắng, lấy circuit, readings và snapshot nếu khớp. Lưới chỉ hiện khi s≥5. Bước 2 ô khi s<10, còn lại 1. Với trục x, điểm đầu là floorDiv(floor(−panX/s),step)·step và điểm cuối ceil((width−panX)/s), tương tự y. Chấm vuông cạnh max(1,1.2·zoom). floorDiv giữ đúng pha khi pan qua gốc âm.
2. Vẽ dây theo thứ tự danh sách với đầu ROUND, polyline đổi từng điểm sang pixel. Mặc định WIRE và độ rộng cơ sở 2, HIGH dùng Symbols.HIGH và 3, X dùng UNKNOWN, Z nét [4,4]. Selection ghi đè màu, giữ độ dày và kiểu đứt. Độ dày thực max(1,0.8·zoom·cơ sở). Xóa dash, vẽ junction bán kính max(3,3.5·zoom) bằng WIRE.
3. Mỗi part lấy ink theo ưu tiên selected, problem, INK. `drawPart` save, đặt alpha, translate tới gốc màn hình, scale(s,s), rotate(rotation·90°), gọi Symbols.draw rồi restore. Điểm local p xuất hiện ở $pan+s(C+R p)$. Khung khi có vấn đề hoặc được chọn nới 0.4 ô, nét 1.5 dash [5,4], màu ưu tiên problem trước selected. Vòng chân lẻ màu PROBLEM rộng 1.2, bán kính max(2.5,2.5·zoom). Cả DIGITAL_OUT lẻ cũng có vòng dù compiler bỏ cảnh báo này.
4. `drawCaption` bỏ ground, font max(9,0.75s). Nếu rộng ≥ cao, đặt giữa phía trên cách 0.15 ô. Còn lại đặt bên phải cách 0.4 ô tại trung điểm dọc. Vẽ ngoài transform ký hiệu nên chữ không quay.
5. `drawNodeVoltages` chỉ khi showVoltages và có snapshot. Duyệt dây, giữ một nhãn mỗi net analog bằng HashSet done, bỏ ground. Nhãn ở giữa **đoạn đầu của dây đầu tiên**, dịch (+3,−2) px. Font $f=\max(9,0.65s)$, nền trắng alpha 0.8 rộng $0.62f\cdot\mathrm{length}+4$, cao $1.25f$, chữ #6b4fbb. Net chỉ có chân trùng mà không dây thì không có nhãn này.
6. Ghost PLACE khi chuột trong pane dùng Component ID ?, mặc định registry, Symbols.NONE, màu chọn và alpha 0.55. Dây nháp sao danh sách rồi thêm góc và mouseGrid tạm, dash [6,4], chấm đích đường kính 8 px. WIRE chưa có tuyến vẽ vòng 10 px khi chuột bên trong. Band tô màu chọn alpha 0.08 và viền 1 px. Cuối cùng nếu không có cả dây lẫn part, vẽ gợi ý giữa màn hình font 15 màu #7a8291.

Khi mạch rỗng (không có dây lẫn part), `SchematicCanvas.java:823` hiển thị dòng gợi ý `"Click a part on the left, then click here to place it."` bám đúng thao tác chọn linh kiện từ palette.

### `app/src/main/java/circuitsim/app/Symbols.java`

- L19 · `final class Symbols`
- L20 · `interface Readings`
- L21 · `Logic logic(Component c, int pin)`
- L23 · `double voltage(Component c, int pin)`
- L25 · `double current(String componentId)`
- L27 · `Boolean switchOn(String componentId)`
- L31 · `@FunctionalInterface private interface Renderer`
- L32 · `void draw(GraphicsContext g, Component c, Readings r, Color ink)`
- L35 · `static final Readings NONE`
- L36 · `public Logic logic(Component c, int pin)`
- L38 · `public double voltage(Component c, int pin)`
- L40 · `public double current(String id)`
- L42 · `public Boolean switchOn(String id)`
- L45 · `static final Color LAMP_ON = Color.web("#f5c400")`
- L46 · `static final Color HIGH = Color.web("#1f9d55")`
- L47 · `static final Color UNKNOWN = Color.web("#d64545")`
- L49–L62 · 14 hằng SVG path: `RESISTOR_SVG`, `CAPACITOR_SVG`, `INDUCTOR_SVG`, `GROUND_SVG`, `OPAMP_SVG`, `AND_SVG`, `OR_SVG`, `XOR_SVG`, `BUFFER_SVG`, `NOT_SVG`, `DIODE_STROKE_SVG`, `DIODE_FILL_SVG`, `PLUS_MINUS_SVG`, `CLOCK_WAVE_SVG`
- L64 · `private static final Map<String, Renderer> RENDERERS` (`Map.ofEntries(...)`, 22 loại linh kiện)
- L89 · `private Symbols()`
- L91 · `static void draw(GraphicsContext g, Component c, Readings r, Color ink)`
- L100 · `private static void svg(GraphicsContext g, String path)`
- L105 · `private static void strokeSvg(GraphicsContext g, String path)`
- L110 · `private static void fillSvg(GraphicsContext g, String path)`
- L115 · `private static void drawDcSource(GraphicsContext g)`
- L120 · `private static void drawAcSource(GraphicsContext g)`
- L132 · `private static void drawSwitch(GraphicsContext g, Component c, Readings r, Color ink)`
- L144 · `private static void drawLed(GraphicsContext g, Component c, Readings r, Color ink)`
- L159 · `private static void drawAmmeter(GraphicsContext g, Color ink)`
- L164 · `private static void drawProbe(GraphicsContext g, Color ink)`
- L170 · `private static void drawLogicSwitch(GraphicsContext g, Component c, Readings r, Color ink)`
- L181 · `private static void drawClock(GraphicsContext g)`
- L186 · `private static void drawLamp(GraphicsContext g, Component c, Readings r, Color ink)`
- L202 · `private static void fallbackBox(GraphicsContext g, PartDef def)`
- L207 · `private static Color ledColor(String name)`
- L217 · `private static void sourceCircle(GraphicsContext g)`
- L223 · `private static void plusMinus(GraphicsContext g)`
- L229 · `private static void diode(GraphicsContext g)`
- L234 · `private static void box(GraphicsContext g, PartDef def, Color ink)`
- L251 · `static void label(GraphicsContext g, String text, double x, double y, double size, Color color)`
- L266 · `static String caption(Component c, Readings r)`

Lớp tiện ích constructor private, kết hợp **Strategy Registry** (`Map<String, Renderer> RENDERERS` đăng ký qua `Map.ofEntries(...)` cho đủ 22 loại linh kiện) và **JavaFX SVG path** (`GraphicsContext.appendSVGPath(String)` qua ba helper `svg`/`strokeSvg`/`fillSvg`, gọi `beginPath()` trước mỗi đường để không rò path cũ). Hình học tĩnh nằm ở các hằng `*_SVG`, còn các linh kiện có trạng thái động tách thành phương thức vẽ riêng. `Readings` tách hình vẽ khỏi controller; `NONE` trả null cho logic và switchOn, `Double.NaN` cho voltage và current (không đồng nhất thiếu dữ liệu với LOW hay 0 V). `draw` đặt stroke và fill bằng ink, nét 0.1 ô, tra `RENDERERS.get(c.type())` và gọi `fallbackBox(g, Parts.get(c.type()))` khi type đã đăng ký chưa có renderer riêng; type không tồn tại trong registry sẽ ném lỗi tại `Parts.get`.

**Hình học cục bộ.** Mọi độ dài trong bảng tính theo ô. Tọa độ chân lấy theo PartDef, phần lớn hình dùng số cố định nên phải sửa đồng thời khi đổi bố trí chân.

| Ký hiệu hoặc helper | Cách dựng |
|---|---|
| `resistor` | `strokeSvg(g, RESISTOR_SVG)`: dây dẫn `(0,0)-(1,0)` và `(3,0)-(4,0)`, đường gấp khúc qua `x = 1, 1.17, 1.5, 1.83, 2.17, 2.5, 2.83, 3` với biên độ `y = ±0.4`. |
| `capacitor` | `strokeSvg(g, CAPACITOR_SVG)`: dây dẫn tới `x=1.75` và từ `2.25`, hai bản đứng `y = -0.8…0.8`. |
| `inductor` | `strokeSvg(g, INDUCTOR_SVG)`: dây dẫn tới `x=1` và từ `3`, bốn cung tròn SVG `A0.25,0.25 0 0,1` nối tiếp nhau. |
| `sourceCircle` và `plusMinus` | `sourceCircle` vẽ dây `0…1`, `3…4` và vòng tâm `(2,0)` bán kính 1. `plusMinus` tạm đổi nét `0.07`, vẽ `strokeSvg(g, PLUS_MINUS_SVG)` (dấu `+` tại `(0.55,-0.6)`, `−` tại `(3.45,-0.6)`) rồi khôi phục `0.1`. |
| `drawDcSource` (`dc-voltage`) | Gọi `sourceCircle` rồi `plusMinus`. |
| `drawAcSource` (`ac-voltage`) | Gọi `sourceCircle`, vẽ sóng sin 21 điểm $x=1.4+1.2i/20$, $y=-0.4\sin(2\pi i/20)$ rồi `plusMinus`. |
| `ground` | `strokeSvg(g, GROUND_SVG)`: đường đứng tới `y=1` rồi ba thanh ngang tại `y=1, 1.35, 1.7` với nửa độ rộng `0.8, 0.5, 0.2`. |
| `drawSwitch` (`switch`) | `switchOn` ưu tiên trước property `closed`. Tiếp điểm ở `x=1,3` bán kính `0.15`, cần từ `(1.1,-0.1)` tới `(2.9,-0.1)` khi đóng hoặc `(2.7,-1)` khi mở. Nhãn `on`/`off` tại `(2,0.8)`. |
| `diode` | `strokeSvg(g, DIODE_STROKE_SVG)` (dây `0…1.5`, `2.5…4` và vạch cathode `x=2.5`) kết hợp `fillSvg(g, DIODE_FILL_SVG)` (tam giác đặc đáy `x=1.5, y=±0.6`, đỉnh `(2.5,0)`). |
| `drawLed` (`led`) | Khi $I>10^{-3}$ A vẽ quầng tâm `(2,0)` bán kính 1, alpha $0.35+0.65\min(1,I/0.01)$. Gọi `diode` rồi vẽ hai tia từ `(2,-0.7),(2.5,-0.5)` với vector $(0.6l,-l)$, `l=0.9` khi sáng, `0.5` khi tắt. `NaN` không bật đèn. |
| `ledColor` | `green`→LIMEGREEN, `yellow`→GOLD, `blue`→DODGERBLUE, `white`→LIGHTGRAY, còn lại kể cả null→RED. |
| `opamp` | `strokeSvg(g, OPAMP_SVG)`: tam giác `(0.6,-2),(0.6,2),(3.6,0)`, input `+` ở `(0,-1)`, `−` ở `(0,1)`, output `(4,0)` và ký hiệu `+`/`−` bên trong. |
| `drawAmmeter`, `drawProbe` | Ammeter gọi `sourceCircle` với chữ `A` ở tâm. Probe đi chéo tới `(0.8,-0.8)`, vòng tâm `(1.3,-1.3)` bán kính `0.6`, chữ `V`. |
| `and` | `strokeSvg(g, AND_SVG)`: hai input `y=±1`, cạnh trái `x=1`, biên `y=±1.5`, cung SVG `A1.5,1.5 0 0,1` tạo đầu tròn đến `x=3.5`, output `x=4`. |
| `or`, `xor` | `strokeSvg(g, OR_SVG)` / `XOR_SVG`: hai input kéo tới `x=1.18`, ba đường cong `Q` qua các điểm điều khiển `(1.6,0)`, `(2.8,1.5)`, `(2.8,-1.5)`, đỉnh `(3.5,0)`, output `x=4`. `XOR_SVG` nối thêm cung `"M0.6,-1.5 Q1.2,0 0.6,1.5"`. |
| `buffer`, `not` | `strokeSvg(g, BUFFER_SVG)` / `NOT_SVG`: tam giác `(1,±1)` tới `(3.2,0)`. `NOT_SVG` thêm vòng tròn bằng hai cung SVG bán kính `0.2` từ `(3.2,0)` đến `(3.6,0)` rồi dây ra tới `4`; `BUFFER_SVG` đi thẳng từ `3.2` đến `4`. |
| `drawLogicSwitch`, `drawClock` | Hộp bo góc `2×2` tại `(-1,-1)`, output `(2,0)`. Logic switch lấy `switchOn` hoặc property `on`, HIGH tô xanh alpha `0.25`, nhãn `1`/`0`. Clock vẽ `strokeSvg(g, CLOCK_WAVE_SVG)` cho dây dẫn và sóng vuông tại `x=-0.6, 0, 0.6`, `y=±0.4`. |
| `drawLamp` (`lamp`) | Dây tới `x=0.5`, vòng tâm `(1.5,0)` bán kính 1. Chỉ HIGH tô `LAMP_ON` và thêm 8 tia góc $k\pi/4$, bán kính `1.15→1.45`. Có logic thì ghi cả ký tự `X` hoặc `Z`. |
| `box` cho `dff`, `jkff` | Hộp từ `x=1` tới `4`, `y` theo bounds. Chân `x=0` đi sang cạnh trái, còn lại tới phải. Nhãn `x=1.6` hoặc `3.4`. `CLK` thay bằng dấu tam giác sâu `0.35` cao `0.6`. Tên `D FF` hoặc `JK FF` tại `(2.5, bottom-0.5)`. |

`label` bỏ chuỗi null/rỗng. Dùng transform hiện tại T để lấy tâm pixel $T(x,y)$ và hệ số $s=\sqrt{T_{xx}^2+T_{yx}^2}$. Save, đặt Affine đơn vị, font System NORMAL max(7,size·s), căn giữa hai trục, vẽ rồi restore. Tâm nhãn quay cùng hình nhưng chữ luôn đứng. Nếu vẽ chữ trực tiếp trong draw, chữ sẽ quay theo linh kiện.

`caption` với voltage-probe và ammeter nối ID với giá trị V hoặc A đã format. Thiếu mainValue chỉ trả ID. Với các linh kiện còn lại, `caption` lấy giá trị qua `c.properties().getOrDefault(def.mainValue(), p.defaultValue())` nên khóa bị thiếu tự động dùng `defaultValue`. `CHOICE` nối nguyên chuỗi thuộc tính. Còn lại strip giá trị và chỉ gắn unit sát phía sau nếu unit khác rỗng, giá trị khác null và `!Values.hasUnit(v)`. Việc xác định đơn vị dùng cú pháp, không đối chiếu thứ nguyên.

### Các tệp bố cục FXML (`app/src/main/resources/circuitsim/app/*.fxml`)

Cả ba tệp dùng namespace `http://javafx.com/javafx/21` (mở trực tiếp được bằng Scene Builder 21–25 mà không cảnh báo phiên bản), chỉ dùng control chuẩn của JavaFX (không dùng custom tag cần import JAR) và khai báo `stylesheets="@app.css"` ngay trên nút gốc.

| Tệp | Gốc & Controller | Nội dung chính |
|---|---|---|
| `main.fxml` | `BorderPane` · `MainController` | `ToolBar` trên cùng, `SplitPane` trung tâm nhúng `palette.fxml` (`fx:id="palette"`), `SplitPane` dọc gồm `<StackPane fx:id="canvasHost" />` (nơi gắn `SchematicCanvas` lúc chạy) và `TabPane` tab `Problems`, `ScrollPane` chứa `properties.fxml` (`fx:id="properties"`), thanh trạng thái `HBox` dưới cùng. |
| `palette.fxml` | `VBox` · `PalettePane` | `prefWidth="210.0"`, `spacing="6.0"`, padding 8, nhãn `Parts` (`.pane-title`) và `<TreeView fx:id="tree" showRoot="false" VBox.vgrow="ALWAYS" />`. |
| `properties.fxml` | `VBox` (`fx:id="container"`) · `PropertiesPane` | `prefWidth="250.0"`, `spacing="8.0"`, padding 8, cùng hai nhãn hướng dẫn tĩnh hiển thị mặc định khi chưa có part được chọn hoặc khi mở bằng Scene Builder. |

### `app/src/main/resources/circuitsim/app/app.css`

Stylesheet được gắn qua `stylesheets="@app.css"` ngay trên nút gốc của `main.fxml`, `palette.fxml` và `properties.fxml` để áp dụng đồng nhất cả lúc chạy lẫn khi xem trước trong Scene Builder. CSS tác động control và pane, nét vẽ GraphicsContext có bảng màu riêng.

| Selector | Quy tắc và vị trí |
|---|---|
| `.root` | Font 13px dùng chung |
| `.pane-title` | Đậm 14px cho tiêu đề palette và properties |
| `.muted` | #6b7280, 12px cho gợi ý và hint |
| `.error-text` | #c92a2a, 12px cho lỗi trường nhập |
| `.invalid` | Viền #c92a2a rộng 1.5, do showError thêm/xóa |
| `.state-label` | Đậm, padding 0 8 0 8 |
| `.time-label` | monospace, padding 0 8 0 8 |
| `.status-bar` | Padding 3 8 3 8, nền #f1f3f5, viền #dee2e6 rộng 1 0 0 0 |
| `.palette-folder` | Chữ đậm trên ô nhóm |
| `.problem-error` | Chữ đậm #c92a2a |
| `.problem-warning` | Chữ đậm #b35c00 |

## 4. Hợp đồng bàn giao

| Nơi giao | Dữ liệu và ảnh hưởng |
|---|---|
| PalettePane → SchematicCanvas | PartDef.id, không phải tên hiển thị. beginPlace chỉ đổi công cụ. Click mới tạo Component bằng Edits.place. |
| SchematicCanvas → Edits | Điểm và delta nguyên theo ô. Dây theo giá trị. move có thể tách chữ T, thêm cầu hoặc thay thứ tự dây. Không dùng lại wire index cũ. |
| PropertiesPane → Document | Chuỗi raw hợp lệ, ID tra lại trước khi thay. PROPERTY bắt buộc làm mất hiệu lực phiên đã compile ngay cả khi revision khớp. |
| Document → CircuitCompiler | check trên circuit sống chỉ chẩn đoán. compile trên copy tạo phiên, cảnh báo không chặn chạy. |
| CompiledCircuit → UI | Dùng cùng snapshot và connectivity. Logic null là thiếu miền số, Z là trạng thái có thật. NaN thành —. switches chỉ có các ID cho phép toggle. |
| SimulationException → ProblemCell | message, hint và culprit. Chuỗi mô tả node không nhất thiết là ID. Không suy ra lỗi ở một part cụ thể nếu chọn Problems không thấy phần tử. |

**Ba chuỗi để kiểm tra khi sửa UI**

1. Đang PAUSED ở revision 7, nhập 2k cho R1 rồi Enter. updateComponent giữ 7, listener PROPERTY reset đưa revision của sim về −1 và latest về null. Lần Run kế tiếp biên dịch lại dù doc vẫn ở 7. Nếu chỉ thấy số đo cũ, kiểm listener và đường ghi trực tiếp vào circuit.
2. Đang RUNNING, click thân logic-switch không Shift. pressed chọn part, chưa thay mức. released không có delta gọi sim.toggle. Core xử lý sự kiện tới giờ hiện tại và latest thay đổi. Frame sau vẽ dây theo mức tổng hợp. Nếu click đúng chân thì bắt đầu dây. Với switch analog, hình có thể đổi trước số đo đến bước tiếp.
3. Kéo R1 một ô rồi Escape. preview tăng revision và reset mô phỏng. cancelOperation preview bản cũ và chọn lại, hình trở về chỗ cũ nhưng revision vẫn tăng. Không có undo lịch sử mô phỏng. Chi phí mỗi delta gồm copy, Edits.move, listener check, có thể dựng lại Connectivity và nhiều lần redraw/rebuild.

## 5. Trường hợp biên, lỗi và kiểm thử

Chạy `./gradlew :app:test`. Ba lớp dưới không tạo Stage, không phát sự kiện chuột thật và không chạy timer.

### `app/src/test/java/circuitsim/app/DocumentTest.java`

- L16 · `final class DocumentTest`
- L18 · `void loadResetsSelectionAndBumpsRevision()`
- L38 · `void deleteDropsStaleSelection()`

- `loadResetsSelectionAndBumpsRevision` đăng ký listener thu Change. edit đặt R1 rồi select và xác nhận singleSelectedPart. Lưu revision, xóa lịch sử thông báo, load mạch rỗng. Đòi danh sách component rỗng, hasSelection false, singleSelectedPart null, đúng một STRUCTURE và revision tăng. Nếu load gọi clearSelection công khai sẽ phát thêm SELECTION và làm sai assertion.
- `deleteDropsStaleSelection` tạo rồi chọn R1. Xóa bằng doc.edit với Edits.delete, không gọi canvas.clearSelection. Sau edit phải không còn chọn và không có phần tử đơn. Điều này cô lập trách nhiệm dropStaleSelection trong Document.

### `app/src/test/java/circuitsim/app/SymbolsTest.java`

- L11 · `final class SymbolsTest`
- L12 · `private static String caption(String type, String value)`
- L19 · `void captionAddsTheUnitOnlyWhenNoneWasTyped()`

`caption(type,value)` của test tạo Circuit mới, đặt part tại gốc, lấy mainValue, thay property trên bản sao và gọi Symbols.caption với NONE. Mỗi lần tạo lại mạch nên hậu tố ID luôn 1.

`captionAddsTheUnitOnlyWhenNoneWasTyped` kiểm sáu trường hợp. Bốn chuỗi đã có đơn vị giữ nguyên cả chữ thường. Hai chuỗi chỉ có tiền tố cần bổ sung đơn vị.

| Loại | Nhập | Kết quả chính xác | Lý do |
|---|---|---|---|
| capacitor | 10uf | `C1 10uf` | u là tiền tố, f là đơn vị |
| dc-voltage | 5v | `V1 5v` | v đã là volt |
| ac-voltage | 1khz | `V1 1khz` | mainValue là frequency |
| resistor | 100ohms | `R1 100ohms` | nhận từ ohms |
| resistor | 4.7k | `R1 4.7kΩ` | chỉ có kilo |
| capacitor | 10f | `C1 10fF` | f đơn lẻ được parse thành femto |

### `app/src/test/java/circuitsim/app/SimulationControllerTest.java`

- L21 · `final class SimulationControllerTest`
- L22 · `private static Circuit simpleDivider()`
- L34 · `void runPauseTickAndResetTransitionsWork()`
- L61 · `void emptyCircuitStaysStoppedWithErrorProblems()`
- L73 · `void stopsAtConfiguredStopTime()`

`simpleDivider` dựng mạch gồm `dc-voltage`, `resistor`, `ground` nối vòng kín (đường dây vòng qua `(0,-4)→(10,-4)` và `(4,4)→(20,4)` để không chập chân). Ba test kiểm vòng chuyển trạng thái `RUNNING → PAUSED → STOPPED` sau `run`/`tick`/`pause`/`reset`, mạch rỗng giữ `STOPPED` kèm `Problem` lỗi, và mô phỏng tự dừng (`PAUSED`) khi chạm `stopTime`.

**Kiểm tra thủ công bổ sung, chưa được các test trên xác nhận**

| Thao tác | Dấu hiệu cần quan sát |
|---|---|
| Sửa một giá trị khi pause, sau đó Run | Không còn số đo của phiên cũ, thời gian chạy lại từ đầu. |
| Giữ Space, kéo rồi nhả. Lặp bằng cách chỉ nhấn nhả. | Lần đầu chỉ pan, lần sau Run/Pause. Thử mất focus và nhập Space trong TextField. |
| Kéo từ chân tới giữa một dây, rồi tạo hai dây chỉ cắt ở nội đoạn | Chữ T có chấm, giao cắt thuần không có chấm. Kiểm sau khi xoay và zoom. |
| Chạy mạch có nhiều bước, stopTime không chia hết cho dt | Có thể vượt mốc dưới một bước trong trường hợp bước đều. 8 ms không bảo đảm toàn frame dưới 8 ms. |
| Tạo lỗi khi chạy rồi chọn dòng lỗi | latest=null, giữ nhãn thời gian cũ, không đọc connectivity cũ cho số đo. Run tiếp buộc biên dịch lại. |
| Xoay FF đủ bốn hướng, đổi zoom từ 0.25 đến 4 | Nhãn CLK và chân phải theo tọa độ registry, chữ không xoay ngược. Kiểm cả các vòng chân lẻ và vùng bắt chuột. |

