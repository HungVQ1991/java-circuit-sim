# 03 · Analog — Từ phương trình phần tử đến nghiệm MNA

## 1. Vai trò kiến trúc và đồ thị phụ thuộc

Trong `settings.gradle.kts`, dự án `circuitsim` gồm ba module, dùng Foojay resolver 1.0.0. `build.gradle.kts` ở gốc cấu hình Java **25**, UTF-8, `-Xlint:all,-serial,-this-escape`, Maven Central, JUnit BOM 5.14.5, Jupiter và launcher chạy qua JUnit Platform. `app/build.gradle.kts` dùng `implementation(project(":core"))`, `core/build.gradle.kts` dùng `java-library` và `api(project(":engine"))` nên App thấy cả kiểu Engine. `engine/build.gradle.kts` chỉ có chú thích, nhận plugin Java từ gốc. Chiều phụ thuộc biên dịch là **:app → :core → :engine**. Bản ZIP mang mã commit `f64a26dab73e5dbcd9373598b6b9593b073daf65`. Các số dòng dưới đây tính từ 1 trong bản ZIP, tính cả chú thích. Các danh sách khai báo giữ tên và kiểu tham số, lược thân hàm và annotation. Trường của record là final, có accessor cùng tên. `final` trên tham chiếu không khóa nội dung đối tượng.

`circuitsim.engine.analog` nhận topology dạng chỉ số nguyên. `circuitsim.engine.SimulationException` là ngoại lệ checked dùng chung với Digital. `CircuitCompiler.Run.build` tạo element và tên node. `Simulator` gọi solveDc hoặc advance, `CompiledCircuit.snapshot` đọc nghiệm đã chấp nhận. Engine không biết ID dây, vị trí linh kiện hay trạng thái UI.

```mermaid
flowchart TD
 S[Simulator] --> D[solveDc]
 S --> T[advanceSegment]
 T --> P[tryStep]
 D --> N[newton]
 P --> N
 N --> M[Mna.clear và stamp]
 M --> L[LuSolver.solve]
 L --> C{Hội tụ}
 C -->|Cần lặp| N
 C -->|Đạt| A[accept]
 C -->|Hết lượt| F[Tăng dần nguồn hoặc chia bước]
```

Có nhánh lỗi ném thẳng SimulationException trước khi thử lại. Xem bảng phân nhánh ở phần AnalogSolver.

## 2. Cấu trúc dữ liệu và bất biến

Quy ước $N=\text{nodeNames.length}-1$, $B=\sum_e e.\mathrm{branchCount}()$, $m=N+B$. Đất là node 0, $V_0=0$ và không chiếm hàng. Node 1…N chiếm hàng 0…N−1. Branch 0…B−1 chiếm hàng N…m−1. Cả dòng và điện áp đều dùng đơn vị SI.

$$
x=(V_1,\ldots,V_N,I_0,\ldots,I_{B-1})^\top,\qquad
\begin{bmatrix}G&B_i\\C_i&D\end{bmatrix}x=
\begin{bmatrix}j\\e\end{bmatrix}.
$$

Hàng node diễn tả KCL. Dòng dương quy ước rời chân thứ nhất sang chân thứ hai. Nguồn cấp công suất thường có dòng âm. Hàng branch diễn tả ràng buộc điện áp, có thể kèm hệ số dòng. Với op-amp, hàng điều khiển có hệ số ở input nhưng input không lấy dòng, nên không giả định ma trận đối xứng.

| Bộ nhớ | Thời điểm ghi | Rủi ro nếu dùng sai |
|---|---|---|
| `mna.a`, `mna.b` | Xóa và đóng góp lại mỗi vòng | LU sửa a tại chỗ. Muốn xem ma trận gốc phải dừng trước solve. |
| `st.x` | Nghiệm đoán trước stamp, thay bằng rhs sau solve | Có thể là nghiệm thử thất bại. |
| `st.prev` | Clone x trong accept | Được dùng để đọc điện áp công khai và khởi tạo lần thử tiếp. |
| `vHist/iHist/solvedClosed` | reset và accept | Là lịch sử vật lý. Không cập nhật trong từng lần tuyến tính hóa. |
| `vdLast/crossings/snaps` | Trong quá trình Newton | Là lịch sử thuật toán cục bộ, khởi tạo lại ở iteration 0. |

Không có đồng bộ. Đặc biệt `AnalogSolver.current` tạm đổi st.x ngay trong thao tác đọc. Không giải và đo từ hai luồng. Danh sách sao nông, element giữ branch gán bởi solver và lịch sử riêng. Dùng cùng instance trong hai solver có thể đổi branch của solver trước.

## 3. Phân tích từng tệp và phương thức

### `engine/src/main/java/circuitsim/engine/analog/AnalogElement.java`

- L3 · `public abstract class AnalogElement`
- L4 · `private final String name`
- L5 · `protected final int[] n`
- L6 · `protected int branch = -1`
- L8 · `protected AnalogElement(String name, int... nodes)`
- L13 · `public String name()`
- L15 · `public int branchCount()`
- L17 · `final void assignBranch(int first)`
- L19 · `public abstract void stamp(Mna m, AnalogState s)`
- L21 · `public boolean isNonlinear()`
- L23 · `public void accept(AnalogState s)`
- L25 · `public void reset()`
- L27 · `public abstract double current(AnalogState s)`

