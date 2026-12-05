# 02 · Digital — Mức logic, hàng đợi sự kiện và thời gian mô phỏng

## 1. Vai trò kiến trúc và đồ thị phụ thuộc

Trong `settings.gradle.kts`, dự án `circuitsim` gồm ba module, dùng Foojay resolver 1.0.0. `build.gradle.kts` ở gốc cấu hình Java **25**, UTF-8, `-Xlint:all,-serial,-this-escape`, Maven Central, JUnit BOM 5.14.5, Jupiter và launcher chạy qua JUnit Platform. `app/build.gradle.kts` dùng `implementation(project(":core"))`, `core/build.gradle.kts` dùng `java-library` và `api(project(":engine"))` nên App thấy cả kiểu Engine. `engine/build.gradle.kts` chỉ có chú thích, nhận plugin Java từ gốc. Chiều phụ thuộc biên dịch là **:app → :core → :engine**. Bản ZIP mang mã commit `f64a26dab73e5dbcd9373598b6b9593b073daf65`. Các số dòng dưới đây tính từ 1 trong bản ZIP, tính cả chú thích. Các danh sách khai báo giữ tên và kiểu tham số, lược thân hàm và annotation. Trường của record là final, có accessor cùng tên. `final` trên tham chiếu không khóa nội dung đối tượng.

`circuitsim.engine.digital` chỉ biết chỉ số net, tên element và thời gian double tính bằng giây. `circuitsim.engine.Simulator` phối hợp DigitalSimulator và AnalogSolver. `SimulationException` cùng package gốc do chủ Analog quản lý. Core tạo đồ thị tĩnh. Engine không biết tọa độ, revision hay JavaFX.

```mermaid
flowchart TD
 C[CircuitCompiler.Run.build] --> S[Simulator]
 S --> A[AnalogSolver.advance]
 A --> T[Thời điểm đã đạt]
 S --> T
 T --> D[DigitalSimulator.runUntil]
 D --> Q[PriorityQueue]
 Q --> R[deltaCycle]
 R --> V[Logic.resolve]
 V --> E[wake và evaluate]
 E --> Q
```

Nếu không có analog, Simulator tự cộng dt. Vòng phản hồi trong hình kết thúc khi không còn sự kiện đến hạn hoặc vượt giới hạn delta. Hai miền không truyền điện áp sang chân số.

## 2. Cấu trúc dữ liệu và bất biến

| Tầng | Ví dụ với nguồn bật | Khi cập nhật |
|---|---|---|
| Trạng thái nội tại | LogicInput.high=true | Ngay trong set |
| Giá trị yêu cầu | scheduled[0]=HIGH | Trong schedule, ngay cả khi không cần enqueue |
| Giá trị đang lái | driven[0]=HIGH | Khi poll sự kiện output |
| Mức trên net | value[k]=HIGH hoặc X nếu xung đột | Sau cả lô sự kiện đồng thời |
| Đầu vào cổng | in(sim,i) | Lúc evaluate, Z chuyển X |

`Driver` ghép tham chiếu element với **vị trí output nội bộ**. `Event` giữ thời gian tuyệt đối, số thứ tự, element, vị trí output và Logic. Wake dùng output −1 và value null. Khác với `outputs[i] == -1`, trường hợp sau chỉ nói chân i không được nối ra net. Record bất biến nhưng element bên trong thay đổi được.

Mỗi simulator có danh sách element theo thứ tự add, danh sách driver cho từng net, mảng value và một PriorityQueue. Các tham chiếu này final, nội dung thay đổi. `time`, `seq`, `needsInit` và `zeroDelayMode` thuộc phiên. Không có khóa. Hoàn thành add trước reset, thực hiện set, poke, runUntil, snapshot trên cùng luồng. Không chia sẻ cùng element giữa hai simulator vì scheduled, driven và bộ nhớ FF nằm trong element.

## 3. Phân tích từng tệp và phương thức

### `engine/src/main/java/circuitsim/engine/digital/Logic.java`

- L3 · `public enum Logic`
- L4 · `LOW('0'), HIGH('1'), X('X'), Z('Z')`
- L6 · `private final char symbol`
- L8 · `Logic(char symbol)`
- L10 · `public char symbol()`
- L12 · `public static Logic of(boolean high)`
- L14 · `public Logic asInput()`
- L16 · `public Logic not()`
- L24 · `public boolean isKnown()`
- L26 · `public static Logic resolve(Logic a, Logic b)`

