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
- L15 · `public int[] nodes()`
- L17 · `public int branchCount()`
- L19 · `final void assignBranch(int first)`
- L21 · `public abstract void stamp(Mna m, AnalogState s)`
- L23 · `public boolean isNonlinear()`
- L25 · `public void accept(AnalogState s)`
- L27 · `public void reset()`
- L29 · `public abstract double current(AnalogState s)`

Constructor lưu name, clone nodes vào n. `nodes` clone khi trả, `name` đọc tên. Không kiểm tra miền node. `branch` khởi tạo −1, `branchCount` mặc định 0, `assignBranch` ghi chỉ số nhánh đầu tiên do solver cấp. Không tự cộng N trước khi truyền cho branchRow. `isNonlinear` mặc định false. `stamp` đóng góp ma trận tại nghiệm đoán, `accept` mặc định rỗng, `reset` mặc định rỗng, `current` bắt buộc định nghĩa chiều dòng. Cờ phi tuyến và số nhánh được đọc khi dựng solver nên phải ổn định trong suốt phiên.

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