Constructor lưu name, clone nodes vào trường `protected final int[] n`. Các lớp cùng package như `AnalogSolver` truy cập trực tiếp `n`, không qua getter `nodes()`. `name` đọc tên. Không kiểm tra miền node. `branch` khởi tạo −1, `branchCount` mặc định 0, `assignBranch` ghi chỉ số nhánh đầu tiên do solver cấp. Không tự cộng N trước khi truyền cho branchRow. `isNonlinear` mặc định false. `stamp` đóng góp ma trận tại nghiệm đoán, `accept` mặc định rỗng, `reset` mặc định rỗng, `current` bắt buộc định nghĩa chiều dòng. Cờ phi tuyến và số nhánh được đọc khi dựng solver nên phải ổn định trong suốt phiên.

### `engine/src/main/java/circuitsim/engine/analog/AnalogState.java`

- L3 · `public final class AnalogState`
- L4 · `final int nodes`
- L5 · `double time`
- L6 · `double dt`
- L7 · `boolean dc = true`
- L8 · `double sourceScale = 1`
- L9 · `boolean limited`
- L10 · `int iteration`
- L11 · `double[] x`
- L12 · `double[] prev`
- L14 · `AnalogState(int nodes, int size)`
- L20 · `public double time()`
- L22 · `public double dt()`
- L24 · `public boolean isDc()`
- L26 · `public double sourceScale()`
- L28 · `public int iteration()`
- L30 · `public double v(int node)`
- L32 · `public double branch(int b)`
- L34 · `public void markLimited()`

Constructor cấp hai mảng riêng dài size, giữ nodes final. time, dt, dc, sourceScale, limited, iteration, x và prev là trường package có thể ghi. Ban đầu dc=true và sourceScale=1. `time/dt/isDc/sourceScale/iteration` trả trực tiếp trạng thái của lần thử. `v(0)` trả 0, `v(k)` đọc x[k−1], `branch(b)` đọc x[N+b]. `markLimited` bật cờ chung. Một element giới hạn điện áp là đủ để cả vòng chưa được chấp nhận.

### `engine/src/main/java/circuitsim/engine/analog/Mna.java`

- L5 · `public final class Mna`
- L6 · `final int nodes`
- L7 · `final int size`
- L8 · `final double[][] a`
- L9 · `final double[] b`
- L11 · `Mna(int nodes, int branches)`
- L18 · `void clear()`
- L23 · `public int nodeRow(int node)`
- L25 · `public int branchRow(int branch)`
- L27 · `public void add(int row, int col, double v)`
- L31 · `public void addRhs(int row, double v)`
- L35 · `public void conductance(int n1, int n2, double g)`
- L43 · `public void current(int n1, int n2, double i)`
- L48 · `public void branchIncidence(int n1, int n2, int branch)`
- L54 · `public void voltageSource(int n1, int n2, int branch, double v)`

Constructor cấp ma trận đặc size² và vector size, `clear` fill 0. `nodeRow` trả node−1, `branchRow` trả nodes+branch. `add` cộng dồn khi cả hàng và cột không âm. `addRhs` bỏ qua hàng âm. Nhờ đó cùng một stamp dùng được khi một chân nối đất. Không có kiểm tra biên trên. Node âm sai quy ước cũng có thể bị bỏ qua ở bước stamp.

Đặt $u=e_a-e_b$ trong không gian node với $e_0=0$. Với branch k, gọi $r=N+k$.

| Lời gọi | Thay đổi |
|---|---|
| `conductance(a,b,g)` | $G\gets G+guu^\top$. Hai đường chéo +g, hai phần tử ngoài đường chéo −g. |
| `current(a,b,i)` | $j\gets j-iu$. Dòng rời a đóng −i vào RHS a, +i vào b. |
| `branchIncidence(a,b,k)` | Thêm u vào cột r của các hàng KCL. Chưa có phương trình hàng r. |
| `voltageSource(a,b,k,v)` | Gọi branchIncidence, thêm $u^\top$ vào hàng r và cộng v vào b[r], ép $V_a-V_b=v$. |

**Ví dụ kiểm dấu bằng voltageDivider.** Gọi $g_1=1/4700$, $g_2=1/10000$, $\epsilon=10^{-12}$. V1 đặt 10 V giữa node 1 và 0, R1 nối 1–2, R2 nối 2–0.

$$
\begin{bmatrix}
g_1+\epsilon&-g_1&1\\
-g_1&g_1+g_2+\epsilon&0\\
1&0&0
\end{bmatrix}
\begin{bmatrix}V_1\\V_2\\I_{V1}\end{bmatrix}
=\begin{bmatrix}0\\0\\10\end{bmatrix}.
$$

$V_2=10g_1/(g_1+g_2+\epsilon)\approx6.80272$ V. $I_{V1}=-g_1(10-V_2)-10\epsilon\approx-0.68027$ mA. GMIN làm tổng dòng qua các linh kiện hiển thị lệch KCL một lượng rất nhỏ.

### `engine/src/main/java/circuitsim/engine/analog/Resistor.java`

- L3 · `public final class Resistor extends AnalogElement`
- L4 · `private double resistance`
- L6 · `public Resistor(String name, int a, int b, double resistance)`
- L11 · `public final void setResistance(double resistance)`
- L19 · `public void stamp(Mna m, AnalogState s)`
- L24 · `public double current(AnalogState s)`

