# 01 · Core — Từ tọa độ lưới đến mạch thực thi

## 1. Vai trò kiến trúc và đồ thị phụ thuộc

Trong `settings.gradle.kts`, dự án `circuitsim` gồm ba module, dùng Foojay resolver 1.0.0. `build.gradle.kts` ở gốc cấu hình Java **25**, UTF-8, `-Xlint:all,-serial,-this-escape`, Maven Central, JUnit BOM 5.14.5, Jupiter và launcher chạy qua JUnit Platform. `app/build.gradle.kts` dùng `implementation(project(":core"))`, `core/build.gradle.kts` dùng `java-library`, `api(project(":engine"))` và `implementation("com.fasterxml.jackson.core:jackson-databind:2.18.3")` nên App thấy cả kiểu Engine. `engine/build.gradle.kts` chỉ có chú thích, nhận plugin Java từ gốc. Chiều phụ thuộc biên dịch là **:app → :core → :engine**. Bản ZIP mang mã commit `f64a26dab73e5dbcd9373598b6b9593b073daf65`. Các số dòng dưới đây tính từ 1 trong bản ZIP, tính cả chú thích. Các danh sách khai báo giữ tên và kiểu tham số, lược thân hàm và annotation. Trường của record là final, có accessor cùng tên. `final` trên tham chiếu không khóa nội dung đối tượng.

Trong `circuitsim.core`, `model` giữ dữ liệu hình học và chuỗi nhập. `parts` diễn giải chúng bằng định nghĩa chân, thuộc tính và factory Engine. `edit` dùng cả hai để sửa mạch. `netlist` biến mạch thành đồ thị rồi gán chỉ số cho hai bộ mô phỏng. `Circuit` không phát sự kiện. App bọc thay đổi bằng `Document`. Không kiểu nào ở đây cần JavaFX.

```mermaid
flowchart TD
 A[Document] --> B[Edits]
 B --> C[Circuit]
 B --> D[Parts]
 C --> E[Connectivity]
 D --> E
 E --> F[CircuitCompiler.Run]
 D --> F
 F --> G[CompiledCircuit]
 G --> H[Simulator]
 G --> I[Snapshot]
```

Mũi tên trên diễn tả luồng dữ liệu. Điểm đặt breakpoint khi kết nối sai là `pinPosition → Connectivity.netOf → Run.analyse → Run.build → snapshot`. Ghi riêng số chân, số net hình học và chỉ số Engine ở mỗi bước.

## 2. Cấu trúc dữ liệu và bất biến

| Đối tượng | Ai được sửa | Điều phải giữ |
|---|---|---|
| Circuit | Chủ sở hữu danh sách trực tiếp | Thứ tự component và wire có ý nghĩa. Sao chép trước khi kéo thử hoặc biên dịch. |
| Component, Point, Wire, SimulationSettings | Tạo giá trị mới | Vị trí nguyên theo ô. Hướng tính theo phần tư vòng. Không có ID riêng cho dây. |
| PartDef, PropertyDef, PinDef | Đăng ký một lần khi nạp Parts (`PropertyDef` nạp từ `part-properties.json` qua Jackson) | Thứ tự chân là hợp đồng với builder, Symbols và trình kiểm tra. |
| Connectivity, Run | Dựng lại cho từng cấu trúc | Wire index chỉ hợp lệ với đúng danh sách đã phân tích. Run giữ bộ đếm nên chỉ dùng một lần. |
| CompiledCircuit, Binding | Một luồng điều khiển phiên chạy | Element mang trạng thái riêng. Đổi công tắc lúc chạy không ghi ngược thuộc tính ban đầu. |
| Problem, Result, Snapshot | Công bố qua bản sao cấu trúc | Result vẫn trỏ tới phiên chạy có thể thay đổi. Snapshot chụp số đo độc lập. |

Không có khóa, kiểm tra thread hay transaction. `Circuit.copy()` đủ để tách danh sách nhờ các phần tử bất biến. Đọc đồng thời lúc `relocate` thay component từng phần có thể thấy dây cũ với chân mới. Với record chứa mảng như `PartDef` và `Snapshot`, `equals` mặc định so mảng theo tham chiếu. Dùng so sánh phần tử khi kiểm thử.

## 3. Phân tích từng tệp và phương thức

### `core/src/main/java/circuitsim/core/model/Point.java`

- L3 · `public record Point(int x, int y)`
- L4 · `public Point plus(int dx, int dy)`
- L6 · `public Point rotate(int quarterTurns)`

`plus` cộng từng tọa độ bằng int, không kiểm tra tràn. `rotate` lấy `floorMod(quarterTurns,4)`. Bốn kết quả lần lượt là $(x,y),(-y,x),(-x,-y),(y,-x)$. Lượt 0 trả chính đối tượng. Với trục y màn hình hướng xuống, lượt 1 quay thuận chiều kim đồng hồ.

### `core/src/main/java/circuitsim/core/model/Component.java`

- L8 · `public record Component(String id, String type, int x, int y, int rotation, Map<String, String> properties)`
- L9 · `public Component`
- L20 · `public String property(String key)`
- L22 · `public Component withPosition(int nx, int ny)`
- L24 · `public Component withRotation(int r)`
- L26 · `public Component withProperty(String key, String value)`

Constructor từ chối id null/trắng bằng `IllegalArgumentException`, yêu cầu type khác null, chuẩn hóa rotation kể cả âm. Sao chép theo thứ tự vào LinkedHashMap, cấm khóa và giá trị null rồi bọc chỉ đọc. Type lạ hoặc thuộc tính sai cú pháp vẫn tạo được. `property` trả null khi thiếu. `withPosition` và `withRotation` giữ các trường còn lại. `withProperty` chép map, đặt đè rồi qua constructor. Phải `replace` để thay bản ghi trong mạch.

### `core/src/main/java/circuitsim/core/model/SimulationSettings.java`

- L3 · `public record SimulationSettings(double timeStep, double stopTime, double speed)`
- L4 · `public static final SimulationSettings DEFAULT = new SimulationSettings(10e-6, 0, 10e-3)`
- L6 · `public SimulationSettings`

Ba số đều hữu hạn. `timeStep` và `speed` dương, `stopTime` không âm. Mặc định $10^{-5}$ s mỗi bước, 0 nghĩa là không giới hạn dừng ở App, $0.01$ giây mô phỏng mỗi giây danh định. Không ép thời điểm dừng là bội của bước.

### `core/src/main/java/circuitsim/core/model/Circuit.java`

