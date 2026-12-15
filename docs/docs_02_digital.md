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
- L80 · `public void wakeAt(DigitalElement e, double t)`
- L88 · `public void poke(DigitalElement e)`
- L90 · `public void settleOperatingPoint() throws SimulationException`
- L99 · `public void runUntil(double t) throws SimulationException`
- L115 · `private void drainDeltaCyclesAt(double now, boolean initializing) throws SimulationException`
- L128 · `private void deltaCycle(boolean initializing)`

Constructor cấp netCount ô Z và từng danh sách rỗng. `netCount` là độ dài mảng. `add` append element rồi add Driver cho mọi output có net ≥0. Không kiểm tra trùng, không tự gọi start. Net dương vượt biên làm lỗi sau khi elements đã thay đổi. `value` truy cập thẳng, `time` đọc đồng hồ, `nextEventTime` peek thời gian nhỏ nhất hoặc dương vô cực.

**Khởi tạo hai pha**

1. `reset` đưa time và seq về 0, needsInit=true, zeroDelayMode=false, xóa queue và fill Z. Với từng element gọi clearOutputs rồi reset. Sau khi tất cả đã reset mới start các phần tử không tổ hợp. Giá trị yêu cầu lúc này có thể đang chờ ngay tại 0.
2. `runUntil` lần đầu tắt needsInit và gọi `drainDeltaCyclesAt(time,true)` để nguồn và FF định mức. Lúc này các cổng tổ hợp không được evaluate qua nhánh anyChanged. Sau đó start toàn bộ cổng tổ hợp đúng một lượt. Chúng có thể thấy Z ở các tầng chưa lan truyền. Những sự kiện mới đi qua vòng xử lý thường.

**Thứ tự và hủy sự kiện.** `Event.compareTo` dùng Double.compare(time, o.time) rồi Long.compare(seq, o.seq) theo hợp đồng `Comparable<Event>` của Event, số seq tăng trước khi chèn. Không gom gần đúng theo epsilon. `schedule` thực hiện theo đúng thứ tự sau:

1. Nếu yêu cầu giống scheduled thì trả ngay, giữ nguyên hạn cũ.
2. Ghi yêu cầu mới, xóa bằng removeIf tất cả event có đúng cùng instance và output. Không xóa wake.
3. Nếu mức mới đã bằng driven thì dừng. Đây là cơ chế lọc xung ngắn theo trễ quán tính.
4. Chèn event tại $t+d$, với $d=0$ khi zeroDelayMode, ngược lại dùng delay đã truyền. Không sửa driven tại đây.

Ví dụ BUFFER đã lái LOW, delay 10 ns. Yêu cầu HIGH lúc 20 ns tạo event 30 ns. Trở về LOW lúc 25 ns xóa event đó, driven vốn LOW nên không cần chèn gì. Nếu chỉ gọi setDelay lúc 25 ns rồi lặp yêu cầu HIGH thì mốc 30 ns vẫn giữ. Tại biên đúng 30 ns, kết quả phụ thuộc lô nào đã được poll.

`wakeAt` yêu cầu t hữu hạn và t≥time, xóa wake cũ của cùng instance trước khi enqueue. Mỗi element chỉ có một lịch wake. `poke` gọi evaluate đồng bộ, không tự drain. `settleOperatingPoint` bật zeroDelayMode trong try, chạy đến time hiện tại rồi tắt trong finally. Nó chỉ tác động các lần schedule mới, không kéo những event tương lai đã xếp về hiện tại và không buộc toàn bộ cổng tính lại.

**Từ một timestamp đến điểm ổn định.** Sau khởi tạo, `runUntil(t)` lặp khi peek.time ≤ t, lấy now từ queue, tăng time bằng max rồi drain tại now với initializing=false. Cuối cùng time=max(time,t), kể cả khi queue rỗng. Mục tiêu quá khứ không tua ngược. API không kiểm tra trực tiếp t hữu hạn, NaN có thể làm hỏng time và vô cực có thể khiến clock chạy mãi.

`drainDeltaCyclesAt` đặt cycles=0 cho mỗi lần gọi. Mỗi vòng còn sự kiện ≤now tăng biến đếm **trước** khi chạy. `MAX_DELTA_CYCLES = 1000` cho phép 1000 lô. Lần 1001 ném SimulationException với culprit là tên element ở đầu queue. Giới hạn đếm lô, không đếm số event. Một chuỗi đủ sâu không có phản hồi cũng có thể vượt ngưỡng. Bộ đếm khởi tạo độc lập với pha thường tại cùng t.

