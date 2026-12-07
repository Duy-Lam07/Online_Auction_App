# Hệ Thống Đấu Giá Trực Tuyến (Online Auction App)

**Môn học:** Lập trình nâng cao — ĐH Công nghệ (UET), ĐHQGHN  
**Nhóm 12:** Nguyễn Thị Ngọc Anh · Ngô Duy Lâm · Đặng Thành Long · Hoàng Vũ Đạt

---

## 1. Mô tả bài toán & phạm vi

Hệ thống đấu giá trực tuyến theo kiến trúc **Client–Server**, cho phép nhiều người dùng đồng thời tham gia đấu giá sản phẩm theo thời gian thực qua kết nối TCP Socket[cite: 1].

**Phạm vi bao gồm:**
* Quản lý người dùng (`Bidder` / `Seller` / `Admin`) với phân quyền rõ ràng
* CRUD sản phẩm đấu giá, kiểm duyệt sản phẩm và lưu trữ hình ảnh đồng bộ qua Server (`server_uploads/`)
* Phiên đấu giá thời gian thực với cập nhật giá tức thời (Observer + TCP Socket Push)
* Đấu giá tự động (Auto-Bidding) xử lý cạnh tranh giá theo thời gian thực
* Biểu đồ lịch sử giá realtime (`PriceLineChart`)
* Quản lý ví điện tử (nạp tiền, quản lý số dư khả dụng / tạm khóa khi đặt giá)
* Giao diện quản trị (Admin Dashboard), quản lý người dùng, sản phẩm, phiên đấu giá, lịch sử giao dịch và hồ sơ cá nhân[cite: 1, 9]

---

## 2. Công nghệ & yêu cầu cài đặt

| Thành phần | Công nghệ | Phiên bản |
| :--- | :--- | :--- |
| Ngôn ngữ | Java | JDK 21+ |
| Build Tool | Maven | 3.9+ |
| Client GUI | JavaFX + FXML | 21 |
| Server Database | MySQL | 8.x |
| Serialization | Gson | 2.10.1 |
| Image Storage | Local Server Storage (`server_uploads/`) | — |
| Logging | SLF4J + Logback | 2.0.9 / 1.4.14 |
| Unit Test | JUnit 5 + Mockito | 5.10.2 / 5.11.0 |
| CI/CD | GitHub Actions | — |
| Code Quality | Qodana | — |[cite: 2, 9]

