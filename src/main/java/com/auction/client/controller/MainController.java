package com.auction.client.controller;

import com.auction.client.controller.temp.Product;
import com.auction.client.controller.temp.ProductManager;
import com.auction.client.controller.temp.Transaction;
import com.auction.client.controller.temp.UserManager;
import com.auction.client.controller.temp.UserSession;
import com.auction.client.controller.temp.WalletManager;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ResourceBundle;

public class MainController implements Initializable {

    // ================= 1. KHUNG CHÍNH & MENU BÊN TRÁI =================
    @FXML private BorderPane mainLayout;
    @FXML private VBox contentArea;
    @FXML private Button accButton;

    @FXML private Button btnDanhSachDauGia;
    @FXML private Button btnDangSanPham;
    @FXML private Button btnLichSu;
    @FXML private Button btnNapTien;
    @FXML private Button btnQuanLyNguoiDung;
    @FXML private Button btnLogout;

    // 3 Label thống kê ở góc dưới bên trái sidebar
    @FXML private Label lblTongSanPham;
    @FXML private Label lblTongNguoiDung;
    @FXML private Label lblTongPhienDauGia;

    // Các khung con nằm bên trong StackPane
    @FXML private Pane paneDanhSachDauGia;
    @FXML private Pane paneLichSuDauGia;
    @FXML private Pane paneSoDu;
    @FXML private Pane paneQuanLyNguoiDung;
    @FXML private Pane paneXacNhanNapTien;

    // ================= 2. GIAO DIỆN DANH SÁCH ĐẤU GIÁ =================
    @FXML private ImageView imgBannerProduct;
    @FXML private Label lblBannerProductName;
    @FXML private Label lblBannerCurrentBid;

    @FXML private TableView<Product> tableLiveAuctions;
    @FXML private TableColumn<Product, String> colProductName;
    @FXML private TableColumn<Product, String> colCurrentPrice;
    @FXML private TableColumn<Product, String> colEndTime;
    @FXML private TableColumn<Product, String> colRemainingTime;
    @FXML private TableColumn<Product, String> colStatus;
    @FXML private TableColumn<Product, String> colAction;

    // ================= 3. GIAO DIỆN LỊCH SỬ ĐẤU GIÁ =================
    @FXML private TextField searchHistoryField;
    @FXML private Button btnRefreshHistory;
    @FXML private Label lblTongPhien;
    @FXML private Label lblDaThang;
    @FXML private Label lblDaThua;
    @FXML private Label lblTongTien;
    @FXML private TableView<Product> tableLichSu;
    @FXML private TableColumn<Product, String> colSanPham;
    @FXML private TableColumn<Product, String> colGiaBanDat;
    @FXML private TableColumn<Product, String> colGiaCuoi;
    @FXML private TableColumn<Product, String> colKetQua;
    @FXML private TableColumn<Product, String> colThoiGianKetThuc;
    @FXML private TableColumn<Product, String> colNguoiBan;

    // ================= 4. GIAO DIỆN VÍ & SỐ DƯ =================
    @FXML private Label lblSoDuKhaDung;
    @FXML private Label lblTongSoDu;
    @FXML private TextField txtSoTienNap;
    @FXML private TextField txtSoTienRut;
    @FXML private ListView<String> listLichSu;

    // ================= 5. GIAO DIỆN POPUP XÁC NHẬN QR NẠP TIỀN =================
    @FXML private Label lblTaiKhoan;
    @FXML private Label lblNoiDungCK;
    @FXML private Label lblSoTienChuyenKhoan;
    @FXML private Label lblSoTienNapQR;
    @FXML private Label lblNoiDungQR;

    // ================= 6. GIAO DIỆN QUẢN LÝ NGƯỜI DÙNG & ĐỔI MẬT KHẨU =================
    @FXML private Label lblTenChuTaiKhoan;
    @FXML private Label lblEmailDangKy;
    @FXML private Label lblVaiTroTaiKhoan;
    @FXML private Button btnHoiDoiMatKhau;
    @FXML private VBox boxFormDoiMatKhau;
    @FXML private PasswordField txtOldPassword;
    @FXML private PasswordField txtNewPassword;
    @FXML private PasswordField txtConfirmPassword;

    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private String currentUsername;
    private double amountToDeposit = 0;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        bindVisibilityToManaged(paneDanhSachDauGia);
        bindVisibilityToManaged(paneLichSuDauGia);
        bindVisibilityToManaged(paneSoDu);
        bindVisibilityToManaged(paneQuanLyNguoiDung);
        bindVisibilityToManaged(paneXacNhanNapTien);
        bindVisibilityToManaged(boxFormDoiMatKhau);