Constructor dùng `setResistance`, chỉ nhận R hữu hạn dương. `stamp` gọi conductance với $1/R$, `current` trả $(V_a-V_b)/R$. Đổi resistance ảnh hưởng ngay công thức current trên điện áp cũ trước khi giải lại. Không có bản sao solvedResistance.

### `engine/src/main/java/circuitsim/engine/analog/Switch.java`

- L3 · `public final class Switch extends AnalogElement`
- L4 · `static final double R_ON = 1e-3`
- L5 · `static final double R_OFF = 1e9`
- L6 · `private boolean initiallyClosed`
- L7 · `private boolean closed`
- L8 · `private boolean solvedClosed`
- L10 · `public Switch(String name, int a, int b, boolean closed)`
- L17 · `public boolean isClosed()`
- L19 · `public void setClosed(boolean closed)`
- L21 · `public void setInitiallyClosed(boolean closed)`
- L27 · `public void reset()`
- L33 · `public void stamp(Mna m, AnalogState s)`
- L38 · `public void accept(AnalogState s)`
- L41 · `public double current(AnalogState s)`

Khởi tạo initiallyClosed, closed và solvedClosed cùng giá trị. `isClosed` đọc closed. `setClosed` chỉ đổi trạng thái yêu cầu. `setInitiallyClosed` đổi cả trạng thái yêu cầu và trạng thái dùng khi reset, giữ solvedClosed. `reset` lấy lại initiallyClosed và đồng bộ solvedClosed. `stamp` chọn theo closed, `accept` chép closed sang solvedClosed và `current` dùng solvedClosed với hiệu điện áp hiện hành.

`R_ON = 1e-3` Ω và `R_OFF = 1e9` Ω tương ứng $10^3$ và $10^{-9}$ S. Tỉ số $10^{12}$ giải thích yêu cầu chọn pivot có chuẩn hóa. Mở vẫn rò khoảng 5 nA ở 5 V. Tránh dùng closed mới với điện áp 5 V cũ vì có thể hiển thị sai 5000 A.

### `engine/src/main/java/circuitsim/engine/analog/Waveform.java`

- L3 · `public sealed interface Waveform`
- L4 · `double value(double t)`
- L6 · `record Dc(double level) implements Waveform`
- L7 · `public Dc`
- L11 · `public double value(double t)`
- L14 · `record Sine(double amplitude, double frequency, double offset) implements Waveform`
- L15 · `public Sine`
- L22 · `public double value(double t)`

Sealed interface chỉ có hai record. `Dc` yêu cầu level hữu hạn, `value(t)` luôn trả level. `Sine` yêu cầu amplitude, frequency, offset hữu hạn và frequency ≥0. Engine cho biên độ âm và tần số 0, registry Core yêu cầu cả hai dương. Giá trị là $v(t)=V_{\rm offset}+A\sin(2\pi f t)$. A là biên độ đỉnh. Không có tham số pha riêng.

### `engine/src/main/java/circuitsim/engine/analog/VoltageSource.java`

- L3 · `public final class VoltageSource extends AnalogElement`
- L4 · `private Waveform waveform`
- L6 · `public VoltageSource(String name, int plus, int minus, Waveform waveform)`
- L11 · `public void setWaveform(Waveform waveform)`
- L14 · `public int branchCount()`
- L17 · `public void stamp(Mna m, AnalogState s)`
- L23 · `public double current(AnalogState s)`

Một branch từ plus sang minus. Constructor và `setWaveform` gán trực tiếp tham chiếu, null sẽ lỗi khi stamp. `stamp` lấy waveform.value tại s.time() rồi nhân sourceScale trước voltageSource. DC tại t=0 lấy offset của Sine. Nếu gọi solveDc khi time khác 0 vẫn dùng thời điểm đó. `current` lấy s.branch(branch). Ammeter của Core chính là nguồn 0 V nên vẫn tốn một branch.

### `engine/src/main/java/circuitsim/engine/analog/Capacitor.java`

- L3 · `public final class Capacitor extends AnalogElement`
- L4 · `private double capacitance`
- L5 · `private final double initialVoltage`
- L6 · `private double vHist`
- L7 · `private double iHist`
- L8 · `private double geq`
- L9 · `private double ieq`
- L11 · `public Capacitor(String name, int a, int b, double capacitance, double initialVoltage)`
- L19 · `public final void setCapacitance(double c)`
- L25 · `public void reset()`
- L33 · `public void stamp(Mna m, AnalogState s)`
- L46 · `public void accept(AnalogState s)`
- L53 · `public double current(AnalogState s)`

`setCapacitance` yêu cầu C hữu hạn dương. Constructor kiểm initialVoltage hữu hạn rồi reset. `reset` đặt vHist bằng initialVoltage, iHist, geq, ieq bằng 0. `stamp` DC đặt geq=ieq=0 rồi trở về, tương đương hở. Trong quá độ đặt $h=dt$, $v=V_a-V_b$. Từ $i=C\,dv/dt$ với Backward Euler:

$$
i_k=\frac C h(v_k-v_{k-1})=g_{\rm eq}v_k-i_{\rm eq},\qquad
g_{\rm eq}=C/h,\quad i_{\rm eq}=g_{\rm eq}v_{\rm Hist}.
$$

