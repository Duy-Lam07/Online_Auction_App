package com.auction.client.controller;

import com.auction.client.microservice.ServiceOperationException;
import com.auction.client.session.UserSession;
import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.UserProfileDTO;
import com.auction.common.model.users.User;
import com.auction.common.util.ImageSyncUtil;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.auction.server.network.ClientSocket;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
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
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URL;
import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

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

    @FXML private TableView<AuctionSummary> tableLiveAuctions;
    @FXML private TableColumn<AuctionSummary, String> colProductName;
    @FXML private TableColumn<AuctionSummary, String> colCurrentPrice;
    @FXML private TableColumn<AuctionSummary, String> colEndTime;
    @FXML private TableColumn<AuctionSummary, String> colRemainingTime;
    @FXML private TableColumn<AuctionSummary, String> colStatus;
    @FXML private TableColumn<AuctionSummary, String> colAction;

    // ================= 3. GIAO DIỆN LỊCH SỬ ĐẤU GIÁ =================
    @FXML private TextField searchHistoryField;
    @FXML private Button btnRefreshHistory;
    @FXML private Label lblTongPhien;
    @FXML private Label lblDaThang;
    @FXML private Label lblDaThua;
    @FXML private Label lblTongTien;
    @FXML private TableView<UserBidHistoryRow> tableLichSu;
    @FXML private TableColumn<UserBidHistoryRow, String> colSanPham;
    @FXML private TableColumn<UserBidHistoryRow, String> colGiaBanDat;
    @FXML private TableColumn<UserBidHistoryRow, String> colGiaCuoi;
    @FXML private TableColumn<UserBidHistoryRow, String> colKetQua;
    @FXML private TableColumn<UserBidHistoryRow, String> colThoiGianKetThuc;
    @FXML private TableColumn<UserBidHistoryRow, String> colNguoiBan;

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
    @FXML private Button btnHoiCapNhatEmail;
    @FXML private VBox boxFormCapNhatEmail;
    @FXML private TextField txtNewEmail;
    @FXML private Button btnLuuEmail;
    @FXML private Button btnHoiDoiMatKhau;
    @FXML private VBox boxFormDoiMatKhau;
    @FXML private PasswordField txtOldPassword;
    @FXML private PasswordField txtNewPassword;
    @FXML private PasswordField txtConfirmPassword;

    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final Gson gson = new Gson();
    private String currentUsername;
    private String cachedDisplayName = "";
    private String cachedEmail = "";
    private UserProfileDTO cachedProfile;
    private double amountToDeposit = 0;

    private final List<AuctionSummary> allAuctionsCache = new CopyOnWriteArrayList<>();
    private final List<UserBidHistoryRow> allHistoryCache = new ArrayList<>();
    private final Set<Integer> shownAuctionResultDialogs = ConcurrentHashMap.newKeySet();
    private Consumer<String> notificationListener;
    private Timeline tableRefreshTimer;
    private final AtomicBoolean isWithdrawing = new AtomicBoolean(false);
    private final AtomicBoolean isDepositing = new AtomicBoolean(false);
    private final AtomicBoolean isUpdatingEmail = new AtomicBoolean(false);

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        if (mainLayout != null) {
            mainLayout.getProperties().put("controller", this);
        }

        bindVisibilityToManaged(paneDanhSachDauGia);
        bindVisibilityToManaged(paneLichSuDauGia);
        bindVisibilityToManaged(paneSoDu);
        bindVisibilityToManaged(paneQuanLyNguoiDung);
        bindVisibilityToManaged(paneXacNhanNapTien);
        bindVisibilityToManaged(boxFormCapNhatEmail);
        bindVisibilityToManaged(boxFormDoiMatKhau);

        updateUserInfo();
        setupLiveAuctionsTable();
        setupHistoryTable();
        setupRolePermissions();
        registerNotificationListener();
        startTableStatusTimer();

        loadLiveData();
        loadHistoryData();
        updateWalletUI();
        updateSidebarStats();

        openDanhSachDauGiaTab();
    }

    private void startTableStatusTimer() {
        stopTableStatusTimer();
        tableRefreshTimer = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1), e -> {
            if (tableLiveAuctions != null && paneDanhSachDauGia != null && paneDanhSachDauGia.isVisible()) {
                tableLiveAuctions.refresh();
            }
        }));
        tableRefreshTimer.setCycleCount(Animation.INDEFINITE);
        tableRefreshTimer.play();
    }

    private void stopTableStatusTimer() {
        if (tableRefreshTimer != null) {
            tableRefreshTimer.stop();
            tableRefreshTimer = null;
        }
    }

    // ================= THÔNG TIN USER & SESSION =================

    private User getCurrentUser() {
        return UserSession.getInstance().getCurrentUser();
    }

    private String getCurrentUserIdString() {
        User u = getCurrentUser();
        if (u != null && u.getId() != null && !u.getId().isBlank()) {
            return u.getId();
        }
        return String.valueOf(UserSession.getInstance().getUserId());
    }

    private String getCurrentRole() {
        User currentUser = getCurrentUser();
        if (currentUser != null && currentUser.getRoleDescription() != null) {
            return currentUser.getRoleDescription().name();
        }
        return null;
    }

    private long getAvailableBalance() {
        User currentUser = getCurrentUser();
        return currentUser != null ? currentUser.getBalance() : 0L;
    }

    private long getUnavailableBalance() {
        User currentUser = getCurrentUser();
        return currentUser != null ? currentUser.getUnvailableBalance() : 0L;
    }

    public void updateUserInfo() {
        User currentUser = getCurrentUser();
        String role = getCurrentRole();

        if (currentUser != null && currentUser.getUsername() != null) {
            currentUsername = currentUser.getUsername();
            String labelName = !cachedDisplayName.isBlank() ? cachedDisplayName : currentUsername;
            if (accButton != null) {
                accButton.setText((role != null ? role : "USER") + " - " + labelName);
            }
            updateBalanceLabels(currentUser.getBalance(), currentUser.getUnvailableBalance());
        } else {
            currentUsername = "Guest";
            if (accButton != null) {
                accButton.setText("Guest");
            }
            updateBalanceLabels(0L, 0L);
        }
    }

    private void updateBalanceLabels(long availableBalance, long unavailableBalance) {
        long safeAvailable = Math.max(0L, availableBalance);
        long safeTotal = Math.max(0L, safeAvailable + Math.max(0L, unavailableBalance));
        if (lblSoDuKhaDung != null) {
            lblSoDuKhaDung.setText(formatter.format(safeAvailable));
        }
        if (lblTongSoDu != null) {
            lblTongSoDu.setText(formatter.format(safeTotal));
        }
    }

    // ================= LẮNG NGHE REALTIME & THÔNG BÁO TỪ SERVER =================

    private void registerNotificationListener() {
        unregisterNotificationListener();

        notificationListener = message -> {
            if (message == null) {
                return;
            }

            if (message.startsWith("WALLET_UPDATED:")) {
                handleWalletUpdated(message.substring("WALLET_UPDATED:".length()));
                return;
            }

            if (message.startsWith("USER_OUTBID:")) {
                String[] parts = message.split(":", 4);
                if (parts.length >= 4) {
                    try {
                        String itemId = parts[1];
                        double bidAmount = Double.parseDouble(parts[2]);
                        String outbidderName = parts[3];
                        String productName = allAuctionsCache.stream()
                                .filter(a -> itemId.equals(String.valueOf(a.getItemId())))
                                .map(AuctionSummary::getItemName)
                                .findFirst()
                                .orElse("sản phẩm #" + itemId);

                        showAlert(
                                Alert.AlertType.INFORMATION,
                                "Bị vượt giá!",
                                outbidderName + " vừa đặt " + String.format("%,.0f đ", bidAmount)
                                        + " cho \"" + productName + "\"."
                        );
                    } catch (NumberFormatException ignored) {
                    }
                }
                return;
            }

            if (message.startsWith("AUCTION_FINISHED:")) {
                handleAuctionFinishedNotification(message);
                return;
            }

            if (message.startsWith("PAYMENT_COMPLETED:")) {
                handlePaymentCompletedNotification(message);
                return;
            }

            if (message.startsWith("UPDATE_PRICE:")) {
                handleUpdatePriceNotification(message);
                return;
            }

            if (message.startsWith("AUCTION_ENDED:")) {
                loadLiveData();
                loadHistoryData();
                updateSidebarStats();
            }
        };

        ClientSocket.getInstance().addMessageListener(notificationListener);
    }

    private void handleUpdatePriceNotification(String message) {
        if (tableLiveAuctions == null) {
            return;
        }
        String[] parts = message.split(":");
        if (parts.length < 3) {
            return;
        }

        String itemId = parts[1];
        try {
            double newPrice = Double.parseDouble(parts[2]);
            String leader = parts.length >= 4 ? parts[3] : "";
            Platform.runLater(() -> {
                for (AuctionSummary a : tableLiveAuctions.getItems()) {
                    if (itemId.equals(String.valueOf(a.getItemId()))) {
                        a.setCurrentHighestBid(newPrice);
                        if (!leader.isEmpty()) {
                            a.setLeadingBidderUsername(leader);
                        }
                        tableLiveAuctions.refresh();
                        AuctionSummary selected = tableLiveAuctions.getSelectionModel().getSelectedItem();
                        if (selected != null && itemId.equals(String.valueOf(selected.getItemId()))) {
                            updateBanner(selected);
                        }
                        break;
                    }
                }
            });
        } catch (NumberFormatException ignored) {
        }
    }

    private void handleWalletUpdated(String walletJson) {
        try {
            WalletPayload wallet = gson.fromJson(walletJson, WalletPayload.class);
            User currentUser = getCurrentUser();
            if (wallet == null || currentUser == null || wallet.availableBalance() < 0) {
                return;
            }

            currentUser.loadWallet(wallet.availableBalance(), wallet.unavailableBalance());
            Platform.runLater(() -> updateBalanceLabels(wallet.availableBalance(), wallet.unavailableBalance()));
        } catch (Exception e) {
            System.err.println("Lỗi cập nhật ví từ server: " + e.getMessage());
        }
    }

    private void handleAuctionFinishedNotification(String protocolMessage) {
        AuctionFinishedPayload payload;
        try {
            payload = gson.fromJson(
                    protocolMessage.substring("AUCTION_FINISHED:".length()),
                    AuctionFinishedPayload.class
            );
        } catch (Exception e) {
            return;
        }

        if (payload == null || !shownAuctionResultDialogs.add(payload.auctionId())) {
            return;
        }

        String title = "Kết quả đấu giá";
        String messageText;
        if ("WINNER".equalsIgnoreCase(payload.role())) {
            messageText = "Bạn đã thắng phiên đấu giá #" + payload.auctionId()
                    + " cho sản phẩm \"" + payload.itemName() + "\" (item #" + payload.itemId() + ")"
                    + " với giá " + String.format("%,d đ", payload.finalPrice()) + ".";
        } else {
            String winnerUsername = payload.winnerUsername() != null ? payload.winnerUsername() : "người mua";
            messageText = "Sản phẩm \"" + payload.itemName() + "\" (item #" + payload.itemId() + ") của bạn"
                    + " đã kết thúc ở phiên #" + payload.auctionId()
                    + " với người thắng là " + winnerUsername
                    + ", giá cuối " + String.format("%,d đ", payload.finalPrice()) + ".";
        }

        showAlert(Alert.AlertType.INFORMATION, title, messageText);
        loadLiveData();
        loadHistoryData();
        updateSidebarStats();
    }

    private void handlePaymentCompletedNotification(String protocolMessage) {
        String[] parts = protocolMessage.split(":", 5);
        if (parts.length < 5) {
            return;
        }

        String role = parts[1];
        String orderId = parts[2];
        String auctionId = parts[3];
        long amount;
        try {
            amount = Long.parseLong(parts[4]);
        } catch (NumberFormatException e) {
            amount = 0;
        }

        String title = "Thanh toán hoàn tất";
        String messageText;
        if ("BUYER".equalsIgnoreCase(role)) {
            messageText = "Bạn đã thanh toán đơn hàng #" + orderId
                    + " của phiên đấu giá #" + auctionId + ": "
                    + String.format("%,d đ", amount) + ".";
        } else {
            messageText = "Bạn đã nhận tiền cho đơn hàng #" + orderId
                    + " của phiên đấu giá #" + auctionId + ": "
                    + String.format("%,d đ", amount) + ".";
        }

        showAlert(Alert.AlertType.INFORMATION, title, messageText);
        updateWalletUI();
        loadHistoryData();
    }

    private void unregisterNotificationListener() {
        stopTableStatusTimer();
        if (notificationListener != null) {
            ClientSocket.getInstance().removeMessageListener(notificationListener);
            notificationListener = null;
        }
        shownAuctionResultDialogs.clear();
    }

    // ================= PHÂN QUYỀN BIDDER / SELLER =================

    private void setupRolePermissions() {
        if (isBidder()) {
            hideSidebarButton(btnDangSanPham);
        } else if (isSeller()) {
            // Seller vẫn có thể đấu giá sản phẩm của người khác nên giữ lại Lịch sử và Nạp/Rút tiền
            if (btnNapTien != null) {
                btnNapTien.setText("💰 Ví & Nạp/Rút");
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
        String role = getCurrentRole();
        return role != null && "BIDDER".equalsIgnoreCase(role.trim());
    }

    private boolean isSeller() {
        String role = getCurrentRole();
        return role != null && "SELLER".equalsIgnoreCase(role.trim());
    }

    public void updateSidebarStats() {
        CompletableFuture.runAsync(() -> {
            int totalProducts = allAuctionsCache.size();
            long activeAuctions = countActiveFromCache();
            long totalUsers = 0;

            try {
                ApiRequest req = new ApiRequest("GET_DASHBOARD_STATS", "{}");
                ApiResponse res = ApiClient.getInstance().request(req);
                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isEmpty()) {
                    JsonObject obj = gson.fromJson(res.getData(), JsonObject.class);
                    if (obj != null) {
                        if (obj.has("totalProducts")) totalProducts = obj.get("totalProducts").getAsInt();
                        else if (obj.has("totalItems")) totalProducts = obj.get("totalItems").getAsInt();
                        else if (obj.has("totalAuctions")) totalProducts = obj.get("totalAuctions").getAsInt();

                        if (obj.has("totalUsers")) totalUsers = obj.get("totalUsers").getAsLong();

                        if (obj.has("activeAuctions")) activeAuctions = obj.get("activeAuctions").getAsLong();
                        else if (obj.has("activeAuction")) activeAuctions = obj.get("activeAuction").getAsLong();
                    }
                }
            } catch (Exception e) {
                System.err.println("[MainController] Lỗi GET_DASHBOARD_STATS: " + e.getMessage());
            }

            final int finalProducts = totalProducts;
            final long finalUsers = totalUsers;
            final long finalActive = activeAuctions;

            Platform.runLater(() -> {
                if (lblTongSanPham != null) lblTongSanPham.setText("📦 Sản phẩm : " + finalProducts);
                if (lblTongNguoiDung != null) lblTongNguoiDung.setText("👥 Người dùng : " + finalUsers);
                if (lblTongPhienDauGia != null) lblTongPhienDauGia.setText("⚒  Phiên đấu giá : " + finalActive);
            });
        });
    }

    private long countActiveFromCache() {
        LocalDateTime now = LocalDateTime.now();
        return allAuctionsCache.stream()
                .filter(a -> {
                    LocalDateTime end = parseDateTime(a.getEndTime());
                    String status = a.getStatus() != null ? a.getStatus() : "";
                    boolean notEnded = !"FINISHED".equalsIgnoreCase(status)
                            && !"CLOSED".equalsIgnoreCase(status)
                            && !"PAID".equalsIgnoreCase(status)
                            && !"Đã kết thúc".equalsIgnoreCase(status);
                    return notEnded && (end == null || end.isAfter(now));
                })
                .count();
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
        updateUserInfo();
        updateSidebarStats();
        switchCenterPane(paneDanhSachDauGia);
    }

    @FXML
    public void handleDangSanPham(ActionEvent event) {
        if (!isSeller()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Chức năng đăng sản phẩm chỉ dành cho tài khoản Seller!");
            return;
        }
        unregisterNotificationListener();
        switchScene(event, "/com/auction/view/seller_product.fxml", "AuctionUET - Quản lý sản phẩm bán");
    }

    @FXML
    public void showLichSu(ActionEvent event) {
        setActiveButton(btnLichSu);
        loadHistoryData();
        updateUserInfo();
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
            lblEmailDangKy.setText(!cachedEmail.isEmpty() ? cachedEmail : "Đang tải...");
        }
        if (lblVaiTroTaiKhoan != null) {
            String role = getCurrentRole();
            lblVaiTroTaiKhoan.setText(role != null ? role : "BIDDER");
        }

        fetchUserProfileFromServer();
        resetEmailForm();
        resetPasswordForm();
        switchCenterPane(paneQuanLyNguoiDung);
    }

    @FXML
    public void handleLogOut(ActionEvent event) {
        unregisterNotificationListener();
        UserSession.getInstance().cleanUserSession();

        try {
            URL url = getClass().getResource("/com/auction/view/login.fxml");
            if (url == null) {
                showAlert(Alert.AlertType.ERROR, "Lỗi đăng xuất", "Không thể tải giao diện đăng nhập");
                return;
            }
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
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng xuất", "Không thể tải giao diện đăng nhập");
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

    // ================= LOGIC QUẢN LÝ NGƯỜI DÙNG & ĐỒNG BỘ VÍ =================

    private void fetchUserProfileFromServer() {
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            String userIdStr = getCurrentUserIdString();
            JsonObject payload = new JsonObject();
            payload.addProperty("userId", userIdStr);
            payload.addProperty("username", currentUsername);
            String payloadJson = gson.toJson(payload);

            try {
                ApiResponse profileRes = ApiClient.getInstance().request(new ApiRequest("GET_PROFILE", payloadJson));
                if (profileRes != null && profileRes.isSuccess() && profileRes.getData() != null && !profileRes.getData().isBlank()) {
                    UserProfileDTO dto = gson.fromJson(profileRes.getData(), UserProfileDTO.class);
                    if (dto != null) {
                        cachedProfile = dto;
                        cachedEmail = dto.getEmail() != null ? dto.getEmail().trim() : "";
                        cachedDisplayName = dto.getDisplayName() != null ? dto.getDisplayName().trim() : "";
                    }
                }
            } catch (Exception e) {
                System.err.println("[MainController] Lỗi GET_PROFILE: " + e.getMessage());
            }

            try {
                ApiResponse walletRes = ApiClient.getInstance().request(new ApiRequest("GET_WALLET", payloadJson));
                if (walletRes != null && walletRes.isSuccess() && walletRes.getData() != null && !walletRes.getData().isBlank()) {
                    WalletPayload wallet = gson.fromJson(walletRes.getData(), WalletPayload.class);
                    if (wallet != null && wallet.availableBalance() >= 0) {
                        currentUser.loadWallet(wallet.availableBalance(), wallet.unavailableBalance());
                    }
                }
            } catch (Exception e) {
                System.err.println("[MainController] Lỗi GET_WALLET: " + e.getMessage());
            }

            final long finalAvailable = currentUser.getBalance();
            final long finalUnavailable = currentUser.getUnvailableBalance();
            Platform.runLater(() -> {
                updateUserInfo();
                updateBalanceLabels(finalAvailable, finalUnavailable);
                if (lblEmailDangKy != null) {
                    lblEmailDangKy.setText(!cachedEmail.isEmpty() ? cachedEmail : "Chưa cập nhật");
                }
            });
        });
    }

    @FXML
    public void handleHienFormCapNhatEmail(ActionEvent event) {
        if (boxFormCapNhatEmail != null) {
            boolean willShow = !boxFormCapNhatEmail.isVisible();
            boxFormCapNhatEmail.setVisible(willShow);
            if (willShow && txtNewEmail != null) {
                txtNewEmail.setText(cachedEmail);
                txtNewEmail.requestFocus();
                txtNewEmail.selectAll();
            } else {
                resetEmailForm();
            }
        }
    }

    @FXML
    public void handleHuyCapNhatEmail(ActionEvent event) {
        resetEmailForm();
    }

    @FXML
    public void handleCapNhatEmail(ActionEvent event) {
        if (!isUpdatingEmail.compareAndSet(false, true)) {
            return;
        }

        String newEmail = txtNewEmail != null && txtNewEmail.getText() != null
                ? txtNewEmail.getText().trim() : "";

        if (newEmail.isEmpty()) {
            isUpdatingEmail.set(false);
            showAlert(Alert.AlertType.WARNING, "Thiếu thông tin", "Vui lòng nhập địa chỉ email!");
            return;
        }

        if (!newEmail.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            isUpdatingEmail.set(false);
            showAlert(Alert.AlertType.WARNING, "Email không hợp lệ", "Vui lòng nhập đúng định dạng email (ví dụ: user@vnu.edu.vn)!");
            return;
        }

        if (btnLuuEmail != null) {
            btnLuuEmail.setDisable(true);
        }

        UserProfileDTO dto = cachedProfile != null ? cachedProfile : new UserProfileDTO();
        dto.setUserId(getCurrentUserIdString());
        dto.setUsername(currentUsername);
        if (dto.getDisplayName() == null || dto.getDisplayName().isBlank()) {
            dto.setDisplayName(!cachedDisplayName.isBlank() ? cachedDisplayName : currentUsername);
        }
        dto.setEmail(newEmail);

        CompletableFuture.runAsync(() -> {
            try {
                ApiRequest req = new ApiRequest("UPDATE_PROFILE", gson.toJson(dto));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    try {
                        if (res != null && res.isSuccess()) {
                            cachedProfile = dto;
                            cachedEmail = newEmail;
                            if (lblEmailDangKy != null) {
                                lblEmailDangKy.setText(newEmail);
                            }
                            resetEmailForm();
                            showAlert(Alert.AlertType.INFORMATION, "Thành công", "Cập nhật địa chỉ email thành công!");
                        } else {
                            String msg = (res != null && res.getMessage() != null && !res.getMessage().isBlank())
                                    ? res.getMessage() : "Không thể cập nhật email!";
                            showAlert(Alert.AlertType.ERROR, "Thất bại", msg);
                        }
                    } finally {
                        isUpdatingEmail.set(false);
                        if (btnLuuEmail != null) btnLuuEmail.setDisable(false);
                    }
                });
            } catch (ServiceOperationException e) {
                Platform.runLater(() -> {
                    isUpdatingEmail.set(false);
                    if (btnLuuEmail != null) btnLuuEmail.setDisable(false);
                    showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage());
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    isUpdatingEmail.set(false);
                    if (btnLuuEmail != null) btnLuuEmail.setDisable(false);
                    showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể cập nhật email: " + e.getMessage());
                });
            }
        });
    }

    private void resetEmailForm() {
        if (txtNewEmail != null) txtNewEmail.clear();
        if (boxFormCapNhatEmail != null) boxFormCapNhatEmail.setVisible(false);
    }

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

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("userId", getCurrentUserIdString());
                payload.addProperty("username", currentUsername);
                payload.addProperty("oldPassword", oldPass);
                payload.addProperty("newPassword", newPass);

                ApiRequest req = new ApiRequest("CHANGE_PASSWORD", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    if (res != null && res.isSuccess()) {
                        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đổi mật khẩu thành công! Vui lòng dùng mật khẩu mới cho lần đăng nhập sau.");
                        resetPasswordForm();
                    } else {
                        String msg = (res != null && res.getMessage() != null) ? res.getMessage() : "Mật khẩu hiện tại không chính xác!";
                        showAlert(Alert.AlertType.ERROR, "Thất bại", msg);
                    }
                });
            } catch (ServiceOperationException e) {
                showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage());
            }
        });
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

        colProductName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getItemName()));
        colCurrentPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getCurrentHighestBid()) + " VNĐ"));
        colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getEndTime()));
        colStatus.setCellValueFactory(cell -> new SimpleStringProperty(formatStatusDisplay(cell.getValue())));

        colRemainingTime.setCellValueFactory(cell -> {
            AuctionSummary a = cell.getValue();
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime start = parseDateTime(a.getStartTime());
            LocalDateTime end = parseDateTime(a.getEndTime());
            String status = a.getStatus() != null ? a.getStatus() : "";

            if ("CANCELED".equalsIgnoreCase(status)) {
                return new SimpleStringProperty("Đã hủy");
            }
            if ("FINISHED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status) || "PAID".equalsIgnoreCase(status)
                    || "Đã kết thúc".equalsIgnoreCase(status) || (end != null && !end.isAfter(now))) {
                return new SimpleStringProperty("Hết giờ");
            }
            if (start != null && now.isBefore(start)) {
                Duration dStart = Duration.between(now, start);
                return new SimpleStringProperty(String.format("Bắt đầu sau %02dh %02dm", dStart.toHours(), dStart.toMinutesPart()));
            }

            Duration d = Duration.between(now, end);
            return new SimpleStringProperty(String.format("%02dh %02dm", d.toHours(), d.toMinutesPart()));
        });

        if (colAction != null) {
            colAction.setCellFactory(param -> new TableCell<>() {
                private final Button btn = new Button();
                {
                    btn.setOnAction(event -> {
                        AuctionSummary auction = getTableView().getItems().get(getIndex());
                        getTableView().getSelectionModel().select(auction);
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

                    btn.setText("Xem / Đặt giá →");
                    btn.setStyle("-fx-background-color: #3b82f6; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");
                    setGraphic(btn);
                }
            });
        }

        tableLiveAuctions.getSelectionModel().selectedItemProperty().addListener((obs, oldAuction, newAuction) -> {
            if (newAuction != null) updateBanner(newAuction);
        });
    }

    private String formatStatusDisplay(AuctionSummary auction) {
        if (auction == null) return "Đang diễn ra";
        String st = auction.getStatus() != null ? auction.getStatus() : "";
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = parseDateTime(auction.getStartTime());
        LocalDateTime end = parseDateTime(auction.getEndTime());

        if ("CANCELED".equalsIgnoreCase(st)) return "Đã hủy";
        if ("FINISHED".equalsIgnoreCase(st) || "CLOSED".equalsIgnoreCase(st) || "PAID".equalsIgnoreCase(st)
                || "Đã kết thúc".equalsIgnoreCase(st) || (end != null && !end.isAfter(now))) {
            return "Đã kết thúc";
        }
        if (start != null && now.isBefore(start)) {
            return "Sắp diễn ra";
        }
        return "Đang diễn ra";
    }

    @FXML
    public void handleRefresh(ActionEvent event) {
        loadLiveData();
        updateSidebarStats();
    }

    private void loadLiveData() {
        if (tableLiveAuctions == null) return;

        AuctionSummary previouslySelected = tableLiveAuctions.getSelectionModel().getSelectedItem();
        String previousAuctionId = previouslySelected != null ? previouslySelected.getAuctionId() : null;

        CompletableFuture.runAsync(() -> {
            try {
                ApiRequest req = new ApiRequest("GET_ALL_AUCTIONS", "{}");
                ApiResponse res = ApiClient.getInstance().request(req);

                if (res == null || !res.isSuccess()) {
                    System.err.println("[MainController] GET_ALL_AUCTIONS thất bại: "
                            + (res != null ? res.getMessage() : "response null"));
                    return;
                }

                if (res.getData() != null) {
                    Type listType = new TypeToken<List<AuctionSummary>>() {}.getType();
                    List<AuctionSummary> list = gson.fromJson(res.getData(), listType);
                    if (list == null) list = new ArrayList<>();

                    List<AuctionSummary> approvedList = new ArrayList<>();
                    for (AuctionSummary a : list) {
                        String st = a.getStatus() != null ? a.getStatus() : "";
                        if ("PENDING".equalsIgnoreCase(st)
                                || "REJECTED".equalsIgnoreCase(st)
                                || "CANCELED".equalsIgnoreCase(st)) {
                            continue;
                        }
                        approvedList.add(a);
                    }

                    LocalDateTime now = LocalDateTime.now();
                    List<AuctionSummary> liveList = new ArrayList<>();
                    for (AuctionSummary a : approvedList) {
                        LocalDateTime end = parseDateTime(a.getEndTime());
                        String st = a.getStatus() != null ? a.getStatus() : "";
                        boolean ended = "FINISHED".equalsIgnoreCase(st)
                                || "CLOSED".equalsIgnoreCase(st)
                                || "PAID".equalsIgnoreCase(st)
                                || "Đã kết thúc".equalsIgnoreCase(st);
                        if (!ended && (end == null || end.isAfter(now))) {
                            liveList.add(a);
                        }
                    }

                    List<AuctionSummary> displayList = liveList.isEmpty() ? approvedList : liveList;

                    Platform.runLater(() -> {
                        allAuctionsCache.clear();
                        allAuctionsCache.addAll(approvedList);

                        ObservableList<AuctionSummary> obsList = FXCollections.observableArrayList(displayList);
                        tableLiveAuctions.setItems(obsList);
                        tableLiveAuctions.refresh();

                        if (!obsList.isEmpty()) {
                            AuctionSummary targetToSelect = obsList.get(0);
                            if (previousAuctionId != null) {
                                for (AuctionSummary item : obsList) {
                                    if (previousAuctionId.equals(item.getAuctionId())) {
                                        targetToSelect = item;
                                        break;
                                    }
                                }
                            }
                            tableLiveAuctions.getSelectionModel().select(targetToSelect);
                            updateBanner(targetToSelect);
                        } else {
                            if (lblBannerProductName != null) lblBannerProductName.setText("Chưa có sản phẩm");
                            if (lblBannerCurrentBid != null) lblBannerCurrentBid.setText("--");
                            if (imgBannerProduct != null) imgBannerProduct.setImage(null);
                        }
                    });
                }
            } catch (Exception e) {
                System.err.println("[MainController] Lỗi tải danh sách phiên đấu giá: " + e.getMessage());
                e.printStackTrace();
            }
        });
    }

    private void updateBanner(AuctionSummary auction) {
        if (auction == null) return;
        if (lblBannerProductName != null) lblBannerProductName.setText(auction.getItemName());
        if (lblBannerCurrentBid != null) lblBannerCurrentBid.setText(formatter.format(auction.getCurrentHighestBid()) + " VNĐ");

        if (imgBannerProduct != null) {
            imgBannerProduct.setImage(null);
            ImageSyncUtil.loadIntoImageView(auction.getImageUrl(), imgBannerProduct);
        }
    }

    @FXML
    public void handleOpenPlaceBid(ActionEvent event) {
        AuctionSummary selectedAuction = tableLiveAuctions != null ? tableLiveAuctions.getSelectionModel().getSelectedItem() : null;
        if (selectedAuction == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng để xem/đặt giá!");
            return;
        }
        try {
            URL url = getClass().getResource("/com/auction/view/auction_detail.fxml");
            if (url == null) {
                showAlert(Alert.AlertType.ERROR, "Lỗi", "Không tìm thấy giao diện: /com/auction/view/auction_detail.fxml");
                return;
            }
            unregisterNotificationListener();

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            AuctionDetailController controller = loader.getController();
            if (controller != null) {
                controller.setAuction(selectedAuction);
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
            colSanPham.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().itemName));
        }
        if (colGiaBanDat != null) {
            colGiaBanDat.setCellValueFactory(c -> new SimpleStringProperty(formatter.format(c.getValue().userBidAmount) + " VNĐ"));
        }
        if (colGiaCuoi != null) {
            colGiaCuoi.setCellValueFactory(c -> new SimpleStringProperty(formatter.format(c.getValue().finalPrice) + " VNĐ"));
        }
        if (colKetQua != null) {
            colKetQua.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().result));
        }
        if (colThoiGianKetThuc != null) {
            colThoiGianKetThuc.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().endTime));
        }
        if (colNguoiBan != null) {
            colNguoiBan.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().sellerUsername));
        }

        if (searchHistoryField != null) {
            searchHistoryField.textProperty().addListener((obs, oldVal, newVal) -> applyHistoryFilter());
        }
    }

    @FXML
    public void handleRefreshHistory(ActionEvent event) {
        loadHistoryData();
    }

    private void loadHistoryData() {
        if (tableLichSu == null) return;

        CompletableFuture.runAsync(() -> {
            List<UserBidHistoryRow> fetchedRows = new ArrayList<>();
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("userId", getCurrentUserIdString());
                payload.addProperty("username", currentUsername);

                ApiRequest req = new ApiRequest("GET_USER_BID_HISTORY", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isEmpty()) {
                    JsonArray arr = gson.fromJson(res.getData(), JsonArray.class);
                    if (arr != null) {
                        for (JsonElement el : arr) {
                            JsonObject obj = el.getAsJsonObject();
                            String itemName = getJsonString(obj, "itemName", "Sản phẩm");
                            double userBid = getJsonDouble(obj, "userBidAmount", getJsonDouble(obj, "amount", 0));
                            double finalPrice = getJsonDouble(obj, "finalPrice", getJsonDouble(obj, "currentHighestBid", userBid));
                            String result = getJsonString(obj, "result", getJsonString(obj, "status", "Đang đấu giá"));
                            String endTime = getJsonString(obj, "endTime", "");
                            String seller = getJsonString(obj, "sellerUsername", "Hệ thống");
                            fetchedRows.add(new UserBidHistoryRow(itemName, userBid, finalPrice, result, endTime, seller));
                        }
                    }
                } else if (res != null) {
                    System.err.println("[MainController] GET_USER_BID_HISTORY: " + res.getMessage());
                }
            } catch (Exception e) {
                System.err.println("[MainController] Lỗi tải lịch sử đấu giá: " + e.getMessage());
            }

            Platform.runLater(() -> {
                allHistoryCache.clear();
                allHistoryCache.addAll(fetchedRows);
                applyHistoryFilter();
            });
        });
    }

    private void applyHistoryFilter() {
        if (tableLichSu == null) return;

        String keyword = (searchHistoryField != null && searchHistoryField.getText() != null)
                ? searchHistoryField.getText().trim().toLowerCase() : "";

        ObservableList<UserBidHistoryRow> filtered = FXCollections.observableArrayList();
        int totalSessions = allHistoryCache.size();
        int wonCount = 0;
        int lostCount = 0;
        double totalBidAmount = 0;

        for (UserBidHistoryRow row : allHistoryCache) {
            totalBidAmount += row.userBidAmount;
            if ("Đã thắng".equalsIgnoreCase(row.result) || "WON".equalsIgnoreCase(row.result)) {
                wonCount++;
            } else if ("Đã thua".equalsIgnoreCase(row.result) || "LOST".equalsIgnoreCase(row.result)) {
                lostCount++;
            }

            if (keyword.isEmpty() || row.itemName.toLowerCase().contains(keyword)) {
                filtered.add(row);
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
        if (!isDepositing.compareAndSet(false, true)) {
            return;
        }

        Button sourceButton = (event != null && event.getSource() instanceof Button btn) ? btn : null;
        if (sourceButton != null) {
            sourceButton.setDisable(true);
        }

        if (amountToDeposit <= 0) {
            isDepositing.set(false);
            if (sourceButton != null) sourceButton.setDisable(false);
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Số tiền nạp không hợp lệ!");
            return;
        }

        long depositVal = Math.round(amountToDeposit);
        CompletableFuture.runAsync(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("userId", getCurrentUserIdString());
                payload.addProperty("username", currentUsername);
                payload.addProperty("amount", depositVal);

                ApiRequest req = new ApiRequest("DEPOSIT", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    try {
                        if (res != null && res.isSuccess()) {
                            User currentUser = getCurrentUser();
                            long newBalance = getAvailableBalance() + depositVal;
                            long unavailable = getUnavailableBalance();

                            if (currentUser != null) {
                                currentUser.loadWallet(newBalance, unavailable);
                            }

                            if (txtSoTienNap != null) txtSoTienNap.clear();
                            amountToDeposit = 0;
                            if (paneXacNhanNapTien != null) paneXacNhanNapTien.setVisible(false);
                            updateWalletUI();
                            showAlert(Alert.AlertType.INFORMATION, "Thành công",
                                    "Nạp thành công " + formatter.format(depositVal) + " VNĐ vào tài khoản " + currentUsername + "!");
                        } else {
                            String msg = (res != null && res.getMessage() != null) ? res.getMessage() : "Không thể thực hiện nạp tiền!";
                            showAlert(Alert.AlertType.ERROR, "Lỗi", msg);
                        }
                    } finally {
                        isDepositing.set(false);
                        if (sourceButton != null) sourceButton.setDisable(false);
                    }
                });
            } catch (ServiceOperationException e) {
                Platform.runLater(() -> {
                    isDepositing.set(false);
                    if (sourceButton != null) sourceButton.setDisable(false);
                    showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage());
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    isDepositing.set(false);
                    if (sourceButton != null) sourceButton.setDisable(false);
                    showAlert(Alert.AlertType.ERROR, "Lỗi", "Đã xảy ra lỗi khi nạp tiền: " + e.getMessage());
                });
            }
        });
    }

    @FXML
    public void handleQuayVe(ActionEvent event) {
        if (paneXacNhanNapTien != null) paneXacNhanNapTien.setVisible(false);
    }

    @FXML
    public void handleRutTien(ActionEvent event) {
        if (!isWithdrawing.compareAndSet(false, true)) {
            return;
        }

        Button sourceButton = (event != null && event.getSource() instanceof Button btn) ? btn : null;
        if (sourceButton != null) {
            sourceButton.setDisable(true);
        }

        String input = txtSoTienRut != null ? txtSoTienRut.getText().trim() : "";
        long amount = Math.round(parseAmount(input));

        if (amount <= 0) {
            isWithdrawing.set(false);
            if (sourceButton != null) sourceButton.setDisable(false);
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng nhập số tiền rút hợp lệ!");
            return;
        }

        if (amount > getAvailableBalance()) {
            isWithdrawing.set(false);
            if (sourceButton != null) sourceButton.setDisable(false);
            showAlert(Alert.AlertType.ERROR, "Thất bại", "Số dư không đủ để thực hiện rút tiền!");
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("userId", getCurrentUserIdString());
                payload.addProperty("username", currentUsername);
                payload.addProperty("amount", amount);

                ApiRequest req = new ApiRequest("WITHDRAW", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    try {
                        if (res != null && res.isSuccess()) {
                            User currentUser = getCurrentUser();
                            long newBalance = Math.max(0L, getAvailableBalance() - amount);
                            long unavailable = getUnavailableBalance();

                            if (currentUser != null) {
                                currentUser.loadWallet(newBalance, unavailable);
                            }

                            if (txtSoTienRut != null) txtSoTienRut.clear();
                            updateWalletUI();
                            showAlert(Alert.AlertType.INFORMATION, "Thành công", "Rút thành công " + formatter.format(amount) + " VNĐ!");
                        } else {
                            String msg = (res != null && res.getMessage() != null) ? res.getMessage() : "Số dư không đủ hoặc không thể rút tiền!";
                            showAlert(Alert.AlertType.ERROR, "Thất bại", msg);
                        }
                    } finally {
                        isWithdrawing.set(false);
                        if (sourceButton != null) sourceButton.setDisable(false);
                    }
                });
            } catch (ServiceOperationException e) {
                Platform.runLater(() -> {
                    isWithdrawing.set(false);
                    if (sourceButton != null) sourceButton.setDisable(false);
                    showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage());
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    isWithdrawing.set(false);
                    if (sourceButton != null) sourceButton.setDisable(false);
                    showAlert(Alert.AlertType.ERROR, "Lỗi", "Đã xảy ra lỗi khi rút tiền: " + e.getMessage());
                });
            }
        });
    }

    public void updateWalletUI() {
        updateBalanceLabels(getAvailableBalance(), getUnavailableBalance());
        fetchUserProfileFromServer();

        if (listLichSu != null) {
            CompletableFuture.runAsync(() -> {
                List<String> items = new ArrayList<>();
                try {
                    JsonObject payload = new JsonObject();
                    payload.addProperty("userId", getCurrentUserIdString());
                    payload.addProperty("username", currentUsername);

                    ApiRequest req = new ApiRequest("GET_TRANSACTION_HISTORY", gson.toJson(payload));
                    ApiResponse res = ApiClient.getInstance().request(req);
                    if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isEmpty()) {
                        JsonArray arr = gson.fromJson(res.getData(), JsonArray.class);
                        if (arr != null) {
                            for (JsonElement el : arr) {
                                if (el.isJsonPrimitive()) {
                                    items.add(el.getAsString());
                                } else if (el.isJsonObject()) {
                                    JsonObject obj = el.getAsJsonObject();
                                    String time = getJsonString(obj, "createdAt", getJsonString(obj, "timestamp", getJsonString(obj, "time", "")));
                                    String type = getJsonString(obj, "type", "").toUpperCase();
                                    String desc = getJsonString(obj, "description", getJsonString(obj, "productName", ""));
                                    double amt = getJsonDouble(obj, "amount", getJsonDouble(obj, "finalPrice", 0));

                                    String badge;
                                    String amountText;
                                    switch (type) {
                                        case "DEPOSIT" -> {
                                            badge = "[+] NẠP TIỀN";
                                            amountText = "+" + formatter.format(amt) + " VNĐ";
                                        }
                                        case "WITHDRAW" -> {
                                            badge = "[-] RÚT TIỀN";
                                            amountText = "-" + formatter.format(amt) + " VNĐ";
                                        }
                                        case "AUCTION_WIN" -> {
                                            badge = "[-] THẮNG ĐG";
                                            amountText = "-" + formatter.format(amt) + " VNĐ";
                                        }
                                        case "AUCTION_SOLD" -> {
                                            badge = "[+] BÁN ĐG  ";
                                            amountText = "+" + formatter.format(amt) + " VNĐ";
                                        }
                                        case "AUCTION_LOST" -> {
                                            badge = "[=] THUA ĐG ";
                                            amountText = "0 VNĐ";
                                        }
                                        default -> {
                                            badge = "[•] GIAO DỊCH";
                                            amountText = formatter.format(amt) + " VNĐ";
                                        }
                                    }

                                    items.add(String.format("%s  |  %-12s  |  %18s  |  %s",
                                            time, badge, amountText, desc));
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    System.err.println("[MainController] Lỗi GET_TRANSACTION_HISTORY: " + e.getMessage());
                }

                if (items.isEmpty()) {
                    items.add("Chưa có lịch sử giao dịch nào.");
                }

                Platform.runLater(() -> listLichSu.getItems().setAll(items));
            });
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

    private LocalDateTime parseDateTime(String text) {
        if (text == null || text.isBlank()) return null;
        String trimmed = text.trim();
        try {
            return LocalDateTime.parse(trimmed);
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(trimmed.replace(" ", "T"));
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        } catch (Exception ignored) {
        }
        return null;
    }

    private String getJsonString(JsonObject obj, String key, String defaultVal) {
        if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
            return obj.get(key).getAsString();
        }
        return defaultVal;
    }

    private double getJsonDouble(JsonObject obj, String key, double defaultVal) {
        if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
            try {
                return obj.get(key).getAsDouble();
            } catch (Exception ignored) {
            }
        }
        return defaultVal;
    }

    private double parseAmount(String text) {
        if (text == null || text.isBlank()) return 0;
        String cleaned = text.trim().replaceAll("(?i)vnđ|vnd|\\s+", "");
        if (cleaned.isEmpty() || cleaned.startsWith("-")) return 0;
        try {
            if (cleaned.matches("^\\d+\\.\\d{1,2}$")) {
                return Double.parseDouble(cleaned);
            }
            String digitsOnly = cleaned.replace(",", "").replace(".", "");
            return Double.parseDouble(digitsOnly);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(type);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);

            if (mainLayout != null && mainLayout.getScene() != null) {
                Window owner = mainLayout.getScene().getWindow();
                alert.initOwner(owner);
                alert.initModality(Modality.WINDOW_MODAL);
            }
            alert.showAndWait();
        });
    }

    private record WalletPayload(long availableBalance, long unavailableBalance) {}

    private record AuctionFinishedPayload(
            String role,
            int auctionId,
            int itemId,
            String itemName,
            long finalPrice,
            String winnerUsername
    ) {}

    public static class UserBidHistoryRow {
        public final String itemName;
        public final double userBidAmount;
        public final double finalPrice;
        public final String result;
        public final String endTime;
        public final String sellerUsername;

        public UserBidHistoryRow(String itemName, double userBidAmount, double finalPrice,
                                 String result, String endTime, String sellerUsername) {
            this.itemName = itemName;
            this.userBidAmount = userBidAmount;
            this.finalPrice = finalPrice;
            this.result = result;
            this.endTime = endTime;
            this.sellerUsername = sellerUsername;
        }
    }
}