`deltaCycle` lấy thời điểm nhỏ nhất hiện có, rồi:

1. Poll toàn bộ event đến mốc đó. Ghi các output vào driven, gom wake theo thứ tự poll.
2. Tính lại **mọi** net từ Z qua drivers, so với value cũ và đặt anyChanged nếu ít nhất một net đổi.
3. Gọi wake trên danh sách đã gom. Event sinh ra ở bước này phải chờ lô kế tiếp dù delay bằng 0.
4. Nếu anyChanged, evaluate toàn bộ element theo thứ tự add, bỏ qua cổng tổ hợp trong pha khởi tạo. Một phần tử vừa wake vẫn có thể được evaluate lại. schedule loại yêu cầu lặp.

Vì cả lô được resolve trước khi đọc, D và CLK cùng đổi trong một lô thì FF đọc D mới. Hai thay đổi cùng thời gian thực nhưng thuộc hai delta có thể cho kết quả khác. Nếu hai driver đổi mà mức tổng hợp vẫn X, không có evaluate do net đó. Với Q event chờ, N net, D driver, E element, P tổng input được đọc và k event poll, chi phí cơ bản mỗi lô là $O(k\log(Q+1)+N+D)$ cộng $O(E+P)$ khi có thay đổi. Mỗi removeIf còn quét tuyến tính Q. Không có danh sách fan-out để chỉ đánh thức cổng liên quan.

### `engine/src/main/java/circuitsim/engine/digital/LogicInput.java`

- L3 · `public final class LogicInput extends DigitalElement`
- L4 · `private final boolean initial`
- L5 · `private boolean high`
- L7 · `public LogicInput(String name, int output, boolean initial)`
- L13 · `public boolean isHigh()`
- L15 · `public void set(DigitalSimulator sim, boolean high)`
- L21 · `protected void reset()`
- L24 · `protected void evaluate(DigitalSimulator sim)`

Nguồn không input, một output, delay khởi tạo 0. `initial` final giữ cấu hình, `high` là mức người dùng yêu cầu. `set` ghi high rồi poke, `isHigh` đọc ngay high. `reset` khôi phục initial. `evaluate` gọi out với Logic.of(high). Sau set, muốn đọc dây mới phải runUntil(time).

### `engine/src/main/java/circuitsim/engine/digital/Clock.java`

- L3 · `public final class Clock extends DigitalElement`
- L4 · `private double frequency`
- L5 · `private boolean high`
- L6 · `private double phaseOrigin`
- L7 · `private long halfCycles`
- L9 · `public Clock(String name, int output, double frequency)`
- L14 · `public final void setFrequency(double frequency)`
- L21 · `public void setFrequency(double frequency, DigitalSimulator sim)`
- L31 · `protected void reset()`
- L38 · `protected void start(DigitalSimulator sim)`
- L46 · `protected void wake(DigitalSimulator sim)`
- L52 · `private void scheduleNext(DigitalSimulator sim)`
- L58 · `protected void evaluate(DigitalSimulator sim)`

Cũng không input, một output delay mặc định 0. Constructor gọi `setFrequency(double)` yêu cầu hữu hạn và dương. Overload một tham số chỉ đổi frequency. Overload có sim đổi frequency trước, nếu sim khác null thì neo phaseOrigin vào sim.time(), đặt halfCycles=0 và scheduleNext, giữ high. `reset` đặt high=false, phaseOrigin và halfCycles bằng 0 nhưng giữ tần số hiện hành. `start` neo lại tại giờ simulator, evaluate mức hiện hành và đặt lịch. `wake` đảo high, evaluate rồi đặt lịch. `evaluate` dùng out nên thay delay kế thừa có thể trì hoãn cạnh.

`scheduleNext` tăng long halfCycles trước khi đặt

$$
t_k=t_{\mathrm{origin}}+k(0.5/f),\quad k=1,2,\ldots
$$

Tính từ mốc cố định hạn chế sai số cộng dồn. Với 1 kHz, wake đầu tại 0.5 ms. Lô wake đảo high, lô tiếp tại cùng thời điểm mới cập nhật net, sau đó FF có thể phát Q trễ. Tần số cực lớn ở thời gian lớn có thể cho cùng timestamp do độ phân giải double. Tần số quá nhỏ có thể làm thời điểm wake vô cực và bị từ chối.