Đóng conductance dương và nguồn dòng **−ieq** từ a sang b. Tại a, RHS nhận +ieq. `accept` tính iHist bằng 0 khi DC hoặc geq·v−ieq trước khi thay vHist bằng v. `current` trả iHist. Không cập nhật lịch sử ở giữa các lượt Newton.

Ví dụ 1 µF, 10 µs, ban đầu 5 V, tải 1 kΩ. $g=0.1$ S, $i_{\rm eq}=0.5$ A, $v_1=0.5/(0.101+\epsilon)\approx4.950495$ V. Dòng tụ khoảng −4.9505 mA. Nếu solveDc trước, R kéo node về 0 và accept ghi đè điện áp ban đầu. Ngay sau reset, vHist=5 vẫn không khiến voltage(node) trả 5 vì prev vừa được xóa.

### `engine/src/main/java/circuitsim/engine/analog/Inductor.java`

- L3 · `public final class Inductor extends AnalogElement`
- L4 · `private double inductance`
- L5 · `private final double initialCurrent`
- L6 · `private double iHist`
- L8 · `public Inductor(String name, int a, int b, double inductance, double initialCurrent)`
- L16 · `public final void setInductance(double l)`
- L22 · `public int branchCount()`
- L25 · `public void reset()`
- L30 · `public void stamp(Mna m, AnalogState s)`
- L42 · `public void accept(AnalogState s)`
- L47 · `public double current(AnalogState s)`

`setInductance` yêu cầu L hữu hạn dương, initialCurrent hữu hạn do constructor kiểm. `reset` khôi phục iHist. `branchCount` trả 1. `stamp` gọi branchIncidence rồi thêm +1,−1 vào hàng branch tại cột hai node. DC dừng ở đó, $V_a=V_b$ và dòng do KCL quyết định. Quá độ dùng $v=L\,di/dt$:

$$
V_a-V_b-\frac L h I_k=-\frac L h i_{\rm Hist}.
$$

Vì vậy hệ số đường chéo branch và RHS đều mang dấu âm cho lịch sử dương. `accept` đọc s.branch vào iHist, `current` trả iHist kể cả trước lần giải đầu tiên. solveDc cũng ghi đè initialCurrent. Đổi L hoặc C bằng setter không tự đổi lịch sử.

### `engine/src/main/java/circuitsim/engine/analog/Diode.java`

- L3 · `public final class Diode extends AnalogElement`
- L4 · `private static final double THERMAL_VOLTAGE = 0.025852`
- L5 · `private static final double MAX_EXP_ARG = 40.0`
- L6 · `private final double saturationCurrent`
- L7 · `private final double nVt`
- L8 · `private final double vCrit`
- L9 · `private double vdLast`
- L11 · `public Diode(String name, int anode, int cathode, double saturationCurrent, double emission)`
- L25 · `public boolean isNonlinear()`
- L28 · `public void reset()`
- L31 · `public void stamp(Mna m, AnalogState s)`
- L43 · `private double limit(double vNew, double vOld, AnalogState s)`
- L59 · `public double current(AnalogState s)`
- L63 · `private double diodeCurrent(double vd)`

Hai tham số saturationCurrent và emission phải hữu hạn dương. Đặt $I_s$ là dòng bão hòa, $u=nV_T$ với `THERMAL_VOLTAGE = 0.025852` V, $v=V_A-V_K$, $z=v/u$, $M=40$ theo `MAX_EXP_ARG = 40.0` và $\epsilon=\mathrm{GMIN}$. Constructor lưu nVt và $v_{\rm Crit}=u\ln(u/(\sqrt2 I_s))$. `isNonlinear` true, `reset` đặt vdLast=0.

`diodeCurrent` và đạo hàm dùng trong stamp:

$$
I(v)=I_s\begin{cases}
e^z-1 & z\le M\\
e^M(1+z-M)-1 & z>M
\end{cases}+\epsilon v,\qquad
g(v)=I_s e^{\min(z,M)}/u+\epsilon.
$$

Đoạn trên 40 là tiếp tuyến liên tục cả giá trị và độ dốc, không chặn dòng ở một hằng số. GMIN của diode nằm **giữa hai cực**, độc lập GMIN từng node xuống đất. `current` tính theo điện áp thực trong s, không dùng vdLast.

`stamp` lấy vNew từ x. Ở iteration 0 đặt vdLast=vNew trước khi gọi `limit` nên lần đầu không hạn chế bước nhảy. Gọi $w=v_{\rm Old}$ và $a=1+(v_{\rm New}-w)/u$. Chỉ khi $v_{\rm New}>\max(v_{\rm Crit},u)$ và $|v_{\rm New}-w|>2u$ mới markLimited và chọn

$$
v_*=\begin{cases}
w+u\ln a & w>0,\ a>0\\
v_{\rm Crit} & w>0,\ a\le0\\
u\ln(v_{\rm New}/u)& w\le0.
\end{cases}
$$

Ngoài điều kiện đó $v_*=v_{\rm New}$. Ghi vdLast bằng $v_*$. Tuyến tính hóa $I(v)\approx g(v_*)v+[I(v_*)-g(v_*)v_*]$. Phần trong ngoặc là đối số current có dấu, còn độ dốc vào conductance. Với $I_s=10^{-14}$ A, n=1 và bước thử 0→5 V ở vòng sau, điểm stamp giảm còn khoảng 0.136 V. Chỉ giới hạn điểm tuyến tính hóa, không ghi trực tiếp 0.136 vào vector nghiệm.

