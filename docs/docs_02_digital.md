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