- L8 · `public final class Circuit`
- L9 · `private final List<Component> components`
- L10 · `private final List<Wire> wires`
- L11 · `private SimulationSettings settings`
- L13 · `public Circuit()`
- L17 · `public Circuit(List<Component> components, List<Wire> wires, SimulationSettings settings)`
- L23 · `public List<Component> components()`
- L25 · `public List<Wire> wires()`
- L27 · `public SimulationSettings settings()`
- L29 · `public void setSettings(SimulationSettings settings)`
- L31 · `public Circuit copy()`
- L33 · `public Optional<Component> find(String id)`
- L37 · `public void replace(Component updated)`
- L47 · `public String nextId(String prefix)`
- L65 · `public boolean equals(Object o)`
- L71 · `public int hashCode()`

Constructor rỗng dùng DEFAULT. Constructor đủ sao danh sách vào hai ArrayList và kiểm tra settings khác null. `components`, `wires` trả danh sách sống, không chặn phần tử null hay tên trùng. `settings` đọc và `setSettings` thay tham chiếu khác null. `find` trả Optional đầu tiên đúng ID. `replace` thay đúng vị trí đầu tiên hoặc ném IllegalArgumentException. `copy` không giữ alias danh sách.

`nextId` duyệt hậu tố sau prefix bằng `Long.parseLong`, bỏ qua lỗi, lấy lớn nhất từ mốc 0 rồi tăng đến tên chưa dùng. R1,R3 sinh R4, xóa R3 có thể tái dùng tên. Không bảo vệ tràn long. `equals` và `hashCode` gồm cả hai danh sách có thứ tự và settings, nên sửa mạch khi đang dùng làm khóa hash sẽ phá tra cứu.

### `core/src/main/java/circuitsim/core/model/Wire.java`

- L6 · `public record Wire(List<Point> points)`
- L7 · `public Wire`
- L18 · `public Point start()`
- L20 · `public Point end()`
- L22 · `public Wire translate(int dx, int dy)`
- L26 · `public boolean contains(Point p)`
- L33 · `public boolean passesThrough(Point p)`
- L37 · `public static boolean onSegment(Point a, Point b, Point p)`
- L43 · `private static boolean between(int v, int a, int b)`
- L45 · `public static Wire route(List<Point> raw)`

`List.copyOf` chặn null. Cần ít nhất hai điểm, hai điểm kề khác nhau và chung đúng một trong hai tọa độ. Cho phép tự cắt và quay đầu. `start/end` lấy hai đầu, `translate` dịch mọi điểm. `between` tính cả biên theo min/max. `onSegment` kiểm tra trục cố định và khoảng còn lại. `contains` quét mọi đoạn. `passesThrough` yêu cầu có chứa nhưng điểm không xuất hiện trong toàn danh sách đỉnh.

`route` thực hiện hai lượt. Từ $(x_0,y_0)$ tới $(x_1,y_1)$ chéo thì thêm $(x_1,y_0)$ trước. Tiếp đó bỏ bản sao liên tiếp và bỏ b trong a,b,p thẳng hàng nếu b nằm giữa a,p. Đường quay ngược 0→5→2 giữ 5. Dưới hai điểm trả null. Xóa điểm thẳng hàng cũng xóa khả năng nối một chân tại điểm đó nếu không có đỉnh dây nào khác.

### `core/src/main/java/circuitsim/core/edit/Edits.java`

- L19 · `public final class Edits`
- L20 · `private Edits()`
- L22 · `public static Component place(Circuit c, String type, int x, int y, int rotation)`
- L29 · `public static void move(Circuit c, Set<String> componentIds, Set<Wire> wires, int dx, int dy)`
- L34 · `public static void rotate(Circuit c, Set<String> componentIds)`
- L38 · `private static void relocate(Circuit c, Set<String> ids, Set<Wire> selectedWires, UnaryOperator<Component> change, UnaryOperator<Wire> wireChange)`
- L123 · `private static List<Wire> splitAt(Wire w, List<Wire> allWires, Set<Point> allPins)`
- L167 · `private static Point delta(Point from, Point to)`
- L169 · `public static void delete(Circuit c, Set<String> componentIds, Set<Wire> wires)`

`place` tra Parts, cấp tên theo prefix, lấy mặc định và append. `delete` loại tất cả ID và dây thuộc hai tập, có thể để dây cụt. Dây so theo chuỗi điểm có thứ tự nên hai dây giống hệt cùng bị chọn. `move` bỏ qua delta 0, còn lại truyền hai phép dịch. `rotate` tăng một lượt quanh gốc riêng của mỗi component, tập dây chọn rỗng.

**Trình tự của relocate**

1. Tính vị trí cũ của mọi chân. Ghi chân đứng yên vào `stationaryPins`, mỗi tọa độ di chuyển ánh xạ tới danh sách đích `pinMoves` theo thứ tự component và chân. Thay component ngay trong danh sách.
2. Lưu tất cả đỉnh cũ vào `wireVertices`. Chỉ gọi `splitAt` cho dây không được chọn có đầu hoặc cuối bị kéo. Với từng đoạn, tìm đỉnh của dây khác theo phép so đối tượng `other != w` nằm hẳn bên trong, sắp theo $|x-x_a|+|y-y_a|$, cắt và dùng lại mỗi mốc làm đầu đoạn sau. Tại góc có sẵn, cắt nếu có chân cũ hoặc dây khác chứa góc. Chân đơn thuần giữa đoạn không tạo vết cắt.
3. Dây chọn được biến đổi trọn vẹn. Dây không có đầu di chuyển được giữ và ghi vào `stationaryWires`. Nếu cả hai đầu có cùng `delta` (đích đầu tiên trừ gốc), dịch cả đoạn. Các trường hợp còn lại thay đầu tương ứng bằng đích đầu tiên, giữ điểm giữa rồi route, bỏ kết quả null.
4. Khử trùng đích từng gốc. Nếu có chân đứng yên, đỉnh dây đứng yên, hoặc dây đứng yên đi qua **và** gốc là đỉnh dây cũ, nối gốc tới từng đích khác nó. Nếu không còn điểm neo và có nhiều đích, nối đích đầu với các đích sau. Cuối cùng clear rồi addAll. Thứ tự cầu nối phụ thuộc HashMap, không dùng nó làm định danh.