### `engine/src/main/java/circuitsim/engine/digital/Gate.java`

- L3 · `public final class Gate extends DigitalElement`
- L4 · `public enum Type`
- L6 · `private final Type type`
- L8 · `public Gate(String name, Type type, int[] inputs, int output, double delay)`
- L18 · `boolean isCombinational()`
- L21 · `protected void evaluate(DigitalSimulator sim)`
- L27 · `public static Logic compute(Type type, Logic... v)`
- L37 · `private static Logic and(Logic[] v)`
- L46 · `private static Logic or(Logic[] v)`
- L55 · `private static Logic xor(Logic[] v)`

Constructor đòi ít nhất một input, NOT/BUFFER đúng một, ba kiểu còn lại hỗ trợ nhiều input. `isCombinational` true. `evaluate` cấp Logic[] tạm, đọc tất cả in rồi out kết quả `compute`. API compute trực tiếp không có kiểm tra độ dài của constructor.

| Type | Quy tắc |
|---|---|
| AND | `and` dừng ngay khi gặp LOW. Nếu không, trả X khi có mức khác HIGH, còn lại HIGH. |
| OR | `or` dừng khi gặp HIGH. Nếu không, trả X khi có mức khác LOW, còn lại LOW. |
| XOR | `xor` trả X khi gặp mức không biết, nếu biết hết thì đảo cờ odd mỗi lần gặp HIGH. |
| NOT | asInput rồi not trên phần tử 0 |
| BUFFER | asInput trên phần tử 0, Z không đi xuyên thành Z |

Gọi compute với mảng rỗng cho AND=HIGH, OR=XOR=LOW theo giá trị khởi đầu, NOT/BUFFER lỗi chỉ số. Type null không được chặn trước switch.

### `engine/src/main/java/circuitsim/engine/digital/FlipFlop.java`

- L3 · `public final class FlipFlop extends DigitalElement`
- L4 · `public enum Type`
- L6 · `private final Type type`
- L7 · `private Logic q = Logic.LOW`
- L8 · `private Logic lastClock = Logic.X`
- L10 · `public FlipFlop(String name, Type type, int[] inputs, int q, int qBar, double delay)`
- L18 · `private int clockInput()`
- L21 · `protected void reset()`
- L27 · `protected void start(DigitalSimulator sim)`
- L34 · `protected void evaluate(DigitalSimulator sim)`
- L46 · `private Logic next(Logic j, Logic k)`
- L54 · `private void drive(DigitalSimulator sim)`

Type D cần tối thiểu hai input [D,CLK], JK tối thiểu ba [J,CLK,K]. Input thừa bị bỏ qua. `clockInput` luôn 1. Output nội bộ 0 là Q và 1 là Q̅. `reset` đặt q LOW, lastClock X. `start` lấy clock qua in và yêu cầu ngay q và q.not() bằng outImmediate nên Q xác định sau drain t=0.

`evaluate` chỉ chốt khi lastClock LOW và clk HIGH. X→HIGH, Z→HIGH và cạnh xuống đều không chốt. D lấy in(0). JK gọi `next` theo bảng. Luôn cập nhật lastClock rồi `drive` cả hai output qua delay.

| J | K | q kế |
|---|---|---|
| LOW | LOW | giữ q |
| LOW | HIGH | LOW |
| HIGH | LOW | HIGH |
| HIGH | HIGH | q.not() |
| Một chân không biết | bất kỳ tổ hợp có X hoặc Z | X |

q thay đổi trước driven. Hai cạnh lên cách nhau dưới delay có thể triệt tiêu xung Q quan sát được trong khi q đã đổi hai lần. Không mô hình hóa setup/hold hay metastability.

### `engine/src/main/java/circuitsim/engine/Simulator.java`

- L6 · `public final class Simulator`
- L7 · `private final AnalogSolver analog`
- L8 · `private final DigitalSimulator digital`
- L9 · `private double time`
- L11 · `public Simulator(AnalogSolver analog, DigitalSimulator digital)`
- L17 · `public AnalogSolver analog()`
- L19 · `public DigitalSimulator digital()`
- L21 · `public double time()`
- L23 · `public void reset()`
- L29 · `public void solveOperatingPoint() throws SimulationException`
- L34 · `public void step(double dt) throws SimulationException`