### `engine/src/main/java/circuitsim/engine/analog/OpAmp.java`

- L3 · `public final class OpAmp extends AnalogElement`
- L4 · `private final double gain`
- L5 · `private final double mid`
- L6 · `private final double half`
- L7 · `private final double center`
- L8 · `private final double band`
- L9 · `private double vdLast`
- L10 · `private int crossings`
- L11 · `private int snaps`
- L13 · `public OpAmp(String name, int plus, int minus, int out, double gain, double vMax, double vMin)`
- L27 · `public int branchCount()`
- L30 · `public boolean isNonlinear()`
- L33 · `public void reset()`
- L39 · `private double output(double vd)`
- L43 · `private double slope(double vd)`
- L49 · `public void stamp(Mna m, AnalogState s)`
- L79 · `public double current(AnalogState s)`

Ba node lần lượt plus, minus, out. Gain A hữu hạn dương, hai rail hữu hạn và vMax>vMin. Constructor tính $m=(V_{\max}+V_{\min})/2$, $h=(V_{\max}-V_{\min})/2$, center $c=m/A$, band $b=h/A$. Một branch từ out tới 0, phi tuyến. Với $v=V_+-V_-$:

$$
F(v)=m+h\tanh((Av-m)/h),\qquad
F'(v)=A[1-\tanh^2((Av-m)/h)].
$$

`output` và `slope` trả hai biểu thức trên. Với rail không đối xứng, tâm chuyển tiếp ở c, không mặc định $F(0)=0$. `stamp` thêm branchIncidence(out,0,branch), không lấy dòng từ input. Hàng branch là $V_o-gV_++gV_-=F(v_*)-gv_*$ với $g=F'(v_*)$. `current` đọc dòng nhánh hướng từ output về đất.

`reset` xóa vdLast, crossings, snaps. Iteration 0 đặt vdLast bằng điện áp thử và xóa hai bộ đếm. Ở mỗi lượt, chỉ khi $(v_{\rm Last}-c)(v-c)<0$ và $|v-v_{\rm Last}|>4b$ mới tăng crossings. Từ lần thứ hai nếu snaps<3, kéo điểm stamp về c, tăng snaps, markLimited. Nếu nhánh đó không chạy và crossings>6, thay đổi từ vdLast theo dấu của hiệu với độ lớn $\max(4b,0.25|v_{\rm Last}-c|)$ rồi markLimited. Lưu điểm đã sửa làm vdLast. Mục tiêu là thoát tình trạng hai tiếp tuyến bão hòa luân phiên, đồng thời cho phép lần chuyển rail đầu của phản hồi dương.

### `engine/src/main/java/circuitsim/engine/analog/LuSolver.java`

- L3 · `final class LuSolver`
- L4 · `static final class SingularException extends Exception`
- L5 · `final int column`
- L7 · `SingularException(int column)`
- L13 · `private LuSolver()`
- L15 · `static void solve(double[][] a, double[] b) throws SingularException`

Lớp nội bộ chỉ có `solve` tĩnh. `SingularException` giữ column final, gọi super(null,null,false,false) để tắt suppression và stack trace. Tên column có thể chứa **chỉ số hàng** nếu lỗi phát hiện khi quét ban đầu.

1. Đặt m=b.length. Tính $s_r=\max_j|a_{rj}|$ trên ma trận đầu. Hệ số không hữu hạn hoặc hàng toàn 0 gây SingularException(r). Không kiểm tra b tại đây.
2. Với cột k, chọn $p=\arg\max_{r\ge k}|a_{rk}|/s_r$ bằng so sánh lớn hơn nghiêm ngặt, hòa thì giữ hàng trước. Tỉ lệ tốt nhất phải **lớn hơn** $10^{-15}$. Đổi đồng thời tham chiếu hai hàng, hai phần tử b và hai scale. Scale đi theo hàng gốc, không tính lại sau mỗi lần khử.
3. Kiểm pivot hữu hạn và khác 0. Tính inv=1/pivot, $f=a_{rk}\,\mathrm{inv}$. Nếu f=0 bỏ qua. Nếu khác, đặt $a_{rk}=0$, trừ $f a_{kj}$ cho các cột j>k và trừ $f b_k$ khỏi $b_r$.
4. Thế lùi $b_r\gets(b_r-\sum_{j>r}a_{rj}b_j)/a_{rr}$ từ m−1 về 0. b chính là nghiệm. Đây là khử Gauss với chọn trụ từng phần có chuẩn hóa, tương đương áp dụng $PA=LU$ và thế tiến đồng thời. Không giữ các hệ số L để giải lại RHS khác.

Ví dụ hàng [1,1000] có pivot tuyệt đối 1 nhưng tỉ lệ 0.001, hàng [0.5,1] có tỉ lệ 0.5 nên được chọn trước. Chi phí ma trận đặc $O(m^2)$ bộ nhớ, $O(m^3)$ thời gian mỗi lần giải. Chụp cả a và b trước solve để kiểm $Ax-b$ độc lập.

### `engine/src/main/java/circuitsim/engine/analog/AnalogSolver.java`