### Yêu cầu cài đặt
1. **JDK 21 trở lên** — [Download](https://www.oracle.com/java/technologies/downloads/)
2. **Maven 3.9+** — [Download](https://maven.apache.org/download.cgi) (hoặc dùng Maven Wrapper `./mvnw` có sẵn trong thư mục gốc)
3. **MySQL Server** — Khởi chạy dịch vụ MySQL và cấu hình thông số kết nối trong `DatabaseConnection.java`
4. **Clone repo và cài dependencies:**
   ```bash
   git clone [https://github.com/Duy-Lam07/Online_Auction_App.git](https://github.com/Duy-Lam07/Online_Auction_App.git)
   cd Online_Auction_App
   mvn clean install
   ```[cite: 2, 9]

---

## 3. Cấu trúc thư mục & Các module chính

Dự án được tổ chức theo kiến trúc **Client–Server** đa tầng với cấu trúc thư mục thực tế trong `src/` như sau[cite: 3]:

```text
Online_Auction_App/
├── src/main/java/com/auction/
│   ├── client/             # Client Module (JavaFX App, Controllers, Microservices, Session, View)
│   ├── server/             # Server Module (Engine, Runtime, Service, DAO, Database, Network)
│   ├── common/             # Domain Models, DTOs & Utilities
│   └── models/             # Base Entity Model
├── src/main/resources/     # Resources (11 tệp giao diện FXML, style.css, hình ảnh)
├── src/test/               # Unit Tests (23 lớp kiểm thử với JUnit 5 & Mockito)
└── server_uploads/         # Thư mục lưu trữ hình ảnh sản phẩm đồng bộ trên Server
```[cite: 3, 9]

### Chi tiết các Module chính:

1. **Client Module (`com.auction.client`):**
   * **Khởi chạy (`Launcher`, `ClientApp`):** Điểm vào ứng dụng JavaFX phía người dùng.
   * **Giao diện & Điều khiển (`controller/`):** Gồm các Controller quản lý luồng hiển thị và tương tác của 11 màn hình FXML (`LoginController`, `MainController`, `HomeController`, `AuctionDetailController`, `SellerProductController`, `AdminController`, `PheDuyetSanPhamController`, `QuanLyNguoiDungController`, `QuanLyPhienDauGiaController`, `QuanLySanPhamController`, `SceneNavigator`).
   * **Lớp dịch vụ (`microservice/`):** Đóng gói các nghiệp vụ gọi API sang Server gồm `AuthService`, `UserService`, `AuctionBidService`, `BidHistoryService`, `TransactionService`, `AdminService` cùng các lớp ngoại lệ (`DuplicateUsernameException`, `ValidationException`, `ServiceOperationException`).
   * **Phiên làm việc & Biểu đồ (`session/`, `view/`):** Lưu trạng thái đăng nhập hiện tại (`UserSession`) và vẽ biểu đồ biến động giá (`PriceLineChart`).

2. **Server Module (`com.auction.server`):**
   * **Khởi chạy (`ServerApp`):** Điểm vào khởi động Server TCP Socket và các dịch vụ nền.
   * **Realtime Engine (`engine/`):** Quản lý trạng thái phiên đấu giá thời gian thực (`AuctionSession`), luồng xử lý từng kết nối client (`ClientHandler`) và bộ đấu giá tự động (`AutoBidManager`).
   * **Tầng Runtime (`runtime/`):** Điều phối request (`ApiRequestDispatcher`), xử lý lệnh đặt giá qua socket (`AuctionCommandHandler`), quản lý danh sách phiên đang hoạt động (`AuctionSessionRegistry`), đẩy thông báo thời gian thực (`ServerNotifier`) và đồng bộ dữ liệu định kỳ xuống Database (`BackgroundSyncService`).
   * **Nghiệp vụ & Truy xuất dữ liệu (`service/`, `dao/`, `database/`):** Xử lý logic nghiệp vụ đấu giá (`AuctionService`), quản lý kết nối MySQL (`DatabaseConnection`) và thao tác CSDL qua các lớp DAO (`UserDAO`, `ItemDAO`, `AuctionDAOImpl`, `AuctionItemDAOImpl`, `AutoBidDAOImpl`, `TransactionDAOImpl`).
   * **Network Layer (`server/network/`):** Quản lý giao tiếp TCP Socket và đóng gói gói tin Request–Response (`ClientSocket`, `ApiClient`, `ApiRequest`, `ApiResponse`).

3. **Common & Domain Models (`com.auction.common` & `com.auction.models`):**
   * **Cây kế thừa người dùng (`common/model/users/`):** `User` (abstract) $\rightarrow$ `Bidder`, `Seller`, `Admin` cùng enum `Role`.
   * **Cây kế thừa & Factory sản phẩm (`common/model/items/`):** `Item` $\rightarrow$ `Art`, `Electronics`, `Vehicle` và lớp khởi tạo `ItemFactory` (Factory Pattern).
   * **Thực thể đấu giá (`common/model/auctions/`):** `Auction`, `AuctionStatus`, `BidTransaction`.
   * **DTO & Tiện ích (`common/dto/`, `common/util/`):** `AuctionSummary`, `BidHistoryPoint`, `DashboardStatsDTO`, `ProductAuctionInfo`, `Transaction`, `UserBidHistoryDTO`, `UserDTO`, `UserProfileDTO`, `AdminRecordDTO` và tiện ích đồng bộ ảnh `ImageSyncUtil`.[cite: 3, 4, 9]

---

## 4. Vị trí file `.jar`

Sau khi build bằng Maven (`mvn clean package`), dự án tạo ra 2 file **fat JAR** (đã đóng gói toàn bộ dependencies)[cite: 4]:

```text
Online_Auction_App/
├── server.jar              <- JAR Server (có sẵn tại thư mục gốc)
├── client.jar              <- JAR Client (có sẵn tại thư mục gốc)
└── target/
    ├── server.jar          <- Được tạo sau khi chạy mvn package
    └── client.jar          <- Được tạo sau khi chạy mvn package
```[cite: 4, 9]

| File | Main Class | Mô tả |
| :--- | :--- | :--- |
| `server.jar` | `com.auction.server.ServerApp` | Khởi chạy Server TCP Socket lắng nghe kết nối từ Client |
| `client.jar` | `com.auction.client.Launcher` | Khởi chạy Client JavaFX (giao diện đồ họa người dùng) |[cite: 4, 9]

> **Lưu ý:** Hai file `.jar` đã được đóng gói sẵn tại **thư mục gốc** của dự án, có thể chạy trực tiếp mà không cần build lại[cite: 4, 9].

---

## 5. Hướng dẫn chạy Server / Client

### Yêu cầu trước khi chạy
* **JDK 21** trở lên đã được cài đặt và cấu hình biến môi trường `JAVA_HOME`
* **MySQL Server** đã khởi động và cấu hình đúng thông tin kết nối trong `DatabaseConnection.java`[cite: 5, 9]

### Cách 1: Chạy bằng file `.jar` (khuyên dùng)

**Bước 1 — Khởi động Server:**
```bash
java -jar server.jar
```
Khi thấy dòng log thông báo Server khởi động thành công trên terminal nghĩa là Server đã sẵn sàng nhận kết nối[cite: 5].

**Bước 2 — Khởi động Client:**  
Mở một terminal **mới** (giữ nguyên terminal Server đang chạy), sau đó chạy:
```bash
java -jar client.jar
```
Giao diện đăng nhập JavaFX sẽ hiện ra. Có thể mở **nhiều Client** cùng lúc để mô phỏng đấu giá đa người dùng[cite: 5].

### Cách 2: Chạy bằng Maven (dành cho developer)

**Bước 1 — Build dự án (nếu chưa build):**
```bash
mvn clean package -DskipTests
```[cite: 5]

**Bước 2 — Khởi động Server:**
```bash
java -jar target/server.jar
```[cite: 6]

**Bước 3 — Khởi động Client:**
```bash
mvn javafx:run
```
Hoặc chạy trực tiếp file JAR vừa build:
```bash
java -jar target/client.jar
```[cite: 6]

### Thứ tự khởi động
> ⚠️ **Quan trọng:** Luôn khởi động **Server trước**, sau đó mới khởi động **Client**. Client sẽ kết nối tới Server qua TCP Socket[cite: 6].

---

## 6. Danh sách chức năng đã hoàn thành

### A. Thiết kế hướng đối tượng & Design Patterns (2.5đ)
| Tiêu chí | Trạng thái |
| :--- | :---: |
| Thiết kế lớp và cây kế thừa (`User`, `Item`, `Entity`) | ✅ |
| Áp dụng nguyên tắc OOP (Đóng gói, Kế thừa, Đa hình, Trừu tượng) | ✅ |
| Design Patterns (Factory, Observer, DAO) | ✅ |[cite: 6, 9]

### B. Chức năng chính (3.0đ)
| Tiêu chí | Trạng thái |
| :--- | :---: |
| Quản lý người dùng & sản phẩm | ✅ |
| Chức năng đấu giá | ✅ |
| Xử lý lỗi & ngoại lệ (`DuplicateUsernameException`, `ValidationException`, `ServiceOperationException`) | ✅ |[cite: 7, 9]

### C. Kỹ thuật quan trọng & Tích hợp (4.0đ)
| Tiêu chí | Trạng thái |
| :--- | :---: |
| Xử lý đấu giá đồng thời (`AuctionSession`, `BackgroundSyncService`) | ✅ |
| Realtime Update (`ServerNotifier`, `ClientSocket`) | ✅ |
| Kiến trúc Client–Server | ✅ |
| MVC (JavaFX + 11 tệp FXML) | ✅ |
| Maven + Coding Convention (`pom.xml`, `qodana.yaml`) | ✅ |
| Unit Test (JUnit 5 + Mockito — 23 test classes) | ✅ |
| CI/CD (GitHub Actions) | ✅ |[cite: 7, 9]

### D. Chức năng nâng cao (tối đa 1.5đ)
| Tiêu chí | Trạng thái |
| :--- | :---: |
| Auto-Bidding (`AutoBidManager`, `AutoBidDAOImpl`) | ✅ |
| Bid History Visualization (`PriceLineChart`, `BidHistoryService`) | ✅ |[cite: 7, 9]

### E. Tính năng bổ sung
| Tính năng | Lớp triển khai |
| :--- | :--- |
| Quản lý ví (nạp tiền, số dư khả dụng / tạm khóa) | `MainController` + `UserDAO` + `TransactionDAOImpl` |
| Đồng bộ & lưu trữ ảnh sản phẩm trên Server | `ImageSyncUtil` (`server_uploads/`) |
| Admin Dashboard & Kiểm duyệt sản phẩm | `AdminController` + `PheDuyetSanPhamController` + `DashboardStatsDTO` |
| Quản lý người dùng, sản phẩm & phiên đấu giá | `QuanLyNguoiDungController`, `QuanLySanPhamController`, `QuanLyPhienDauGiaController` |
| Hồ sơ cá nhân & Lịch sử giao dịch | `UserProfileDTO` + `UserBidHistoryDTO` + `TransactionService` |[cite: 8, 9]

---

## 7. Link báo cáo và video demo
* **Báo cáo:** [Link Báo cáo](https://drive.google.com/file/d/1MeLi0AMhs46yveLKTSJlIl9T7Mp9MRea/view?usp=drive_link)[cite: 8]
