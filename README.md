src/
├── main/
│   ├── java/
│   │   └── com/
│   │       └── auction/
│   │           ├── client/                   # [GÓI CLIENT - GIAO DIỆN & KẾT NỐI]
│   │           │   ├── controller/           # Lớp điều khiển sự kiện giao diện
│   │           │   ├── view/                 # Lớp phụ trợ hiển thị (Chart, Custom Component)
│   │           │   ├── network/              # Lớp kết nối Socket phía Client
│   │           │   └── ClientApp.java        # Class chứa hàm main() chạy ứng dụng Client
│   │           │
│   │           ├── server/                   # [GÓI SERVER - XỬ LÝ TRUNG TÂM & LƯU TRỮ]
│   │           │   ├── controller/           # Tiếp nhận và phân loại yêu cầu từ Client
│   │           │   ├── service/              # Logic đấu giá (Auto-Bidding, Anti-sniping, Concurrent)
│   │           │   ├── dao/                  # Lớp truy xuất/lưu trữ dữ liệu (Serialization/MySQL)
│   │           │   ├── network/              # Quản lý ServerSocket, đa luồng (ClientHandler)
│   │           │   └── ServerApp.java        # Class chứa hàm main() khởi chạy Server
│   │           │
│   │           └── common/                   # [GÓI DÙNG CHUNG - SHARED COMPONENTS]
│   │               ├── model/                # Các lớp đối tượng (User, Bidder, Item, Auction...)
│   │               ├── dto/                  # Đối tượng đóng gói dữ liệu truyền qua Socket
│   │               ├── pattern/              # Interfaces/Classes cho Observer, Factory...
│   │               ├── exception/            # Các ngoại lệ tự định nghĩa (InvalidBidException...)
│   │               ├── config/               # File hằng số cấu hình (Port, IP, Timeout...)
│   │               └── util/                 # Hàm tiện ích chung (Format thời gian, Validate...)
│   │
│   └── resources/                            # [TÀI NGUYÊN DỰ ÁN]
│       └── com/
│           └── auction/
│               └── view/                     # File giao diện FXML (login.fxml, main.fxml) & CSS
│
└── test/                                     # [THƯ MỤC KIỂM THỬ TỰ ĐỘNG]
    └── java/
        └── com/
            └── auction/                      # Các bài test JUnit kiểm tra logic và xử lý


👤 CHI TIẾT PHÂN CÔNG THEO THÀNH VIÊN

1. THÀNH VIÊN 1: Client GUI & UX Lead

Vai trò: Phụ trách Giao diện & Luồng trải nghiệm người dùng (UI/UX)

Nhánh Git: feature/ui-views

Thư mục làm việc chính:

src/main/resources/com/auction/view/

src/main/java/com/auction/client/view/

src/main/java/com/auction/client/controller/

📄 Các File cần tạo & viết code:

Giao diện FXML & Style (tại resources/.../view/):

login.fxml: Màn hình Đăng nhập / Đăng ký.

main.fxml: Màn hình Dashboard (Danh sách các phiên đấu giá).

auction_detail.fxml: Màn hình Chi tiết sản phẩm & Đấu giá Realtime.

seller_product.fxml: Màn hình Dành cho Seller (Tạo/Sửa/Xóa sản phẩm).

style.css: File CSS định dạng màu sắc, font chữ, layout.

JavaFX Controllers (tại client/controller/):

LoginController.java: Bắt sự kiện bấm nút đăng nhập, chuyển cảnh.

MainController.java: Quản lý danh sách danh mục và ô tìm kiếm sản phẩm.

AuctionDetailController.java: Bắt sự kiện đặt giá (Bid), hiển thị đếm ngược thời gian.

SellerProductController.java: Validate dữ liệu đầu vào khi Seller đăng sản phẩm.

Lớp hiển thị phụ trợ (tại client/view/):

PriceLineChart.java: Xây dựng biểu đồ đường biến động giá theo thời gian thực (Bid History Visualization).

2. THÀNH VIÊN 2: Core Business Logic & OOP Lead

Vai trò: Phụ trách Mô hình Đối tượng (OOP) & Logic Đấu Giá Trung Tâm

Nhánh Git: feature/core-models

Thư mục làm việc chính:

src/main/java/com/auction/common/model/

src/main/java/com/auction/common/pattern/

src/main/java/com/auction/server/service/

📄 Các File cần tạo & viết code:

Các Model OOP (tại common/model/):

Entity.java: Lớp cơ sở (Abstract Class).

User.java (Abstract), Bidder.java, Seller.java, Admin.java.

Item.java (Abstract), Electronics.java, Art.java, Vehicle.java.

Auction.java: Quản lý trạng thái phiên (OPEN, RUNNING, FINISHED, PAID, CANCELED).

BidTransaction.java / Bid.java: Lưu thông tin từng lượt đặt giá.

