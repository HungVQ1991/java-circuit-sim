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
