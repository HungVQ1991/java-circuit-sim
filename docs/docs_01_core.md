# 01 · Core — Từ tọa độ lưới đến mạch thực thi

## 1. Vai trò kiến trúc và đồ thị phụ thuộc

Trong `settings.gradle.kts`, dự án `circuitsim` gồm ba module, dùng Foojay resolver 1.0.0. `build.gradle.kts` ở gốc cấu hình Java **25**, UTF-8, `-Xlint:all,-serial,-this-escape`, Maven Central, JUnit BOM 5.14.5, Jupiter và launcher chạy qua JUnit Platform. `app/build.gradle.kts` dùng `implementation(project(":core"))`, `core/build.gradle.kts` dùng `java-library` và `api(project(":engine"))` nên App thấy cả kiểu Engine. `engine/build.gradle.kts` chỉ có chú thích, nhận plugin Java từ gốc. Chiều phụ thuộc biên dịch là **:app → :core → :engine**. Bản ZIP mang mã commit `f64a26dab73e5dbcd9373598b6b9593b073daf65`. Các số dòng dưới đây tính từ 1 trong bản ZIP, tính cả chú thích. Các danh sách khai báo giữ tên và kiểu tham số, lược thân hàm và annotation. Trường của record là final, có accessor cùng tên. `final` trên tham chiếu không khóa nội dung đối tượng.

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
| PartDef, PropertyDef, PinDef | Đăng ký một lần khi nạp Parts | Thứ tự chân là hợp đồng với builder, Symbols và trình kiểm tra. |
| Connectivity, Run | Dựng lại cho từng cấu trúc | Wire index chỉ hợp lệ với đúng danh sách đã phân tích. Run giữ bộ đếm nên chỉ dùng một lần. |
| CompiledCircuit, Binding | Một luồng điều khiển phiên chạy | Element mang trạng thái riêng. Đổi công tắc lúc chạy không ghi ngược thuộc tính ban đầu. |
| Problem, Result, Snapshot | Công bố qua bản sao cấu trúc | Result vẫn trỏ tới phiên chạy có thể thay đổi. Snapshot chụp số đo độc lập. |