Constructor giữ hai solver nullable và reset ngay. `analog/digital` trả instance sống, `time` trả đồng hồ riêng. `reset` đặt 0 rồi reset analog và digital nếu có. `solveOperatingPoint` gọi settleOperatingPoint trước solveDc, không tự reset, không tiến thời gian. `step` bác dt không dương hoặc không hữu hạn. Nếu có analog, advance trước rồi đọc lại analog.time() kể cả khi đã chia nhỏ bước. Nếu chỉ có số hoặc cả hai null, cộng dt trực tiếp. Cuối cùng runUntil(time) nếu có digital.

Không có rollback chung. Nếu analog ném lỗi sau một phần bước, đồng hồ Simulator chưa cập nhật. Nếu digital lỗi, đồng hồ Simulator đã tăng và digital có thể mới đi được một phần. Reset hoặc tạo phiên mới trước khi tiếp tục sau lỗi.

## 4. Hợp đồng bàn giao

- `CircuitCompiler.Run.build` cấp net số liên tục từ 0, tạo DigitalSimulator nếu có net hoặc element, add trước khi tạo Simulator. Dây riêng không cấp net số. Lamp chỉ đọc net, không có element. Chân lẻ vẫn có thể có net thật nhưng không có driver.
- `Parts.gate` truyền input trước output. Gate và FlipFlop của registry mặc định 10n s và kiểm tra POSITIVE. API Engine cho delay 0 nên có thể kiểm vòng tức thời bằng JUnit. `Clock` mặc định 1 Hz, `LogicInput` mặc định false trong registry.
- `CompiledCircuit.toggle` gọi Binding của logic-switch, sau đó runUntil tại giờ hiện hành. Việc này đủ đổi dây trực tiếp. Cổng có delay phía sau chờ các bước tương lai. `snapshot` lấy value theo ánh xạ digitalNet, không lấy output của riêng nguồn.
- `SimulationController.tick` có thể gọi nhiều step trước một lần chụp. Nếu dt lớn hơn chu kỳ clock, DigitalSimulator vẫn xử lý các cạnh ở giữa. UI chỉ thấy mẫu cuối. `SimulationException.getMessage()`, `hint()` và `culprit()` chuyển thành Problem. Một lỗi IllegalArgumentException cấu hình không đi theo cùng nhánh.

**Truy vết mẫu.** Nguồn LOW → NOT 10 ns → BUFFER 10 ns. Sau reset, hai net cổng Z. Tại 0 sau pha nguồn, NOT yêu cầu HIGH và BUFFER đọc Z yêu cầu X. Tại 10 ns cả HIGH và X được áp dụng trước khi evaluate. BUFFER yêu cầu HIGH tại 20 ns. Tại 20 ns hai net đều HIGH. Nếu gọi settleOperatingPoint ngay sau reset, các lô này cùng nằm tại 0. Không suy ra mọi tầng đều tránh được X thoáng qua.

## 5. Trường hợp biên, lỗi và kiểm thử

### `engine/src/test/java/circuitsim/engine/DigitalSimulatorTest.java`

- L19 · `final class DigitalSimulatorTest`
- L20 · `private static final double DELAY = 1e-9`
- L23 · `void gateTruthTables()`
- L36 · `void unknownsPropagateUnlessControlled()`
- L45 · `void floatingInputGivesUnknownOutput() throws Exception`
- L56 · `void fullAdderTruthTable() throws Exception`
- L82 · `void dFlipFlopCapturesOnRisingEdge() throws Exception`
- L102 · `void jkFlipFlopToggles() throws Exception`
- L116 · `void conflictingDriversGiveUnknown() throws Exception`
- L126 · `void ringOscillatorWithDelayRuns() throws Exception`
- L140 · `void zeroDelayLoopIsDetected()`
- L156 · `void unconnectedFlipFlopOutputDoesNotCrashAndIsDefinedAtZero() throws Exception`
- L167 · `void reducingGateDelayCancelsStaleEvent() throws Exception`
- L187 · `void startupDoesNotEmitSpuriousXGlitchOnDelayedGates() throws Exception`
- L200 · `void liveClockFrequencyChangeReschedulesImmediately() throws Exception`
- L212 · `void nextEventTimeDiscardsCancelledClockWakes() throws Exception`