Ví dụ dây (4,0)–(10,0) có nhánh tại (7,0). Kéo đầu trái xuống 2 tạo đoạn (4,2)→(7,2)→(7,0), giữ (7,0)→(10,0). Nếu bỏ bước tách, điểm gấp mới sẽ dời sang x=10 và mất nhánh. Thuật toán không tìm đường tránh vật cản. Đỉnh mới vẫn có thể chạm dây ngoài ý muốn.

### `core/src/main/java/circuitsim/core/parts/PinDef.java`

- L5 · `public record PinDef(String name, int x, int y, Kind kind)`
- L6 · `public enum Kind`
- L9 · `public boolean isDigital()`
- L12 · `public Point offset()`
- L14 · `static PinDef analog(String name, int x, int y)`
- L16 · `static PinDef in(String name, int x, int y)`
- L18 · `static PinDef out(String name, int x, int y)`

`analog/in/out` là factory nội bộ lần lượt gán ANALOG, DIGITAL_IN, DIGITAL_OUT. `Kind.isDigital` đúng với hai loại sau. `offset` tạo Point cục bộ. Constructor mặc định không kiểm tra tên hoặc kind.

### `core/src/main/java/circuitsim/core/parts/PropertyDef.java`

- L6 · `public record PropertyDef(String key, String label, String defaultValue, String unit, Kind kind, List<String> choices)`
- L7 · `public enum Kind`
- L14 · `public PropertyDef`
- L27 · `public String validate(String text)`

Compact constructor kiểm tra `Objects.requireNonNull` cho `key`, `label`, `kind`, `defaultValue`; chuẩn hóa `unit` null thành `""` và `choices` null thành `List.of()` (ngược lại sao bằng `List.copyOf`). Với `Kind.CHOICE`, constructor chặn danh sách rỗng bằng `IllegalArgumentException` và tự gán `defaultValue = choices.getFirst()` khi thiếu. Nhờ vậy Jackson có thể deserialize trực tiếp từng phần tử JSON vào record `PropertyDef` mà không cần DTO trung gian hay 4 factory method cũ (`number`, `positive`, `flag`, `choice`). `validate` báo chuỗi lỗi nếu null, strip hai đầu, so `BOOLEAN` đúng chữ thường và `CHOICE` đúng chữ hoa/thường; kiểu số chuyển lỗi parse từ `Values.parse` thành thông báo, trả null khi hợp lệ. Đơn vị chỉ phục vụ hiển thị.

### `core/src/main/java/circuitsim/core/parts/PartPropertiesLoader.java` và `part-properties.json`

- L14 · `final class PartPropertiesLoader`
- L15 · `private static final String RESOURCE = "/circuitsim/core/parts/part-properties.json"`
- L16 · `private static final TypeReference<Map<String, List<PropertyDef>>> SCHEMA = new TypeReference<>() {}`
- L18 · `private PartPropertiesLoader()`
- L20 · `static Map<String, List<PropertyDef>> load()`

Tệp `core/src/main/resources/circuitsim/core/parts/part-properties.json` (UTF-8, giữ nguyên ký tự `Ω` của điện trở) lưu cấu hình thuộc tính cho toàn bộ 22 loại linh kiện dưới dạng `{ "<partId>": [ { key, label, defaultValue, unit, kind, choices? } ] }`. `load()` mở resource từ classpath (ném `IllegalStateException` nếu thiếu), parse bằng `new ObjectMapper().readValue(in, SCHEMA)`, sao chép sang `LinkedHashMap` chỉ đọc kèm `List.copyOf` từng danh sách và chạy `p.validate(p.defaultValue())` ngay khi nạp để phát hiện sớm mặc định sai. Lỗi đọc I/O được bọc thành `UncheckedIOException`.

### `core/src/main/java/circuitsim/core/parts/Values.java`

- L7 · `public final class Values`
- L8 · `private static final Pattern NUMBER`
- L12 · `private Values()`
- L14 · `public static double parse(String text)`
- L28 · `public static boolean hasUnit(String text)`
- L34 · `private static double multiplier(String p)`
- L50 · `private static final String[] PREFIXES = {"f", "p", "n", "µ", "m", "", "k", "M", "G", "T"}`
- L52 · `public static String format(double v, String unit)`

`NUMBER` buộc khớp toàn bộ bằng matches. Nhóm 1 cho dấu tùy chọn, số như 1., .5, 1.2 và số mũ e/E có thể kèm dấu. Nhóm 2 và 3 tùy chọn, có thể cách nhau bằng khoảng trắng.

| Tiền tố của multiplier | f | p | n | u, µ, μ | m | k,K | M, meg, Meg, MEG | G | T |
|---|---|---|---|---|---|---|---|---|---|
| Lũy thừa của 10 | −15 | −12 | −9 | −6 | −3 | 3 | 6 | 9 | 12 |

`parse` bác null/trắng, sai cú pháp hoặc kết quả không hữu hạn sau nhân. Underflow về 0 vẫn hợp lệ với NUMBER. Đơn vị gồm ohm/Ohm/OHM có thể thêm s thường, Ω/Ω, Hz/hz/HZ và F,H,V,A,S hai dạng hoa thường. `hasUnit` chỉ kiểm tra nhóm 3, không thử độ hữu hạn. `10f` là femto, `10uf` là microfarad. `5V` vẫn qua kiểm tra giá trị điện trở vì không kiểm tra thứ nguyên.

`format` xử lý trước NaN thành —, vô cực thành ±∞ (dương in ∞), 0 chỉ thêm đơn vị nếu có. Còn lại $e=\mathrm{clamp}(\lfloor\log_{10}|v|/3\rfloor,-5,4)$, $s=v/1000^e$. Nếu $|s|\ge999.5$ và e<4, tăng e rồi tính lại. Dùng Locale.ROOT, 0 chữ số thập phân từ 99.95, 1 từ 9.995, còn lại 2. Ghép `PREFIXES[e+5]` và unit (null thành rỗng), thêm khoảng cách khi hậu tố khác rỗng. Định dạng làm tròn nên không dùng để lưu trạng thái.

### `core/src/main/java/circuitsim/core/parts/PartDef.java`

- L10 · `public record PartDef(String id, String name, String category, String prefix, List<PinDef> pins, List<PropertyDef> properties, int[] bounds, int[][] dcPaths, boolean sourceLike, String mainValue, Builder builder)`
- L14 · `public interface Builder`
- L15 · `Binding build(BuildContext ctx)`
- L18 · `public PartDef`
- L28 · `public int[] bounds()`
- L31 · `public int[][] dcPaths()`
- L37 · `public boolean isDigital()`
- L41 · `public PropertyDef property(String key)`
- L45 · `public Map<String, String> defaultProperties()`
- L51 · `public Point pinPosition(Component c, int i)`
- L56 · `public int[] worldBounds(Component c)`
- L64 · `public boolean isGround()`