        String role = UserSession.getRole();
        currentUsername = UserSession.getUsername();

        if (role != null && currentUsername != null) {
            if (accButton != null) accButton.setText(role + " - " + currentUsername);
            UserManager.setCurrentUser(currentUsername);
        } else {
            currentUsername = "Guest";
            if (accButton != null) accButton.setText("Guest");
        }

        setupLiveAuctionsTable();
        setupHistoryTable();

        loadLiveData();
        loadHistoryData();
        updateWalletUI();
        updateSidebarStats();
        setupRolePermissions();

        openDanhSachDauGiaTab();
    }

    // ================= PHÂN QUYỀN BIDDER / SELLER =================

    private void setupRolePermissions() {
        if (isBidder()) {
            // Bidder chỉ mua/đấu giá: Ẩn nút Đăng sản phẩm
            hideSidebarButton(btnDangSanPham);
        } else if (isSeller()) {
            // Seller chỉ bán hàng: Ẩn Lịch sử đặt giá của người mua
            hideSidebarButton(btnLichSu);

            if (btnNapTien != null) {
                btnNapTien.setText("💰 Ví & Rút tiền");
            }
            if (txtSoTienNap != null) {
                txtSoTienNap.setDisable(true);
                txtSoTienNap.setPromptText("Chỉ dành cho Bidder");
            }
        }
    }

    private void hideSidebarButton(Button btn) {
        if (btn != null) {
            btn.setVisible(false);
            btn.setManaged(false);
        }
    }

    private boolean isBidder() {
        String role = UserSession.getRole();
        return role != null && "Bidder".equalsIgnoreCase(role.trim());
    }

    private boolean isSeller() {
        String role = UserSession.getRole();
        return role != null && "Seller".equalsIgnoreCase(role.trim());
    }

    /**
     * Cập nhật 3 chỉ số ở góc dưới bên trái menu người dùng:
     * 1. Sản phẩm: Tổng số sản phẩm đã tạo
     * 2. Người dùng: Số tài khoản đã tạo ngoài admin
     * 3. Phiên đấu giá: Số sản phẩm vẫn còn hạn
     */
    public void updateSidebarStats() {
        ObservableList<Product> allProducts = ProductManager.getInstance().getAllProducts();
        int totalProducts = (allProducts != null) ? allProducts.size() : 0;

        LocalDateTime now = LocalDateTime.now();
        long activeAuctions = 0;
        if (allProducts != null) {
            activeAuctions = allProducts.stream()
                    .filter(p -> p.getEndDateTime() == null || p.getEndDateTime().isAfter(now))
                    .count();
        }

        long totalUsers = 0;
        if (UserManager.getAllUsers() != null) {
            totalUsers = UserManager.getAllUsers().keySet().stream()
                    .filter(u -> u != null && !"admin".equalsIgnoreCase(String.valueOf(u).trim()))
                    .count();
        }

        if (lblTongSanPham != null) {
            lblTongSanPham.setText("📦 Sản phẩm : " + totalProducts);
        }
        if (lblTongNguoiDung != null) {
            lblTongNguoiDung.setText("👥 Người dùng : " + totalUsers);
        }
        if (lblTongPhienDauGia != null) {
            lblTongPhienDauGia.setText("⚒  Phiên đấu giá : " + activeAuctions);
        }
    }

    private void bindVisibilityToManaged(Pane pane) {
        if (pane != null) {
            pane.managedProperty().bind(pane.visibleProperty());
        }
    }

    private void switchCenterPane(Pane activePane) {
        if (paneDanhSachDauGia != null) paneDanhSachDauGia.setVisible(activePane == paneDanhSachDauGia);
        if (paneLichSuDauGia != null) paneLichSuDauGia.setVisible(activePane == paneLichSuDauGia);
        if (paneSoDu != null) paneSoDu.setVisible(activePane == paneSoDu);
        if (paneQuanLyNguoiDung != null) paneQuanLyNguoiDung.setVisible(activePane == paneQuanLyNguoiDung);
        if (paneXacNhanNapTien != null) paneXacNhanNapTien.setVisible(false);
    }

    // ================= ĐIỀU HƯỚNG MENU =================

    @FXML
    public void showDanhSachDauGia(ActionEvent event) {
        openDanhSachDauGiaTab();
    }

    private void openDanhSachDauGiaTab() {
        setActiveButton(btnDanhSachDauGia);
        loadLiveData();
        updateSidebarStats();
        switchCenterPane(paneDanhSachDauGia);
    }

    @FXML
    public void handleDangSanPham(ActionEvent event) {
        if (!isSeller()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Chức năng đăng sản phẩm chỉ dành cho tài khoản Seller!");
            return;
        }
        switchScene(event, "/com/auction/view/seller_product.fxml", "AuctionUET - Quản lý sản phẩm bán");
    }

    @FXML
    public void showLichSu(ActionEvent event) {
        setActiveButton(btnLichSu);
        loadHistoryData();
        updateSidebarStats();
        switchCenterPane(paneLichSuDauGia);
    }

    @FXML
    public void showNapTien(ActionEvent event) {
        setActiveButton(btnNapTien);
        updateWalletUI();
        updateSidebarStats();
        switchCenterPane(paneSoDu);
    }

    @FXML
    public void showQuanLyNguoiDung(ActionEvent event) {
        setActiveButton(btnQuanLyNguoiDung);
        updateSidebarStats();

        if (lblTenChuTaiKhoan != null) {
            lblTenChuTaiKhoan.setText(currentUsername != null ? currentUsername : "Guest");
        }
        if (lblEmailDangKy != null) {
            lblEmailDangKy.setText(UserManager.getEmail(currentUsername));
        }
        if (lblVaiTroTaiKhoan != null) {
            String role = UserSession.getRole();
            lblVaiTroTaiKhoan.setText(role != null ? role : "Bidder");
        }

        resetPasswordForm();
        switchCenterPane(paneQuanLyNguoiDung);
    }

    @FXML
    public void handleLogOut(ActionEvent event) {
        UserSession.clearSession();
        UserManager.setCurrentUser(null);

        try {
            URL url = getClass().getResource("/com/auction/view/login.fxml");
            Parent root = FXMLLoader.load(url);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();

            stage.setMaximized(false);
            stage.setResizable(true);
            stage.setScene(new Scene(root, 900, 600));
            stage.setWidth(900);
            stage.setHeight(600);
            stage.setTitle("AuctionUET - Đăng nhập");
            stage.centerOnScreen();
            stage.setResizable(false);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void setActiveButton(Button selectedButton) {
        String defaultStyle = "-fx-background-color: #172033; -fx-text-fill: #cbd5e1; -fx-cursor: hand;";
        String activeStyle  = "-fx-background-color: #38bdf8; -fx-text-fill: #0f172a; -fx-cursor: hand; -fx-font-weight: bold;";

        if (btnDanhSachDauGia != null) btnDanhSachDauGia.setStyle(defaultStyle);
        if (btnDangSanPham != null) btnDangSanPham.setStyle(defaultStyle);
        if (btnLichSu != null) btnLichSu.setStyle(defaultStyle);
        if (btnNapTien != null) btnNapTien.setStyle(defaultStyle);
        if (btnQuanLyNguoiDung != null) btnQuanLyNguoiDung.setStyle(defaultStyle);

        if (selectedButton != null) {
            selectedButton.setStyle(activeStyle);
        }
    }

    // ================= LOGIC QUẢN LÝ NGƯỜI DÙNG & ĐỔI MẬT KHẨU =================

    @FXML
    public void handleHienFormDoiMatKhau(ActionEvent event) {
        if (boxFormDoiMatKhau != null) {
            boolean willShow = !boxFormDoiMatKhau.isVisible();
            boxFormDoiMatKhau.setVisible(willShow);
            if (!willShow) {
                resetPasswordForm();
            }
        }
    }

    @FXML
    public void handleHuyDoiMatKhau(ActionEvent event) {
        resetPasswordForm();
    }

    @FXML
    public void handleDoiMatKhau(ActionEvent event) {
        String oldPass = txtOldPassword != null ? txtOldPassword.getText() : "";
        String newPass = txtNewPassword != null ? txtNewPassword.getText() : "";
        String confirmPass = txtConfirmPassword != null ? txtConfirmPassword.getText() : "";

        if (oldPass.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Thiếu thông tin", "Vui lòng nhập đầy đủ mật khẩu hiện tại và mật khẩu mới!");
            return;
        }

        if (newPass.length() < 4) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu yếu", "Mật khẩu mới phải có ít nhất 4 ký tự!");
            return;
        }

        if (!newPass.equals(confirmPass)) {
            showAlert(Alert.AlertType.WARNING, "Không khớp", "Xác nhận mật khẩu mới chưa trùng khớp!");
            return;
        }

        if (oldPass.equals(newPass)) {
            showAlert(Alert.AlertType.WARNING, "Trùng mật khẩu", "Mật khẩu mới phải khác mật khẩu hiện tại!");
            return;
        }

        boolean success = UserManager.changePassword(currentUsername, oldPass, newPass);
        if (success) {
            showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đổi mật khẩu thành công! Vui lòng dùng mật khẩu mới cho lần đăng nhập sau.");
            resetPasswordForm();
        } else {
            showAlert(Alert.AlertType.ERROR, "Thất bại", "Mật khẩu hiện tại không chính xác!");
        }
    }

    private void resetPasswordForm() {
        if (txtOldPassword != null) txtOldPassword.clear();
        if (txtNewPassword != null) txtNewPassword.clear();
        if (txtConfirmPassword != null) txtConfirmPassword.clear();
        if (boxFormDoiMatKhau != null) boxFormDoiMatKhau.setVisible(false);
    }

    // ================= LOGIC DANH SÁCH ĐẤU GIÁ =================

    private void setupLiveAuctionsTable() {
        if (tableLiveAuctions == null) return;

        colProductName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getName()));
        colCurrentPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getCurrentPrice()) + " VNĐ"));
        colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getFormattedEndTime()));
        colStatus.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getStatus()));

        colRemainingTime.setCellValueFactory(cell -> {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime end = cell.getValue().getEndDateTime();
            if (end == null || now.isAfter(end)) return new SimpleStringProperty("Hết giờ");

            Duration d = Duration.between(now, end);
            return new SimpleStringProperty(String.format("%02dh %02dm", d.toHours(), d.toMinutesPart()));
        });

        if (colAction != null) {
            colAction.setCellFactory(param -> new TableCell<>() {
                private final Button btn = new Button();
                {
                    btn.setOnAction(event -> {
                        Product product = getTableView().getItems().get(getIndex());
                        getTableView().getSelectionModel().select(product);
                        handleOpenPlaceBid(event);
                    });
                }

                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || getIndex() >= getTableView().getItems().size()) {
                        setGraphic(null);
                        return;
                    }

                    Product product = getTableView().getItems().get(getIndex());
                    boolean isOwnProduct = currentUsername != null
                            && currentUsername.equalsIgnoreCase(product.getOwnerUsername());

                    if (isSeller() || isOwnProduct) {
                        btn.setText("Xem phiên");
                        btn.setStyle("-fx-background-color: #64748b; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");
                    } else {
                        btn.setText("Đặt giá →");
                        btn.setStyle("-fx-background-color: #3b82f6; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");
                    }
                    setGraphic(btn);
                }
            });
        }

        tableLiveAuctions.getSelectionModel().selectedItemProperty().addListener((obs, oldProduct, newProduct) -> {
            if (newProduct != null) updateBanner(newProduct);
        });
    }

    @FXML
    public void handleRefresh(ActionEvent event) {
        loadLiveData();
        updateSidebarStats();
    }

    private void loadLiveData() {
        if (tableLiveAuctions == null) return;

        ObservableList<Product> liveList = ProductManager.getInstance().getLiveProducts();
        tableLiveAuctions.setItems(liveList);
        tableLiveAuctions.refresh();

        if (!liveList.isEmpty()) {
            tableLiveAuctions.getSelectionModel().selectFirst();
            updateBanner(liveList.get(0));
        } else {
            if (lblBannerProductName != null) lblBannerProductName.setText("Chưa có sản phẩm");
            if (lblBannerCurrentBid != null) lblBannerCurrentBid.setText("--");
            if (imgBannerProduct != null) imgBannerProduct.setImage(null);
        }
    }

    private void updateBanner(Product product) {
        if (lblBannerProductName != null) lblBannerProductName.setText(product.getName());
        if (lblBannerCurrentBid != null) lblBannerCurrentBid.setText(formatter.format(product.getCurrentPrice()) + " VNĐ");

        String imagePath = product.getImagePath();
        if (imgBannerProduct != null) {
            if (imagePath != null && !imagePath.isEmpty()) {
                try {
                    imgBannerProduct.setImage(new Image(imagePath));
                } catch (Exception e) {
                    imgBannerProduct.setImage(null);
                }
            } else {
                imgBannerProduct.setImage(null);
            }
        }
    }

    @FXML
    public void handleOpenPlaceBid(ActionEvent event) {
        Product selectedProduct = tableLiveAuctions != null ? tableLiveAuctions.getSelectionModel().getSelectedItem() : null;
        if (selectedProduct == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng để xem/đặt giá!");
            return;
        }
        try {
            URL url = getClass().getResource("/com/auction/view/auction_detail.fxml");
            if (url == null) {
                showAlert(Alert.AlertType.ERROR, "Lỗi", "Không tìm thấy giao diện: /com/auction/view/auction_detail.fxml");
                return;
            }
            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            AuctionDetailController controller = loader.getController();
            if (controller != null) {
                controller.setProduct(selectedProduct);
            }

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setResizable(true);
            stage.setTitle("AuctionUET - Chi tiết & Phòng đấu giá");
            stage.getScene().setRoot(root);
            stage.setMaximized(true);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi chuyển cảnh", "Không thể nạp màn hình chi tiết đấu giá!");
        }
    }

    // ================= LOGIC LỊCH SỬ ĐẤU GIÁ =================

    private void setupHistoryTable() {
        if (tableLichSu == null) return;

        if (colSanPham != null) {
            colSanPham.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        }
        if (colGiaBanDat != null) {
            colGiaBanDat.setCellValueFactory(c -> new SimpleStringProperty(formatter.format(c.getValue().getUserBidAmount(currentUsername)) + " VNĐ"));
        }
        if (colGiaCuoi != null) {
            colGiaCuoi.setCellValueFactory(c -> new SimpleStringProperty(formatter.format(c.getValue().getCurrentPrice()) + " VNĐ"));
        }
        if (colKetQua != null) {
            colKetQua.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getResultForUser(currentUsername)));
        }
        if (colThoiGianKetThuc != null) {
            colThoiGianKetThuc.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFormattedEndTime()));
        }
        if (colNguoiBan != null) {
            colNguoiBan.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOwnerUsername()));
        }

        if (searchHistoryField != null) {
            searchHistoryField.textProperty().addListener((obs, oldVal, newVal) -> loadHistoryData());
        }
    }

    @FXML
    public void handleRefreshHistory(ActionEvent event) {
        loadHistoryData();
    }

    private void loadHistoryData() {
        if (tableLichSu == null) return;

        String keyword = (searchHistoryField != null && searchHistoryField.getText() != null)
                ? searchHistoryField.getText().trim().toLowerCase() : "";

        ObservableList<Product> filtered = FXCollections.observableArrayList();
        int totalSessions = 0;
        int wonCount = 0;
        int lostCount = 0;
        double totalBidAmount = 0;

        for (Product p : ProductManager.getInstance().getAllProducts()) {
            if (p.hasUserBid(currentUsername)) {
                totalSessions++;
                totalBidAmount += p.getUserBidAmount(currentUsername);

                String result = p.getResultForUser(currentUsername);
                if ("Đã thắng".equals(result)) {
                    wonCount++;
                } else if ("Đã thua".equals(result)) {
                    lostCount++;
                }

                if (keyword.isEmpty() || p.getName().toLowerCase().contains(keyword)) {
                    filtered.add(p);
                }
            }
        }

        tableLichSu.setItems(filtered);
        tableLichSu.refresh();

        if (lblTongPhien != null) lblTongPhien.setText(String.valueOf(totalSessions));
        if (lblDaThang != null) lblDaThang.setText(String.valueOf(wonCount));
        if (lblDaThua != null) lblDaThua.setText(String.valueOf(lostCount));
        if (lblTongTien != null) lblTongTien.setText(formatter.format(totalBidAmount) + " VNĐ");
    }

    // ================= LOGIC VÍ TIỀN & POPUP QR NẠP/RÚT =================

    @FXML
    public void handleNapTien(ActionEvent event) {
        if (isSeller()) {
            showAlert(Alert.AlertType.WARNING, "Thông báo", "Tài khoản Seller chỉ nhận doanh thu bán hàng và rút tiền!");
            return;
        }

        String input = txtSoTienNap != null ? txtSoTienNap.getText().trim() : "";
        double amount = parseAmount(input);

        if (amount <= 0) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng nhập số tiền nạp hợp lệ trước khi bấm Nạp tiền!");
            return;
        }

        this.amountToDeposit = amount;
        String formattedAmount = formatter.format(amount);

        if (lblTaiKhoan != null) lblTaiKhoan.setText(currentUsername);
        if (lblNoiDungCK != null) lblNoiDungCK.setText(currentUsername + " chuyen khoan");
        if (lblSoTienChuyenKhoan != null) lblSoTienChuyenKhoan.setText(formattedAmount + " VNĐ");
        if (lblSoTienNapQR != null) lblSoTienNapQR.setText("Số tiền nạp : " + formattedAmount + " VND");
        if (lblNoiDungQR != null) lblNoiDungQR.setText("NOI DUNG CHUYEN KHOAN : " + currentUsername + " chuyen khoan");

        if (paneXacNhanNapTien != null) {
            paneXacNhanNapTien.setVisible(true);
            paneXacNhanNapTien.toFront();
        }
    }

    @FXML
    public void handleXacNhanChuyenKhoan(ActionEvent event) {
        if (amountToDeposit <= 0) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Số tiền nạp không hợp lệ!");
            return;
        }

        boolean success = WalletManager.getInstance().deposit(currentUsername, amountToDeposit);
        if (success) {
            showAlert(Alert.AlertType.INFORMATION, "Thành công",
                    "Nạp thành công " + formatter.format(amountToDeposit) + " VNĐ vào tài khoản " + currentUsername + "!");
            if (txtSoTienNap != null) txtSoTienNap.clear();
            amountToDeposit = 0;
            updateWalletUI();
            if (paneXacNhanNapTien != null) paneXacNhanNapTien.setVisible(false);
        } else {
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể thực hiện nạp tiền!");
        }
    }

    @FXML
    public void handleQuayVe(ActionEvent event) {
        if (paneXacNhanNapTien != null) paneXacNhanNapTien.setVisible(false);
    }

    @FXML
    public void handleRutTien(ActionEvent event) {
        String input = txtSoTienRut != null ? txtSoTienRut.getText().trim() : "";
        double amount = parseAmount(input);

        if (amount <= 0) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng nhập số tiền rút hợp lệ!");
            return;
        }

        boolean success = WalletManager.getInstance().withdraw(currentUsername, amount);
        if (!success) {
            showAlert(Alert.AlertType.ERROR, "Thất bại", "Số dư không đủ để thực hiện rút tiền!");
            return;
        }

        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Rút thành công " + formatter.format(amount) + " VNĐ!");
        if (txtSoTienRut != null) txtSoTienRut.clear();
        updateWalletUI();
    }

    public void updateWalletUI() {
        double balance = WalletManager.getInstance().getBalance(currentUsername);
        String formattedBalance = formatter.format(balance);

        if (lblSoDuKhaDung != null) lblSoDuKhaDung.setText(formattedBalance);
        if (lblTongSoDu != null) lblTongSoDu.setText(formattedBalance);

        if (listLichSu != null) {
            listLichSu.getItems().clear();
            ObservableList<Transaction> rawTransactions = WalletManager.getInstance().getTransactionsByUser(currentUsername);
            for (Transaction t : rawTransactions) {
                String prefix = "Nạp tiền".equals(t.getType()) ? "[+] NẠP" : "[-] RÚT";
                String item = String.format("%s  |  %-8s  |  %15s VNĐ  |  %s",
                        t.getFormattedDateTime(), prefix, formatter.format(t.getAmount()), t.getUsername());
                listLichSu.getItems().add(item);
            }
        }
    }

    // ================= HÀM HỖ TRỢ CHUNG =================

    private void switchScene(ActionEvent event, String fxmlPath, String title) {
        try {
            URL url = getClass().getResource(fxmlPath);
            if (url == null) {
                showAlert(Alert.AlertType.ERROR, "Lỗi", "Không tìm thấy giao diện: " + fxmlPath);
                return;
            }
            Parent root = FXMLLoader.load(url);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setResizable(true);
            stage.setTitle(title);
            stage.getScene().setRoot(root);
            stage.setMaximized(true);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi chuyển màn hình", "Không thể mở " + fxmlPath);
        }
    }

    private double parseAmount(String text) {
        if (text == null || text.isEmpty()) return 0;
        try {
            return Double.parseDouble(text.replaceAll(",", "").replaceAll("\\.", "").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}