Design Pattern Chuyên biệt (tại common/pattern/):

ItemFactory.java: Triển khai Factory Method để khởi tạo nhanh các loại Item.

Logic Nghiệp vụ Server (tại server/service/):

AuctionManager.java: Quản lý toàn bộ các phiên đấu giá bằng Singleton Pattern.

BiddingService.java: Kiểm tra giá đấu hợp lệ, đồng bộ hóa đa luồng chống Race Condition / Lost Update bằng synchronized hoặc ReentrantLock.

AntiSnipingService.java: Thuật toán tự động gia hạn khi có người đặt giá ở những giây cuối.

AutoBiddingService.java: Thuật toán Đấu giá tự động (dùng PriorityQueue, so sánh maxBid và increment).

3. THÀNH VIÊN 3: Backend Network & Server Lead

Vai trò: Phụ trách Lập trình Mạng Socket, Server Đa luồng & Lưu trữ Dữ liệu

Nhánh Git: feature/socket-network

Thư mục làm việc chính:

src/main/java/com/auction/server/network/

src/main/java/com/auction/client/network/

src/main/java/com/auction/server/dao/

src/main/java/com/auction/common/dto/

Các file App chính tại root package Java.

📄 Các File cần tạo & viết code:

Gói truyền tải dữ liệu (DTO) (tại common/dto/):

RequestDTO.java, ResponseDTO.java, BidMessageDTO.java: Đóng gói dữ liệu gửi/nhận dạng JSON hoặc Serializable Object qua Socket.

Lập trình Mạng & Socket (tại server/network/ & client/network/):

AuctionServer.java: Khởi tạo ServerSocket, mở cổng và lắng nghe kết nối.

ClientHandler.java: Luồng xử lý độc lập cho từng Client kết nối đến.

ClientSocketHandler.java: Quản lý luồng gửi/nhận dữ liệu ở phía Client.

ServerObserver.java / Broadcaster.java: Triển khai Observer Pattern qua Socket để Broadcast giá mới tới toàn bộ các Client đang mở phòng.

Lớp dữ liệu DAO (tại server/dao/):

UserDAO.java, AuctionDAO.java: Lưu trữ và truy xuất dữ liệu thông qua Serialization (Đọc/Ghi file) hoặc Database MySQL.

File Khởi chạy:

ServerApp.java: Chứa hàm main() để khởi chạy Server.

ClientApp.java: Chứa hàm main() để khởi chạy Client UI.

4. THÀNH VIÊN 4: Testing, CI/CD & Project Quality Coordinator

Vai trò: Phụ trách Quản lý Chất lượng, Viết Test, Cấu hình Maven/CI-CD & Exception

Nhánh Git: feature/testing-cicd

Thư mục làm việc chính:

Thư mục gốc Dự án (/)

.github/workflows/

src/main/java/com/auction/common/exception/, config/, util/

src/test/java/com/auction/

📄 Các File cần tạo & viết code:

Cấu hình Hệ thống & CI/CD (tại Thư mục gốc & .github/workflows/):

pom.xml: Khai báo các thư viện phụ thuộc Maven (JavaFX, JUnit 5, Mockito, Checkstyle).

checkstyle.xml: Cấu hình bộ quy tắc ép cả nhóm tuân thủ Google Java Style Guide.

.github/workflows/ci.yml: File chạy GitHub Actions tự động kiểm thử mỗi khi tạo Pull Request.

README.md: Viết tài liệu hướng dẫn cài đặt, chạy ứng dụng và giải thích kiến trúc.

Cấu hình & Tiện ích chung (tại common/...):

InvalidBidException.java, AuctionClosedException.java, AuthenticationException.java: Các Custom Exceptions tại common/exception/.

AppConfig.java: Lưu địa chỉ IP, Port, hằng số cấu hình tại common/config/.

DateTimeUtil.java, ValidationUtil.java: Các hàm tiện ích dùng chung tại common/util/.

Unit Tests (JUnit 5) (tại src/test/java/com/auction/):

BiddingServiceTest.java: Test logic đặt giá hợp lệ, đa luồng đồng thời, bước giá.

AuctionManagerTest.java: Test logic chuyển trạng thái phiên đấu giá.

UserDAOTest.java, ItemFactoryTest.java: Test lưu trữ file/database và khởi tạo đối tượng.

📌 QUY TRÌNH PHỐI HỢP TRÊN GITHUB

Không commit trực tiếp lên nhánh main hoặc dev.

Mỗi thành viên checkout đúng nhánh tính năng (feature/...) được phân công.

Commit thường xuyên bằng tin nhắn rõ ràng (ví dụ: feat: add BiddingService logic, fix: resolve UI layout issue).

Tạo Pull Request (PR) về nhánh dev khi hoàn thành tính năng để Thành viên 4 và cả nhóm review trước khi merge.