Sao pins/properties, clone bounds và từng hàng dcPaths ở đầu vào và accessor. `property` lấy khóa đầu hoặc null, `defaultProperties` trả map mới theo thứ tự khai báo. `isDigital` đòi ít nhất một chân số và không có chân analog. `isGround` so ID. `pinPosition` tính $P=C+R_r p$. `worldBounds` quay hai góc đối diện, lấy min/max từng trục rồi dịch, đúng vì chỉ quay bội 90°. Không kiểm tra độ dài bounds, chỉ số dcPaths hay mainValue. `Builder.build` trả Binding và có thể thêm element qua context.

### `core/src/main/java/circuitsim/core/parts/BuildContext.java`

- L6 · `public interface BuildContext`
- L7 · `String name()`
- L9 · `int node(int pin)`
- L11 · `int net(int pin)`
- L13 · `double number(String key)`
- L15 · `boolean flag(String key)`
- L17 · `String text(String key)`
- L19 · `void add(AnalogElement e)`
- L21 · `void add(DigitalElement e)`

`name` trả ID instance. `node/net` nhận **chỉ số chân** từ 0, trả chỉ số analog/digital. `text/number/flag` đọc khóa trong cùng component. Hai overload `add` đăng ký element theo miền. Việc trả Binding riêng không tự đăng ký element.

### `core/src/main/java/circuitsim/core/parts/Binding.java`

- L6 · `public interface Binding`
- L7 · `Binding NONE = new Binding() {}`
- L9 · `default AnalogElement measured()`
- L11 · `default boolean toggleable()`
- L13 · `default void toggle(Simulator sim)`
- L15 · `default boolean isOn()`

`NONE` là đối tượng dùng chung với `measured` null, `toggleable/isOn` false, `toggle` rỗng. Binding có đo phải trả đúng instance đã add. Binding công tắc đóng trên instance đó để các lần đọc phản ánh cùng phiên.

### `core/src/main/java/circuitsim/core/parts/Parts.java`

- L31 · `public final class Parts`
- L32 · `public static final String GROUND = "ground"`
- L33 · `public static final String VOLTAGE_PROBE = "voltage-probe"`
- L34 · `public static final String AMMETER = "ammeter"`
- L35 · `public static final String LAMP = "lamp"`
- L36 · `public static final String LED = "led"`
- L38 · `public static final Map<String, Double> LED_COLORS`
- L41 · `private static final Map<String, PartDef> BY_ID = new LinkedHashMap<>()`
- L42 · `private static final int[][] TWO_PIN_PATH = {{0, 1}}`
- L43 · `private static final int[][] NO_PATH = {}`
- L44 · `private static final int[] TWO_PIN_BOUNDS = {0, -1, 4, 1}`
- L46 · `private Parts()`
- L48 · `public static Collection<PartDef> all()`
- L50 · `public static Optional<PartDef> find(String id)`
- L52 · `public static PartDef get(String id)`
- L58 · `private static void register(PartDef d)`
- L62 · `private static List<PropertyDef> propertiesFor(Map<String, List<PropertyDef>> defs, String id)`
- L68 · `private static Binding fixed(AnalogElement e)`
- L70 · `public AnalogElement measured()`
- L74 · `private static Binding twoPinSource(BuildContext ctx, Function<BuildContext, Waveform> waveform)`
- L80 · `private static Binding gate(BuildContext ctx, Gate.Type type, int inputs)`
- L87 · `private static final double LED_CURRENT_AT_VF = 0.01`
- L88 · `private static final double LED_EXP_ARG_AT_VF = 30`
- L90 · `private static double ledEmission(String color)`
- L95 · `private static double ledSaturationCurrent()`
- L99 · `static { … }`
- L149 · `public AnalogElement measured()`
- L150 · `public boolean toggleable()`
- L151 · `public boolean isOn()`
- L152 · `public void toggle(Simulator sim)`
- L211 · `public boolean toggleable()`
- L212 · `public boolean isOn()`
- L213 · `public void toggle(Simulator sim)`

Trong khối `static`, `Parts` gọi `PartPropertiesLoader.load()` đúng một lần và lấy danh sách thuộc tính qua `propertiesFor(props, id)` cho đủ 22 loại linh kiện (ném `IllegalStateException` nếu JSON thiếu khóa cho bất kỳ part ID nào). `BY_ID` là LinkedHashMap riêng. `register` put rồi ném IllegalStateException nếu trùng khi khởi tạo lớp. `all` là view chỉ đọc theo thứ tự đăng ký, `find` trả Optional, `get` ném IllegalArgumentException nếu thiếu. `fixed` chỉ override measured. `twoPinSource` tạo VoltageSource bằng waveform factory, add rồi fixed. `gate` dùng các chân đầu làm input và chân ngay sau làm output. Bảng dùng dấu ★ chỉ mainValue, + sau khóa nghĩa là POSITIVE. Các chân đôi mặc định ở (0,0),(4,0), bounds [0,−1,4,1]. Đường DC 01 nghĩa là `{{0,1}}`. Ký hiệu ∅ tương ứng NO_PATH.

| ID / prefix | Chân theo thứ tự và thuộc tính | Builder và đường DC |
|---|---|---|
| resistor / R | a,b · resistance+ 1k Ω ★ | Resistor, 01 |
| capacitor / C | a,b · capacitance+ 1u F ★, initialVoltage 0 V | Capacitor, ∅ |
| inductor / L | a,b · inductance+ 1m H ★, initialCurrent 0 A | Inductor, 01 |
| dc-voltage / V | +,− · voltage 5 V ★ | Waveform.Dc, 01, sourceLike |
| ac-voltage / V | +,− · amplitude+ 1 V, frequency+ 1k Hz ★, offset 0 V | Waveform.Sine theo thứ tự trên, 01, sourceLike |
| ground / GND | gnd(0,0), [−1,0,1,2] | NONE, 0 nối −1 |
| switch / S | a,b · closed false | Switch, 01 kể cả khi mở. measured và isOn đọc s, toggle đảo setClosed |
| diode / D | anode,cathode · is+ 10f A, n+ 1 | Diode, 01 |
| led / D | anode,cathode · color ★ mặc định red | Diode, 01 |
| opamp / U | +(0,−1), −(0,1), out(4,0), [0,−2,4,2] · gain+ 100k, vPos 15 V, vNeg −15 V | OpAmp, chỉ 2 nối −1 |
| ammeter / A | in,out | VoltageSource Dc(0), 01, sourceLike |
| voltage-probe / P | in(0,0), [0,−2,2,0] | NONE, ∅ |
| and, or, xor / G | A(0,−1), B(0,1), Y(4,0), [0,−2,4,2] | Gate theo Type, hai input |
| not, buffer / G | A,Y | Gate một input |
| logic-switch / SW | Y(2,0), [−1,−1,2,1] · on false | LogicInput, isOn đọc isHigh, toggle gọi set với digital |
| clock / CLK | Y như SW · frequency+ 1 Hz ★ | Clock |
| lamp / L | A(0,0), [0,−1,3,1] | NONE, chỉ đọc net |
| dff / FF | D(0,0), CLK(0,2), Q(5,0), Q̅(5,2) | FlipFlop.Type.D, input 0,1 |
| jkff / FF | J(0,0), CLK(0,1), K(0,2), Q và Q̅ như D | FlipFlop.Type.JK, input 0,1,2 |

