# Hệ Thống Đấu Giá Trực Tuyến (Online Auction App)

**Môn học:** Lập trình nâng cao — ĐH Công nghệ (UET), ĐHQGHN  
**Nhóm 12:** Nguyễn Thị Ngọc Anh · Ngô Duy Lâm · Đặng Thành Long · Hoàng Vũ Đạt

---

## 1. Mô tả bài toán & phạm vi

Hệ thống đấu giá trực tuyến theo kiến trúc **Client–Server**, cho phép nhiều người dùng đồng thời tham gia đấu giá sản phẩm theo thời gian thực qua kết nối TCP Socket.

**Phạm vi bao gồm:**
* Quản lý người dùng (`Bidder` / `Seller` / `Admin`) với phân quyền rõ ràng
* CRUD sản phẩm đấu giá, kiểm duyệt sản phẩm và lưu trữ hình ảnh đồng bộ qua Server (`server_uploads/`)
* Phiên đấu giá thời gian thực với cập nhật giá tức thời (Observer + Socket Push)
* Đấu giá tự động (Auto-Bidding) xử lý cạnh tranh giá theo thời gian thực
* Gia hạn phiên đấu giá tự động (Anti-Sniping) khi có lượt đặt giá sát giờ kết thúc
* Biểu đồ lịch sử giá realtime (`PriceLineChart`)
* Quản lý ví điện tử (nạp tiền, quản lý số dư khả dụng / tạm khóa khi đặt giá)
* Giao diện quản trị (Admin Dashboard), quản lý phiên đấu giá, lịch sử giao dịch và hồ sơ cá nhân

---

## 2. Công nghệ & yêu cầu cài đặt

| Thành phần | Công nghệ | Phiên bản |
| :--- | :--- | :--- |
| Ngôn ngữ | Java | JDK 21+ |
| Build Tool | Maven | 3.9+ |
| Client GUI | JavaFX + FXML | 21 |
| Server Database | MySQL (XAMPP / Local MySQL) | 8.x |
| Serialization | Gson | 2.10.1 |
| Image Storage | Local Server Storage (`server_uploads/`) | — |
| Logging | SLF4J + Logback | 2.0.9 / 1.4.14 |
| Unit Test | JUnit 5 + Mockito | 5.10.2 / 5.11.0 |
| CI/CD | GitHub Actions | — |
| Code Quality | Qodana | — |