- L9 · `public final class AnalogSolver`
- L10 · `static final double GMIN = 1e-12`
- L11 · `private static final int MAX_ITERATIONS = 150`
- L12 · `private static final int MAX_HALVINGS = 12`
- L14 · `private final List<AnalogElement> elements`
- L15 · `private final String[] nodeNames`
- L16 · `private final Mna mna`
- L17 · `private final AnalogState st`
- L18 · `private final boolean nonlinear`
- L19 · `private int worstRow = -1`
- L21 · `public AnalogSolver(List<AnalogElement> elements, String[] nodeNames)`
- L40 · `public void reset()`
- L48 · `public double time()`
- L50 · `public int nodeCount()`
- L52 · `public double voltage(int node)`
- L54 · `public double current(AnalogElement e)`
- L64 · `public void solveDc() throws SimulationException`
- L82 · `public void advance(double dt) throws SimulationException`
- L87 · `private void advanceSegment(double dt, int depth) throws SimulationException`
- L96 · `private boolean tryStep(double dt) throws SimulationException`
- L120 · `private void accept()`
- L125 · `private SimulationException lastFailure`
- L127 · `private boolean newton(boolean allowRetry) throws SimulationException`
- L176 · `private SimulationException convergenceError(String where)`
- L184 · `private String unknownName(int row)`

**Khởi tạo và đọc.** Constructor sao list, clone tên, tính N, gán branch liên tiếp cho từng element có branchCount>0 và OR các isNonlinear. Tạo Mna, AnalogState rồi reset. `reset` fill x,prev bằng 0, đặt time=0, dc=true và gọi reset từng element. Không xóa riêng dt, iteration, worstRow, limited hay lastFailure ở đây. `time` trả st.time, `nodeCount` có cả đất. `voltage` đọc prev với ngoại lệ node 0 luôn 0. `current` lưu x, trỏ x sang prev trong try, trả e.current rồi khôi phục trong finally. Không kiểm e có thuộc solver.

**Vòng newton(allowRetry).** Đặt lastFailure=null. Nếu tuyến tính chỉ một lượt, nếu có phần tử phi tuyến tối đa `MAX_ITERATIONS = 150`.

1. Ghi iteration từ 0, clear ma trận, cộng `GMIN = 1e-12` vào đúng N đường chéo node, không cộng vào branch. Xóa limited rồi gọi stamp theo thứ tự danh sách.
2. Clone mna.b thành rhs, gọi LuSolver.solve(mna.a,rhs). Hệ được xây cho nghiệm kế tiếp trực tiếp. Với $F(x)=0$, dạng Newton tương đương $J(x_k)x_{k+1}=J(x_k)x_k-F(x_k)$ khi không dùng giới hạn điểm stamp.
3. Kiểm hữu hạn từng nghiệm. Với nghiệm cũ $x_i$ và mới $y_i$ tính

$$
T_i=10^{-6}\max(|y_i|,|x_i|)+
\begin{cases}10^{-9}& i<N\\10^{-12}&i\ge N,\end{cases}
\quad E=\max_i\frac{|y_i-x_i|}{T_i}.
$$

4. Thay st.x bằng rhs. Tuyến tính trả true ngay. Phi tuyến cần iter>0, $E\le1$ và limited=false. Lưu worstRow theo tỉ lệ lớn nhất khi chưa đạt. Nếu tất cả sai lệch 0 thì worst có thể là −1. Hết lượt trả false. Đây là kiểm thay đổi giữa hai nghiệm, không có ngưỡng residual độc lập.

| Tình huống | Phản ứng |
|---|---|
| LU singular hoặc rhs không hữu hạn, mạch tuyến tính | Ném SimulationException ngay cả khi allowRetry=true |
| Phi tuyến, allowRetry=false và iter=0, cùng lỗi | Ném ngay, bỏ qua source stepping |
| Phi tuyến còn lại, cùng lỗi | Lưu lastFailure và trả false |
| Hết vòng không hội tụ | Trả false, dùng convergenceError nếu không có lastFailure |

**DC.** `solveDc` đặt dc=true, dt=0, x=prev.clone(), sourceScale=1 và gọi newton(false). Nếu trả false, đặt x bằng vector 0 và thử newton(true) tại $k/10$ với k=1…10. Dùng nghiệm mức trước làm đoán mức sau, dừng ở mức lỗi đầu tiên, trả sourceScale về 1. Chỉ VoltageSource trong các lớp hiện có nhân hệ số này. Nếu vẫn thất bại ném lastFailure hoặc convergenceError. Thành công mới gọi `accept` một lần. Không tự đưa time về 0.

**Quá độ.** `advance` yêu cầu dt hữu hạn dương, gọi `advanceSegment(dt,0)`. `tryStep` lưu time,dt,dc trước đó, chuyển sang dc=false, đưa thời gian tới cuối khoảng, đặt dt mới và clone prev vào x. Chạy newton(true), thành công thì accept, đánh dấu accepted. finally khôi phục ba trường đã lưu nếu chưa accepted. x tạm và trạng thái giới hạn của linh kiện không được sao lưu toàn bộ. `accept` clone x vào prev trước khi gọi từng e.accept.