Hai FF có bounds [0,−1,5,3]. FF và Gate dùng `delay` dương 10n s. Tất cả Logic không có dcPaths và không đo dòng. Enum chính xác cho D là `FlipFlop.Type.D`. Các prefix dùng chung có chung dãy ID. Khi thêm loại, đồng bộ category của palette, hình ký hiệu, mainValue, hướng chân và kiểm tra vòng nguồn.

`LED_COLORS` cho red 1.8, green 2.1, yellow 2.0, blue/white 3.0 V. `ledEmission` lấy mặc định 1.8 nếu thiếu màu và tính $n=V_f/(30\cdot0.025852)$. `ledSaturationCurrent` lấy $I_s=0.01/e^{30}$. Theo Shockley, $I(V_f)=0.01(1-e^{-30})$ A. Màu ảnh hưởng đặc tuyến điện. Giá trị ngoài choices thường bị chặn trước khi tới fallback.

### `core/src/main/java/circuitsim/core/netlist/Connectivity.java`

- L17 · `public final class Connectivity`
- L18 · `public record PinRef(String componentId, int pin)`
- L20 · `private final Map<PinRef, Integer> pinNet = new HashMap<>()`
- L21 · `private final int[] wireNet`
- L22 · `private final int netCount`
- L23 · `private final List<Point> junctions = new ArrayList<>()`
- L24 · `private final Set<PinRef> unconnected = new LinkedHashSet<>()`
- L25 · `private final List<List<PinRef>> netPins = new ArrayList<>()`
- L27 · `private Connectivity(Circuit c)`
- L86 · `public static Connectivity of(Circuit c)`
- L88 · `public int netCount()`
- L90 · `public int netOf(String componentId, int pin)`
- L96 · `public int netOfWire(int wireIndex)`
- L98 · `public List<PinRef> pinsOf(int net)`
- L100 · `public List<Point> junctions()`
- L102 · `public Set<PinRef> unconnectedPins()`
- L104 · `private static final class UnionFind`
- L105 · `private final int[] parent`
- L107 · `UnionFind(int n)`
- L112 · `int find(int i)`
- L120 · `void union(int a, int b)`

`of` tạo mới. Constructor đánh số liên tiếp P chân theo thứ tự component, rồi W dây từ P. `PinRef` dùng ID và vị trí trong pins. `UnionFind` khởi tạo parent[i]=i, `find` nhảy lên ông và nén đường, `union` ghép gốc thứ nhất vào gốc thứ hai, không xếp hạng.

1. Gom `pinsAt` theo Point, hợp nhất các chân đồng tọa độ.
2. Với mỗi **đỉnh** p dây w, hợp nhất w với các chân tại p và mọi dây khác có `contains(p)`. Hai nội đoạn cắt nhau không được xét nếu không có đỉnh. Dây chồng nhau có đầu thuộc đoạn kia sẽ nối.
3. `directions` cộng 1 cho đầu, 2 cho đỉnh trong, thêm 2 mỗi khi gặp dây khác đi xuyên p. Cộng số chân tại đó. Từ 3 trở lên vẽ chấm. Ba chân trùng không có dây cũng có chấm. Đây là phép đếm lượt, có thể đếm lặp khi nhiều dây cùng chạm một dây xuyên qua. Thứ tự chấm theo HashMap.
4. Duyệt lại các phần tử theo chỉ số, cấp net liên tục từ 0 cho mỗi root mới. Lập pinNet, netPins và wireNet. `unconnectedPins` gồm chân có tổng số chân trên net ≤1 dù có dây. `netCount` tính cả dây riêng. `netOf` báo IllegalArgumentException cho chân lạ. `netOfWire` và `pinsOf` dùng chỉ số trực tiếp. `pinsOf/junctions/unconnectedPins` trả bản sao không sửa được.

Với V đỉnh, kiểm tra mỗi đỉnh với tất cả các đoạn có thể tốn $O(V^2)$ ngoài chi phí union-find. Khi kéo chậm, kiểm tra cả số lần App dựng lại Connectivity.

### `core/src/main/java/circuitsim/core/netlist/Problem.java`

- L5 · `public record Problem(Severity severity, String message, String hint, List<String> componentIds)`
- L6 · `public enum Severity`
- L8 · `public Problem`
- L12 · `public static Problem error(String message, String hint, List<String> ids)`
- L16 · `public static Problem warning(String message, String hint, List<String> ids)`
- L20 · `public boolean isError()`

`error/warning` gắn Severity, message, hint và danh sách ID sao bằng copyOf. `isError` so ERROR. Danh sách rỗng là chẩn đoán toàn mạch. Không có tọa độ hoặc ID dây trong Problem.

### `core/src/main/java/circuitsim/core/netlist/CircuitCompiler.java`