### Yêu cầu cài đặt
1. **JDK 21 trở lên** — [Download](https://www.oracle.com/java/technologies/downloads/)
2. **Maven 3.9+** — [Download](https://maven.apache.org/download.cgi) (hoặc sử dụng Maven Wrapper `./mvnw` có sẵn trong dự án)
3. **MySQL Server (XAMPP / MySQL Workbench)** — Khởi tạo database cục bộ và cấu hình thông số kết nối trong `DatabaseConnection.java`
4. **Clone repo và cài dependencies:**
   ```bash
   git clone [https://github.com/Duy-Lam07/Online_Auction_App.git](https://github.com/Duy-Lam07/Online_Auction_App.git)
   cd Online_Auction_App
   mvn clean install
   ```

---

## 3. Cấu trúc thư mục & Các module chính

Dự án được tổ chức theo kiến trúc **Client–Server** đa tầng với cấu trúc thư mục rút gọn như sau:

```text
Online_Auction_App/
├── src/main/java/com/auction/
│   ├── client/             # Client Module (Giao diện JavaFX, Controllers, Microservices)
│   ├── server/             # Server Module (Engine, Runtime, DAO, Database, Network)
│   ├── common/             # Domain Models, DTOs, Utilities & Design Patterns
│   └── models/             # Base Entity Models
├── src/main/resources/     # Resources (12 tệp giao diện FXML, CSS, hình ảnh)
├── src/test/               # Unit Tests (JUnit 5 & Mockito)
└── server_uploads/         # Thư mục lưu trữ hình ảnh sản phẩm trên Server
```

### Chi tiết các Module chính:

1. **Client Module (`client/`):**
   * **Giao diện & Điều khiển (`controller/`):** Gồm các Controller quản lý luồng hiển thị và tương tác của các màn hình FXML (`LoginController`, `MainController`, `HomeController`, `AuctionDetailController`, `SellerProductController`, `AdminController`, `PheDuyetSanPhamController`, `QuanLyNguoiDungController`, `QuanLyPhienDauGiaController`, `QuanLySanPhamController`...).
   * **Lớp dịch vụ (`microservice/`):** Đóng gói các hàm gọi API sang Server như `AuthService`, `UserService`, `AuctionBidService`, `BidHistoryService`, `TransactionService`, `AdminService`.
   * **Quản lý phiên & Giao diện phụ trợ (`session/`, `view/`):** Lưu trạng thái đăng nhập (`UserSession`) và vẽ biểu đồ biến động giá (`PriceLineChart`).

2. **Server Module (`server/`):**
   * **Realtime Engine (`engine/`):** Quản lý trạng thái phiên đấu giá thời gian thực (`AuctionSession`), xử lý kết nối từng client (`ClientHandler`) và bộ tự động đấu giá (`AutoBidManager`).
   * **Tầng Runtime (`runtime/`):** Phân phối request (`ApiRequestDispatcher`), xử lý command đấu giá socket (`AuctionCommandHandler`), quản lý danh sách phiên (`AuctionSessionRegistry`), thông báo đẩy (`ServerNotifier`) và chạy dịch vụ đồng bộ ngầm định kỳ xuống Database (`BackgroundSyncService`).
   * **Database Access (`dao/` & `database/`):** Quản lý kết nối MySQL (`DatabaseConnection`) và thực hiện các câu lệnh SQL thông qua các lớp DAO (`UserDAO`, `ItemDAO`, `AuctionDAOImpl`, `AutoBidDAOImpl`, `TransactionDAOImpl`...).
   * **Network Layer (`server/network/`):** Quản lý TCP Socket kết nối lâu dài và cơ chế Request–Response qua các đối tượng `ApiClient`, `ClientSocket`, `ApiRequest`, `ApiResponse`.

3. **Common & Domain Models (`common/`):**
   * **Cây kế thừa đối tượng người dùng (`common/model/users/`):** `User` (abstract) $\rightarrow$ `Bidder`, `Seller`, `Admin`.
   * **Cây kế thừa & Factory sản phẩm (`common/model/items/`):** `Item` $\rightarrow$ `Art`, `Electronics`, `Vehicle` cùng `ItemFactory` (Factory Pattern).
   * **Thực thể đấu giá (`common/model/auctions/`):** `Auction` (Phiên đấu giá), `AuctionStatus`, `BidTransaction` (Lịch sử lượt đặt giá).
   * **Đối tượng truyền dữ liệu (`common/dto/`):** `AuctionSummary`, `BidHistoryPoint`, `DashboardStatsDTO`, `ProductAuctionInfo`, `Transaction`, `UserDTO`, `UserProfileDTO`.

---

## 4. Vị trí file `.jar`

Sau khi build bằng Maven (`mvn clean package`), dự án tạo ra 2 file **fat JAR** (đã đóng gói toàn bộ dependencies):

```text
Online_Auction_App/
├── server.jar              <- JAR Server (có sẵn tại thư mục gốc)
├── client.jar              <- JAR Client (có sẵn tại thư mục gốc)
└── target/
    ├── server.jar          <- Được tạo sau khi chạy mvn package
    └── client.jar          <- Được tạo sau khi chạy mvn package
```

| File | Main Class | Mô tả |
| :--- | :--- | :--- |
| `server.jar` | `com.auction.server.ServerApp` | Khởi chạy Server TCP Socket lắng nghe kết nối từ Client |
| `client.jar` | `com.auction.client.Launcher` | Khởi chạy Client JavaFX (giao diện đồ họa người dùng) |

> **Lưu ý:** Hai file `.jar` đã được đóng gói sẵn tại **thư mục gốc** của dự án, có thể chạy trực tiếp mà không cần build lại.

---

## 5. Hướng dẫn chạy Server / Client

### Yêu cầu trước khi chạy
* **JDK 21** trở lên đã được cài đặt và cấu hình biến môi trường `JAVA_HOME`
* **MySQL Server** (qua XAMPP hoặc MySQL Workbench) đã khởi động và có sẵn cơ sở dữ liệu của hệ thống

### Cách 1: Chạy bằng file `.jar` (khuyên dùng)

**Bước 1 — Khởi động Server:**
```bash
java -jar server.jar
```
Khi thấy dòng log thông báo Server khởi động thành công trên terminal nghĩa là Server đã sẵn sàng nhận kết nối.

**Bước 2 — Khởi động Client:**  
Mở một terminal **mới** (giữ nguyên terminal Server đang chạy), sau đó chạy:
```bash
java -jar client.jar
```
Giao diện đăng nhập JavaFX sẽ hiện ra. Có thể mở **nhiều Client** cùng lúc để mô phỏng đấu giá đa người dùng.

### Cách 2: Chạy bằng Maven (dành cho developer)

**Bước 1 — Build dự án (nếu chưa build):**
```bash
mvn clean package -DskipTests
```

**Bước 2 — Khởi động Server:**
```bash
java -jar target/server.jar
```

**Bước 3 — Khởi động Client:**
```bash
mvn javafx:run
```
Hoặc chạy trực tiếp file JAR vừa build:
```bash
java -jar target/client.jar
```

### Thứ tự khởi động
> ⚠️ **Quan trọng:** Luôn khởi động **Server trước**, sau đó mới khởi động **Client**. Client sẽ kết nối tới Server qua TCP Socket.

---

## 6. Danh sách chức năng đã hoàn thành

### A. Thiết kế hướng đối tượng & Design Patterns (2.5đ)
| Tiêu chí | Trạng thái |
| :--- | :---: |
| Thiết kế lớp và cây kế thừa (`User`, `Item`) | ✅ |
| Áp dụng nguyên tắc OOP (Đóng gói, Kế thừa, Đa hình, Trừu tượng) | ✅ |
| Design Patterns (Singleton, Factory, Observer, DAO) | ✅ |

### B. Chức năng chính (3.0đ)
| Tiêu chí | Trạng thái |
| :--- | :---: |
| Quản lý người dùng & sản phẩm | ✅ |
| Chức năng đấu giá | ✅ |
| Xử lý lỗi & ngoại lệ (`DuplicateUsernameException`, `ValidationException`...) | ✅ |

### C. Kỹ thuật quan trọng & Tích hợp (4.0đ)
| Tiêu chí | Trạng thái |
| :--- | :---: |
| Xử lý đấu giá đồng thời (Synchronization / Thread-safe) | ✅ |
| Realtime Update (Observer / TCP Socket Push) | ✅ |
| Kiến trúc Client–Server | ✅ |
| MVC (JavaFX + FXML) | ✅ |
| Maven + Coding Convention | ✅ |
| Unit Test (JUnit 5 + Mockito) | ✅ |
| CI/CD (GitHub Actions) & Qodana | ✅ |

### D. Chức năng nâng cao (tối đa 1.5đ)
| Tiêu chí | Trạng thái |
| :--- | :---: |
| Auto-Bidding (`AutoBidManager`) | ✅ |
| Gia hạn phiên đấu giá (Anti-Sniping) | ✅ |
| Bid History Visualization (`PriceLineChart`) | ✅ |

### E. Tính năng bổ sung
| Tính năng | Lớp triển khai |
| :--- | :--- |
| Quản lý ví (nạp tiền, số dư khả dụng / tạm khóa) | `MainController` + `UserDAO` |
| Đồng bộ & lưu trữ ảnh sản phẩm trên Server | `ImageSyncUtil` (`server_uploads/`) |
| Admin Dashboard & Kiểm duyệt | `AdminController` + `PheDuyetSanPhamController` + `DashboardStatsDTO` |
| Quản lý người dùng, sản phẩm & phiên đấu giá | `QuanLyNguoiDungController`, `QuanLySanPhamController`, `QuanLyPhienDauGiaController` |
| Hồ sơ cá nhân & Lịch sử giao dịch | `UserProfileDTO` + `TransactionService` |

---

## 7. Link báo cáo và video demo
* **Báo cáo:** [Link Báo cáo](https://drive.google.com/file/d/1MeLi0AMhs46yveLKTSJlIl9T7Mp9MRea/view?usp=drive_link)
