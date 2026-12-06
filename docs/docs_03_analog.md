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