- L26 · `public final class CircuitCompiler`
- L27 · `public record Result(List<Problem> problems, CompiledCircuit compiled)`
- L28 · `public Result`
- L32 · `public boolean ok()`
- L35 · `private CircuitCompiler()`
- L37 · `static String validateCrossProperties(PartDef def, Component c)`
- L45 · `public static List<Problem> check(Circuit circuit)`
- L49 · `public static Result compile(Circuit circuit)`
- L58 · `static class PropertyReader implements BuildContext`
- L59 · `private final PartDef def`
- L60 · `private final Component component`
- L62 · `PropertyReader(PartDef def, Component component)`
- L67 · `public String name()`
- L69 · `public String text(String key)`
- L79 · `public double number(String key)`
- L81 · `public boolean flag(String key)`
- L83 · `public int node(int pin)`
- L85 · `public int net(int pin)`
- L87 · `public void add(AnalogElement e)`
- L89 · `public void add(DigitalElement e)`
- L92 · `private static final class Run`
- L93 · `private final Circuit circuit`
- L94 · `private final List<Component> parts = new ArrayList<>()`
- L95 · `private Connectivity con`
- L96 · `private int[] analogNode`
- L97 · `private int[] digitalNet`
- L98 · `private int analogCount`
- L99 · `private int digitalCount`
- L101 · `Run(Circuit circuit)`
- L103 · `List<Problem> analyse()`
- L283 · `private static int find(int[] set, int i)`
- L288 · `private static String nodeName(int node)`
- L290 · `CompiledCircuit build(List<Problem> problems)`
- L298 · `public int node(int pin)`
- L300 · `public int net(int pin)`
- L302 · `public void add(AnalogElement e)`
- L304 · `public void add(DigitalElement e)`

`check` chỉ gọi `new Run(circuit).analyse()`. `compile` tạo Run khác, dừng với compiled null nếu có ERROR, còn lại sao danh sách để build có thể bổ sung lỗi. `Result` sao problems và `ok` chỉ thử compiled khác null. Không giải điểm làm việc trong hai API.

**Pha đọc.** `PropertyReader` giữ def/component. `text` lấy giá trị cụ thể, nếu thiếu thì tra mặc định hoặc báo No property, sau đó strip. `number` dùng Values.parse, `flag` dùng Boolean.parseBoolean. `name` là id. node, net và cả hai add ném UnsupportedOperationException cho đến khi build override. `validateCrossProperties` chỉ kiểm tra opamp có vPos > vNeg.

**Pha analyse.** Theo đúng thứ tự dừng của Run:

1. Mạch không có component trả lỗi ngay. Ghi nhận trùng ID, bỏ qua type lạ sau khi báo lỗi. Kiểm từng property khai báo kể cả khi dùng mặc định. Bỏ qua khóa thừa. Nếu không lỗi riêng mới xét cặp rail. Thu các part biết loại. Có bất cứ lỗi nào ở đây sẽ bỏ qua toàn bộ topology.
2. Dựng con. Trên từng net ghi isAnalog, isDigital, isGround, hasNonGroundAnalog (loại cả ground và voltage-probe), netParts và netDrivers là tập ID. Chung hai miền là lỗi. Nhiều DIGITAL_OUT thuộc nhiều ID là warning. Hai output cùng ID không làm tăng kích thước tập.
3. Khởi tạo hai mảng ánh xạ −1. Mọi net ground analog quy về node 0 dù hình học rời nhau. `anyGround` chỉ bật khi cùng net có chân analog thực ngoài probe và ground. Analog còn lại cấp ++analogCount từ 1 và bật anyAnalog. Digital cấp digitalCount++ từ 0. Dây trống giữ cả hai −1. anyAnalog mà thiếu anyGround báo lỗi. Nếu không có node analog dương, không net số và toàn ground/probe thì báo nothing active.
4. Mỗi chân lẻ trừ DIGITAL_OUT nhận warning. Đến đây nếu có ERROR thì dừng. Các lần kiểm tra lại sau sửa có thể phát hiện thêm lỗi.
5. `loopSet` gồm node 0 đến analogCount. Với opamp, coi output chân 2 như cạnh tới ground. Output bằng 0 là short, cùng gốc với 0 là loop. Với sourceLike, hai chân cùng node là short, khác node nhưng cùng gốc là loop. Nếu hợp lệ thì union. Kiểm theo thứ tự nên thường ID thứ hai bị đánh dấu. `find` cũng nén đường bằng ông. Vòng này chỉ xét ràng buộc nguồn lý tưởng.
6. `dcSet` khởi tạo độc lập. Trong mỗi hàng dcPaths, −2 là sentinel chưa có first, pin âm quy về ground, bỏ qua node âm, ghép tất cả node với first. Khi anyGround, cảnh báo floating cho node dương khác gốc 0 và net có hơn một chân. `nodeName` trả N kèm số. Cảnh báo chỉ dựa trên đường dẫn khai báo, không chứng minh ma trận khả nghịch.

**Pha build.** Với từng part, tạo lớp con ẩn danh của PropertyReader. `node` ép số âm lên 0 bằng max, `net` trả thẳng ánh xạ số. Dùng nhầm miền có thể biến chân thành ground hoặc −1. Hai add append vào hai danh sách. Lưu binding theo ID. Bắt IllegalArgumentException từ builder đầu tiên, thêm Problem rồi trả null. Lỗi khi tạo solver ngoài khối này có thể truyền ra ngoài. Có node dương hoặc analog element thì tạo AnalogSolver với names[0]=ground, kế tiếp N1… Có net số hoặc digital element thì tạo DigitalSimulator rồi add lần lượt. Simulator nhận hai tham chiếu có thể null và tự reset. Trả CompiledCircuit cùng settings tại lúc build.

### `core/src/main/java/circuitsim/core/netlist/CompiledCircuit.java`

- L15 · `public final class CompiledCircuit`
- L16 · `private final Simulator simulator`
- L17 · `private final Connectivity connectivity`
- L18 · `private final int[] analogNode`
- L19 · `private final int[] digitalNet`
- L20 · `private final Map<String, Binding> bindings`
- L21 · `private final SimulationSettings settings`
- L23 · `CompiledCircuit(Simulator simulator, Connectivity connectivity, int[] analogNode, int[] digitalNet, Map<String, Binding> bindings, SimulationSettings settings)`
- L33 · `public Simulator simulator()`
- L35 · `public Connectivity connectivity()`
- L37 · `public SimulationSettings settings()`
- L39 · `public double time()`
- L41 · `public String netName(int net)`
- L48 · `public boolean isAnalog(int net)`
- L50 · `public void reset()`
- L54 · `public void step() throws SimulationException`
- L56 · `public boolean isToggleable(String componentId)`
- L61 · `public void toggle(String componentId) throws SimulationException`
- L68 · `public Snapshot snapshot()`

Constructor nội bộ giữ nguyên mảng ánh xạ, con, settings và simulator, sao map bindings nông. Các getter trả chính các tham chiếu tương ứng. `time` ủy quyền simulator. `netName` lần lượt trả ground, Nn, logic net k (k là chỉ số số cộng 1) hoặc unconnected. `isAnalog` bao gồm ground. `reset` đặt lại Engine. `step` dùng đúng timeStep. App tự quyết định tốc độ và dừng.