Nếu tryStep trả false, ở độ sâu dưới `MAX_HALVINGS = 12` giải đệ quy hai nửa liên tiếp. Độ sâu 12 vẫn thử trước khi báo lỗi. Khoảng nhỏ nhất theo lý thuyết là $dt/4096$, tối đa 4096 lá thành công. Đây là chia để đạt hội tụ, không phải điều khiển sai số cắt cụt. Nếu nửa đầu thành công và nửa sau thất bại, nửa đầu **vẫn được chấp nhận**. Nếu tryStep ném trực tiếp thì không vào nhánh chia.

`unknownName` chuyển hàng node thành chuỗi node kèm nodeNames[row+1]. Hàng còn lại trừ N rồi dò khoảng branch của từng element, nếu không tìm thấy dùng branch k. `convergenceError` dùng worstRow hoặc the circuit, kèm gợi ý giảm bước, thêm điện trở nối tiếp hay kiểm tra hồi tiếp. Thời gian thất bại in Locale.ROOT với %.4g s. Lỗi singular gợi ý vòng nguồn hoặc cuộn cảm, lỗi số không hữu hạn gợi ý tham số cực trị.

### `engine/src/main/java/circuitsim/engine/SimulationException.java`

- L3 · `public final class SimulationException extends Exception`
- L4 · `private final String hint`
- L5 · `private final String culprit`
- L7 · `public SimulationException(String message, String hint, String culprit)`
- L13 · `public String hint()`
- L15 · `public String culprit()`

Constructor chuyển message cho Exception, lưu hint và culprit final, không ép khác null. `hint` trả hướng dẫn và `culprit` trả vị trí nghi ngờ. Digital có thể dùng tên cổng. Analog có thể trả node N1 thay vì ID component. UI đưa chuỗi này vào danh sách ID nếu khác null nên không phải lỗi nào cũng chọn được ký hiệu.

## 4. Hợp đồng bàn giao

- Core phải cung cấp names[0] cho đất và đủ tên cho mọi node dương. Đảm bảo chỉ số hợp lệ trước constructor. Cần phân biệt số net hình học và node Engine. Nhiều net đất rời đều thành 0.
- Core kiểm vòng nguồn áp, ammeter và output opamp. Cuộn cảm không có cờ sourceLike dù stamp DC là ngắn mạch. GMIN không xử lý được hai ràng buộc nguồn phụ thuộc tuyến tính. Giữ nhánh phát hiện singular ngay cả khi compiler báo ok.
- `Simulator.step(dt)` gọi analog `advance(dt)` trước, đọc lại `analog.time()`, chạy `digital.runUntil(nextTime)` rồi mới gán `time = nextTime`. `SimulationController` khi Run lấy snapshot sau reset và bước trực tiếp bằng `step`.
- Binding giữ instance dùng đo. `CompiledCircuit.toggle` chỉ thay closed của Switch, `snapshot` trước step kế tiếp vẫn dùng solvedClosed. Không đổi tên hay thứ tự chân nếu chưa đồng bộ Parts, phép đo và test.
- Khi thêm phần tử động, xác định chiều dòng, số branch, stamp DC, stamp quá độ, dữ liệu chỉ ghi sau accept và ý nghĩa current sau reset. Kiểm với một chân nối đất và cả hai chân khác đất để phát hiện sai dấu.

## 5. Trường hợp biên, lỗi và kiểm thử

### `engine/src/test/java/circuitsim/engine/AnalogSolverTest.java`

- L21 · `final class AnalogSolverTest`
- L22 · `private static String[] names(int n)`
- L28 · `private static AnalogSolver solver(int nodes, AnalogElement... e)`
- L32 · `private static void assertWithin1Percent(double expected, double actual)`
- L37 · `void voltageDivider() throws Exception`
- L49 · `void rcChargeMatchesExponential() throws Exception`
- L61 · `void capacitorInitialVoltageDischarges() throws Exception`
- L69 · `void rlCurrentRise() throws Exception`
- L79 · `void seriesRlcStepResponse() throws Exception`
- L97 · `void inductorIsShortInDc() throws Exception`
- L106 · `void diodeForwardBiasSatisfiesKvl() throws Exception`
- L119 · `void halfWaveRectifierBlocksNegativeHalf() throws Exception`
- L134 · `void nonInvertingAmplifier() throws Exception`
- L143 · `void invertingAmplifierTransient() throws Exception`
- L155 · `void opAmpSaturatesAtRails() throws Exception`
- L164 · `void switchOpensAndCloses() throws Exception`
- L176 · `void voltageSourceLoopIsReported()`
- L186 · `void opAmpRecoversFromSaturation() throws Exception`
- L198 · `void diodeReverseBiasCurrentAndOpenSwitchHighDynamicRange() throws Exception`
- L215 · `void inductorReportsInitialCurrentAtReset()`
- L222 · `void positiveFeedbackSchmittTriggerSwitchesCleanly() throws Exception`
- L240 · `void failedLinearStepDoesNotAdvanceSolverTime()`

Chạy `./gradlew :engine:test --tests circuitsim.engine.AnalogSolverTest`. `names(n)` tạo GND,N1… tới N(n−1). `solver` nhận số node **kể cả đất** và List.of các element. `assertWithin1Percent` dùng dung sai tuyệt đối $0.01|expected|+10^{-9}$. Các ngưỡng riêng ghi dưới đây thay cho helper này.

**Mạch tuyến tính và điều kiện đầu**