Enum gắn `symbol` lần lượt 0,1,X,Z cho LOW,HIGH,X,Z. `of` đổi boolean, `isKnown` chỉ nhận LOW/HIGH. `asInput` giữ nguyên ngoại trừ Z→X. `not` đảo hai mức biết, còn lại X. `resolve` tổng hợp hai driver cùng trọng số theo bảng sau.

| a \ b | LOW | HIGH | X | Z |
|---|---|---|---|---|
| LOW | LOW | X | X | LOW |
| HIGH | X | HIGH | X | HIGH |
| X | X | X | X | X |
| Z | LOW | HIGH | X | Z |

Gấp từ Z theo thứ tự driver. Không ai lái thì net ở Z. Nhiều nguồn cùng mức vẫn cho mức ấy. X không thể bị một nguồn mạnh hơn lấn át vì mô hình không có cường độ lái. Tách bước resolve khỏi asInput để dấu Z vẫn hiện được trên dây.

### `engine/src/main/java/circuitsim/engine/digital/DigitalElement.java`

- L5 · `public abstract class DigitalElement`
- L6 · `private final String name`
- L7 · `final int[] inputs`
- L8 · `final int[] outputs`
- L9 · `private double delay`
- L10 · `final Logic[] scheduled`
- L11 · `final Logic[] driven`
- L13 · `protected DigitalElement(String name, int[] inputs, int[] outputs, double delay)`
- L23 · `public String name()`
- L25 · `public double delay()`
- L27 · `public void setDelay(double delay)`
- L32 · `final void clearOutputs()`
- L37 · `boolean isCombinational()`
- L39 · `protected abstract void evaluate(DigitalSimulator sim)`
- L41 · `protected void reset()`
- L43 · `protected void start(DigitalSimulator sim)`
- L45 · `protected void wake(DigitalSimulator sim)`
- L47 · `protected final Logic in(DigitalSimulator sim, int i)`
- L52 · `protected final void out(DigitalSimulator sim, int i, Logic v)`
- L56 · `protected final void outImmediate(DigitalSimulator sim, int i, Logic v)`
- L60 · `public Logic output(int i)`

Constructor giữ name, clone hai mảng net, cấp scheduled và driven theo số output, gọi setDelay rồi clearOutputs. Hai mảng chỉ số có phạm vi package. Sửa outputs sau add làm bảng Driver mất đồng bộ. `name/delay` đọc cấu hình. `setDelay` nhận số hữu hạn ≥0, ném IllegalArgumentException nếu sai, không tự dời sự kiện cũ. `clearOutputs` fill cả hai mảng bằng Z.

`isCombinational` mặc định false, `reset/wake` mặc định rỗng, `start` gọi `evaluate` trừ khi subclass thay thế. `in` trả X nếu net âm, còn lại đọc value rồi asInput. `out` dùng delay hiện tại, `outImmediate` dùng 0 nhưng cả hai đều phải qua queue. `output` đọc driven theo vị trí cục bộ, không xét driver khác. Subclass ngoài package không thể override đúng hook package-private isCombinational.

### `engine/src/main/java/circuitsim/engine/digital/DigitalSimulator.java`

- L10 · `public final class DigitalSimulator`
- L11 · `private record Driver(DigitalElement element, int output)`
- L13 · `private record Event(double time, long seq, DigitalElement element, int output, Logic value)`
- L15 · `public int compareTo(Event o)`
- L21 · `private static final int MAX_DELTA_CYCLES = 1000`
- L23 · `private final Logic[] value`
- L24 · `private final List<List<Driver>> drivers = new ArrayList<>()`
- L25 · `private final List<DigitalElement> elements = new ArrayList<>()`
- L26 · `private final PriorityQueue<Event> queue = new PriorityQueue<>()`
- L27 · `private double time`
- L28 · `private long seq`
- L29 · `private boolean needsInit`
- L30 · `private boolean zeroDelayMode`
- L32 · `public DigitalSimulator(int netCount)`
- L38 · `public int netCount()`
- L40 · `public void add(DigitalElement e)`
- L47 · `public void reset()`
- L63 · `public double time()`
- L65 · `public Logic value(int net)`
- L67 · `public double nextEventTime()`
- L71 · `void schedule(DigitalElement e, int output, Logic v, double delay)`