`isToggleable` đòi binding tồn tại và cho phép. `toggle` bỏ qua ID không phù hợp. Sau khi đảo trạng thái, nếu tồn tại digital thì gọi runUntil ngay tại thời gian hiện hành, kể cả khi vừa đổi switch analog. Không giải lại analog ở đây. `snapshot` duyệt net hình học, ghi ground 0, node dương lấy voltage, miền khác NaN. Chỉ net số nhận Logic, còn lại null. Duyệt bindings để lấy dòng measured và cờ switch. Tạo hai map mới ở mỗi lần đọc.

### `core/src/main/java/circuitsim/core/netlist/Snapshot.java`

- L7 · `public record Snapshot(double time, double[] netVoltage, Logic[] netLogic, Map<String, Double> currents, Map<String, Boolean> switches)`
- L9 · `public Snapshot`
- L17 · `public double[] netVoltage()`
- L20 · `public Logic[] netLogic()`
- L22 · `public double voltage(int net)`
- L24 · `public Logic logic(int net)`
- L26 · `public double current(String componentId)`

Clone hai mảng cả khi tạo và khi gọi accessor toàn mảng. Hai map sao bằng Map.copyOf. `voltage/logic` đọc O(1) theo net hình học, chỉ số sai gây lỗi mảng. `current` tra theo ID, thiếu trả NaN. Nên dùng các hàm đơn trị trong vòng render.

## 4. Hợp đồng bàn giao

| Nơi giao | Đầu vào | Kết quả và trách nhiệm |
|---|---|---|
| Document → Edits | Circuit đang sở hữu, tập ID và Wire, delta nguyên | Sửa trực tiếp. App phát STRUCTURE, lọc lựa chọn cũ và loại phiên chạy lỗi thời. |
| PropertiesPane → model | Chuỗi đã validate, ID hiện hữu | updateComponent thay record và phát PROPERTY. Cần phân biệt thay mặc định với toggle trạng thái chạy. |
| SimulationController → compiler | circuit.copy() của revision đang chạy | Kiểm ok trước khi dùng compiled. Giữ cả warning. Không suy ra DC đã được giải từ ok. |
| Core → AnalogSolver | Element cùng thứ tự, names có ground | Đọc voltage theo node, current theo instance. Dòng hai chân dương theo chân 0 sang 1. |
| Core → DigitalSimulator | netCount, element, output hợp lệ | value là mức tổng hợp, có thể Z. Đầu vào logic chuyển Z thành X. |
| Core → canvas | Snapshot và Connectivity cùng phiên | Với dây i dùng netOfWire(i), với chân dùng netOf(id,pin), sau đó mới đọc số đo. |

Ví dụ đặt nguồn DC ngang tại (0,0), R ngang trùng vị trí và GND tại (4,0). Chân + là net hình học 0 nhưng node analog 1, chân − là net 1 nhưng node 0. Sau bước đầu, `snapshot.voltage(0)` xấp xỉ 5 V và `current("R1")` xấp xỉ 5 mA. Gọi thẳng `analog.voltage(0)` sẽ luôn cho 0. Đây là phép thử nhanh khi thấy ground và N1 bị đảo.

## 5. Trường hợp biên, lỗi và kiểm thử

Chạy từ gốc dự án bằng `./gradlew :core:test`. Các mục dưới diễn giải điều kiện và assertion trong mã kiểm thử.

### `core/src/test/java/circuitsim/core/CompilerTest.java`

- L16 · `final class CompilerTest`
- L17 · `private static void wire(Circuit c, int... xy)`
- L23 · `private static boolean has(List<Problem> problems, boolean error, String text, String id)`
- L29 · `void missingGroundIsAnError()`
- L39 · `void shortedSourceIsHighlighted()`
- L50 · `void parallelVoltageSourcesAreAnError()`
- L62 · `void floatingNodeAndLoosePinAreFlagged()`
- L76 · `void analogWiredToLogicIsAnError()`
- L87 · `void invalidPropertyIsReported()`
- L97 · `void emptyCircuitAndStrayGroundAreRejected()`
- L112 · `void opAmpOutputShortToGroundAndCrossPropertyErrorsAreCaught()`
- L127 · `void danglingWireStillFlagsLoosePin()`

`wire` đọc cặp x,y và route, giả định số đối số chẵn và đường hợp lệ. `has` so mức lỗi, substring message và tùy chọn ID.

- `missingGroundIsAnError` đặt nguồn và R song song nhưng thiếu GND, yêu cầu ok false và no ground.
- `shortedSourceIsHighlighted` đi dây vòng nối hai cực, đòi shorted gắn V1 để UI chọn đúng phần tử.
- `parallelVoltageSourcesAreAnError` ghép cả hai đầu hai nguồn. V2 khép chu trình dù giá trị giống nhau.
- `floatingNodeAndLoosePinAreFlagged` hai tụ nối tiếp cô lập node chung, đầu R1 bỏ hở. C1 nhận floating, R1 nhận not connected, vẫn build.
- `analogWiredToLogicIsAnError` output SW trùng chân R. Có GND vẫn phải bác net hỗn hợp.
- `invalidPropertyIsReported` thay resistance bằng abc, kiểm cả message và IDs chứa R1.
- `emptyCircuitAndStrayGroundAreRejected` phân biệt không có linh kiện với GND đặt xa nguồn. Trường hợp sau thiếu ground thực.
- `opAmpOutputShortToGroundAndCrossPropertyErrorsAreCaught` rail 0/5 bị check chặn trước. Đổi 5/0 mới lộ short output U1.
- `danglingWireStillFlagsLoosePin` kéo dây tới khoảng trống từ R1, số chân trên net vẫn là một, chỉ cảnh báo.

### `core/src/test/java/circuitsim/core/EditingTest.java`

- L18 · `final class EditingTest`
- L19 · `private static Circuit twoResistors()`
- L27 · `private static boolean connected(Circuit c, String a, int pa, String b, int pb)`
- L33 · `void wireConnectsPins()`
- L40 · `void movingAPartKeepsItsConnections()`
- L53 · `void movingAPartAwayFromTouchingPinAddsAWire()`
- L63 · `void rotatingKeepsConnections()`
- L71 · `void crossingWiresDoNotConnect()`
- L84 · `void deleteRemovesSelection()`
- L92 · `void routeAddsElbowAndDropsCollinearPoints()`
- L98 · `void componentEditsAreCopies()`
- L106 · `void movingPinOffPassingWireDoesNotShortIt()`
- L116 · `void movingPartKeepsTJunctionConnected()`
- L129 · `void coRotatingTouchingPartsKeepsThemConnected()`
- L138 · `void movingWireOverUnrelatedPinDoesNotShortIt()`
- L150 · `void movingBentWireEndsKeepsCornerPinAndBranchConnected()`