1. `voltageDivider` dùng ma trận ví dụ ở Mna, so điện áp node 2, dòng R1 dương và dòng V1 âm. Bắt đảo hướng branch.
2. `rcChargeMatchesExponential` R=1 kΩ, C=1 µF, $\tau=1$ ms, $dt=\tau/100$. Sau mỗi 50 trong 300 bước so với $5(1-e^{-t/\tau})$. Bỏ GMIN, nghiệm BE là $5[1-(1+dt/\tau)^{-k}]$, giải thích sai lệch nhỏ.
3. `capacitorInitialVoltageDischarges` cùng RC, ban đầu 5 V, sau 100 bước 10 µs kỳ vọng $5/e$ V. Nếu vô tình giải DC trước sẽ mất điện áp đầu.
4. `rlCurrentRise` R=100 Ω, L=10 mH, $\tau=L/R=100$ µs. 200 bước $\tau/100$ với nguồn 1 V cho $0.01(1-e^{-2})$ A. Bắt sai dấu RHS của inductor.
5. `seriesRlcStepResponse` R=10 Ω, L=1 mH, C=1 µF, nguồn 1 V. Chạy 3000 bước $10^{-7}$ s, mỗi 250 bước so điện áp tụ với dung sai tuyệt đối 0.01 V. Từ $LCv''+RCv'+v=1$ có $\alpha=R/(2L)$, $\omega_0=1/\sqrt{LC}$, $\omega_d=\sqrt{\omega_0^2-\alpha^2}$ và

$$
v(t)=1-e^{-\alpha t}\left(\cos\omega_d t+\frac{\alpha}{\omega_d}\sin\omega_d t\right).
$$

6. `inductorIsShortInDc` nguồn 2 V qua L và 100 Ω cho 20 mA. Nếu bỏ hẳn branch DC sẽ làm hở mạch.
7. `inductorReportsInitialCurrentAtReset` đọc 0.25 A với dung sai $10^{-12}$ ngay sau dựng solver, khi vector prev đang bằng 0.

**Phi tuyến và dải động**

8. `diodeForwardBiasSatisfiesKvl` 5 V, diode $I_s=10^{-14}$ A, n=1 và 1 kΩ. So $5-V_o$ với $0.025852\ln(1+V_o/(1000I_s))$, đồng thời buộc $0.6<V_d<0.75$ V.
9. `halfWaveRectifierBlocksNegativeHalf` nguồn sin 5 V, 50 Hz. 2000 bước 10 µs phủ một chu kỳ. Đỉnh phải khớp 5 V trừ áp diode tính từ chính dòng đỉnh tải 1 kΩ, đáy lớn hơn −1 mV.
10. `nonInvertingAmplifier` gain $10^5$, rail ±15 V, hai R 10 kΩ. Với 0.5 V cần $0.5(1+R_f/R_g)=1$ V. Kiểm thứ tự chân +,−.
11. `invertingAmplifierTransient` sin 1 kHz biên độ 1 V, $R_i=1$ kΩ, $R_f=4.7$ kΩ. So từng bước trong 100 bước 10 µs với $-4.7\sin(2\pi1000t)$, dung sai 0.047 V. Kiểm cả pha lấy mẫu.
12. `opAmpSaturatesAtRails` input 1 V, rail 0…5 V và tải 10 kΩ, cần gần 5 V. Ca này chỉ kiểm rail trên.
13. `switchOpensAndCloses` 5 V qua switch và 1 kΩ, DC mở cho gần 0 trong 1 mV. Đóng và advance 1 µs phải gần 5 V.
14. `opAmpRecoversFromSaturation` khuếch đại không đảo hệ số 2, 10 V vào bị chặn ở 15 V. Thay waveform bằng 1 V, bước 10 µs phải về 2 V. Phát hiện tiếp tuyến bị kẹt ở rail.
15. `diodeReverseBiasCurrentAndOpenSwitchHighDynamicRange` ở −10 V đòi $I_D=I_R+I_S$ trong $10^{-15}$ A. GMIN node gây sai khác nhỏ ở node này. Mạch thứ hai 5 V có tải 10 Ω và nhánh mở 1 GΩ, đòi node 2 >3.5 V để bắt lỗi điều kiện số.
16. `positiveFeedbackSchmittTriggerSwitchesCleanly` nguồn sin 3 V, 100 Hz, R vào 10 kΩ, hồi tiếp 90 kΩ và tải 10 kΩ. $V_+\approx(9V_{in}+V_o)/10$, ngưỡng xấp xỉ ±1.667 V. Sau DC và 200 bước 50 µs, max>14.5 và min<−14.5 V. Chỉ kiểm cực trị, không đếm số lần chuyển.

**Lỗi**

17. `voltageSourceLoopIsReported` hai nguồn 5 V và 3 V cùng node khiến hàng ràng buộc phụ thuộc. solveDc phải ném lỗi có cannot be solved và hint chứa loop.
18. `failedLinearStepDoesNotAdvanceSolverTime` cùng cấu hình, advance 1 ms phải ném lỗi và giữ time đúng 0. Không suy rộng thành rollback toàn bộ cây chia bước.

Chưa có assertion trực tiếp cho pivot đúng ngưỡng, source stepping đủ mười mức, diode đúng $z=40$, trạng thái sau lỗi ở nửa bước thứ hai hay số lần snap. Khi tái hiện lỗi, ghi lần lượt time/dt/depth, sourceScale, iteration, limited, worstRow và bản sao ma trận trước LU.