Chạy `./gradlew :engine:test --tests circuitsim.engine.DigitalSimulatorTest`. `DELAY = 1e-9` s là hằng trong test, khác mặc định của registry.

| Phương thức | Thiết lập, kết quả và lỗi có thể phát hiện |
|---|---|
| `gateTruthTables` | Theo thứ tự 00,01,10,11 cần AND 0001, OR 0111, XOR 0110 và NOT LOW thành HIGH. So symbol để bắt cả lỗi ánh xạ ký tự. |
| `unknownsPropagateUnlessControlled` | LOW AND X ra LOW, HIGH AND X ra X, HIGH OR Z ra HIGH, HIGH XOR Z và NOT Z ra X. Kiểm thứ tự ưu tiên mức chi phối. |
| `floatingInputGivesUnknownOutput` | Nguồn HIGH và net không driver vào AND. Sau 1 µs net trống vẫn Z, output X. |
| `fullAdderTruthTable` | 8 net, X1=A⊕B, X2=X1⊕C, A1=AB, A2=X1·C, O1=A1∨A2. Mỗi vector tăng 1 µs. Net 4 theo parity bitCount và 7 theo bitCount ≥2, kiểm lan truyền qua nhiều tầng. |
| `dFlipFlopCapturesOnRisingEdge` | D cao và clock thấp, tại 1 µs Q thấp. Tăng clock, tại 2 µs Q cao và Q̅ thấp. Hạ D không có cạnh, 3 µs Q vẫn cao. |
| `jkFlipFlopToggles` | J=K=HIGH, 1 kHz. Cạnh 0.5 và 1.5 ms cho Q cao tại 0.6 và thấp tại 1.6 ms. |
| `conflictingDriversGiveUnknown` | Hai LogicInput đối nghịch cùng net tại 0 phải ra X, tránh lỗi ghi đè theo thứ tự add. |
| `ringOscillatorWithDelayRuns` | EN thấp 10 ns ép AND về LOW để khởi động vòng AND–NOT. Bật EN rồi chạy tới 100 ns. Assertion chỉ đòi net 0 đã biết, không đo chu kỳ. |
| `zeroDelayLoopIsDetected` | Cùng vòng, cả hai delay 0. Sau ổn định ban đầu và bật EN, vượt giới hạn phải ném SimulationException, culprit A1 hoặc N1. |
| `unconnectedFlipFlopOutputDoesNotCrashAndIsDefinedAtZero` | Q̅ nối −1 không đăng ký Driver, Q vẫn LOW lúc runUntil(0) dù FF có delay. |
| `reducingGateDelayCancelsStaleEvent` | BUFFER 100 ns, bật tại 10 ns, đổi delay thành 5 ns và hạ tại 20 ns. Yêu cầu LOW hủy HIGH cũ hạn 110 ns. Tại 150 ns cần LOW, bật lại thì 170 ns cần HIGH. |
| `startupDoesNotEmitSpuriousXGlitchOnDelayedGates` | Nguồn HIGH đi qua BUFFER và AND 10 ns. Chỉ kiểm BUFFER tại 15 ns và AND tại 25 ns đều HIGH. Không lấy mẫu mọi delta nên không chứng minh hoàn toàn vắng glitch. |
| `liveClockFrequencyChangeReschedulesImmediately` | Chạy 0.01 Hz đến 1 ms rồi đổi 1 kHz kèm sim. Cạnh mới tại 1.5 ms thay cho 50 s, 1.6 ms đã HIGH. |
| `nextEventTimeDiscardsCancelledClockWakes` | Tại 1 µs clock 1 kHz có lịch 0.5 ms, đổi 1 Hz phải peek ra 0.500001 s. Kiểm trực tiếp việc xóa wake. |

**Khi điều tra vòng lặp**, ghi time, seq, output, scheduled, driven và value mỗi lô. Nếu time đứng yên nhưng seq tăng, kiểm cả wakeAt(t hiện tại) và đường phản hồi zero-delay. Nếu time tiến nhưng UI chậm, đo số cạnh trong mỗi bước và số lần removeIf. Bộ test chưa kiểm ngưỡng chính xác 1000/1001, NaN trong runUntil, setDelay đơn độc, hai cạnh gần nhau hoặc đồng hồ sau lỗi liên miền.