`twoResistors` tạo R1 tại x=0, R2 tại x=10 và dây x=4→10. `connected` dựng mới Connectivity rồi so net của hai chân.

- `wireConnectsPins` chỉ R1.1 và R2.0 nối, hai đầu ngoài tách biệt.
- `movingAPartKeepsItsConnections` dịch R2 (3,5), kiểm kết nối và từng đoạn trực giao.
- `movingAPartAwayFromTouchingPinAddsAWire` tách chân trùng 2 ô, đòi còn nối điện qua cầu.
- `rotatingKeepsConnections` R2 quay lên rotation 1, chân gốc vẫn nối.
- `crossingWiresDoNotConnect` hai nội đoạn cắt tại (5,5) vẫn hai net. Thêm chữ T tại (2,5) tạo đúng một chấm và vẫn hai net.
- `deleteRemovesSelection` xóa R1 và toàn bộ dây chọn, còn một part.
- `routeAddsElbowAndDropsCollinearPoints` bỏ (2,0), giữ (5,0),(5,3), chèn (8,3) trước (8,6).
- `componentEditsAreCopies` bản mới có 2k, bản cũ vẫn thiếu khóa.
- `movingPinOffPassingWireDoesNotShortIt` chân nằm trên nội đoạn, dịch ngang 2 ô vẫn không nối. Bắt lỗi tạo cầu chỉ dựa vào contains.
- `movingPartKeepsTJunctionConnected` dịch R1 xuống 2, kiểm cả R2 và R3 còn cùng net.
- `coRotatingTouchingPartsKeepsThemConnected` hai chân chung gốc cũ có hai đích do quay quanh hai tâm, cần cầu giữa đích.
- `movingWireOverUnrelatedPinDoesNotShortIt` R3 tại (7,0) ở giữa dây, kéo R1 không được cắt dây tại chân R3.
- `movingBentWireEndsKeepsCornerPinAndBranchConnected` kéo đồng thời hai đầu xuống 2. Góc (7,0) phải neo ở R3.1 dù hai delta bằng nhau.

### `core/src/test/java/circuitsim/core/LiveBehaviourTest.java`

- L20 · `final class LiveBehaviourTest`
- L21 · `private int row`
- L23 · `private void connect(Circuit c, Component a, int pa, Component b, int pb)`
- L30 · `private static CompiledCircuit compile(Circuit c)`
- L37 · `void everyLedColourLightsNearItsForwardVoltage() throws Exception`
- L63 · `void togglingAnOpenSwitchKeepsReadingsConsistentUntilTheNextStep() throws Exception`
- L84 · `void togglingALogicSwitchDrivesItsWireImmediately() throws Exception`

`connect` lấy chân thật, tăng row rồi đi vòng ở $y=-10\,row$ để tách tuyến. `compile` assert ok và dùng problems làm thông tin thất bại.

- `everyLedColourLightsNearItsForwardVoltage` lần lượt nối 5 V, 220 Ω và từng LED. Sau một step cần $I>5$ mA, $|V_d-V_f|\le0.15$ V và sai lệch so với $(5-V_d)/220$ trong $10^{-4}$ A.
- `togglingAnOpenSwitchKeepsReadingsConsistentUntilTheNextStep` sau toggle cờ đã true nhưng dòng cũ dưới 1 µA. Step sau đạt 5 mA với dung sai 1 µA.
- `togglingALogicSwitchDrivesItsWireImmediately` từ LOW sang HIGH và cờ true ngay sau toggle, không cần bước tiếp.

### `core/src/test/java/circuitsim/core/ValuesTest.java`

- L15 · `final class ValuesTest`
- L17 · `void detectsWhetherAUnitWasTyped()`
- L27 · `void parsesEngineeringSuffixes()`
- L48 · `void rejectsInvalidInputWithMessage()`
- L56 · `void propertyRules()`
- L67 · `void formatsReadably()`

- `detectsWhetherAUnitWasTyped` phân biệt 10uf, 1F, 47 Ω với 10f, 2meg, chuỗi lỗi và null. Tránh UI thêm đơn vị hai lần.
- `parsesEngineeringSuffixes` kiểm m/M, meg, 4.7k, 100nF, kHz, số âm, số mũ, cả hai dấu ohm, μF, uf, v, ma và ohm.
- `rejectsInvalidInputWithMessage` 4.7x phải gợi ý 4.7k. Chuỗi rỗng và k thiếu số phải ném lỗi.
- `propertyRules` R cho phép 4.7k, từ chối 0, −1k, abc, null. CHOICE nhận red có khoảng trắng.
- `formatsReadably` kiểm 4.70 kΩ, −12.0 mA, 100 µF, 0 có/không đơn vị, NaN và vô cực. 999.6 Ω và 0.9996 V phải đổi bậc trước khi làm tròn.

### `core/src/test/java/circuitsim/core/PartPropertiesTest.java`

- L15 · `final class PartPropertiesTest`
- L17 · `void loadsAllPartsWithValidDefaults()`
- L27 · `void parsesAnalogAndSourceProperties()`
- L48 · `void parsesChoiceBooleanDelayAndEmptyProperties()`

Ba test xác nhận `Parts` nạp đủ 22 loại linh kiện với mọi `defaultValue` hợp lệ qua `validate(...)`, đối chiếu chi tiết `resistor` (`resistance`, `POSITIVE`, `"1k"`, `"Ω"`), `capacitor`, `ac-voltage`, và kiểm `CHOICE` (`led.color` gồm 5 màu), `BOOLEAN` (`switch.closed`, `logic-switch.on`), `delay` (`POSITIVE`, `"10n"`, `"s"` trên 7 phần tử logic) cũng như các linh kiện không có thuộc tính (`ground`, `ammeter`, `voltage-probe`, `lamp`).

**Khoảng trống kiểm thử.** Nên kiểm riêng duplicate ID, hai output cùng ID, mảng trả về bị sửa, wire trùng giá trị và thay đổi thứ tự dây sau khi biên dịch. Các test trên không đảm bảo bảo toàn mọi topology khi đường mới đi ngang đỉnh của mạch khác.

