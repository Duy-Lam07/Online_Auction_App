package com.auction.client.controller;

import com.auction.client.session.UserSession;
import com.auction.common.model.users.User;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Window;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class HomeController {

    private static final String SIDEBAR_INACTIVE_STYLE =
            "-fx-background-color: #1e293b; -fx-text-fill: #cbd5e1; -fx-cursor: hand; -fx-font-weight: normal; -fx-background-radius: 8;";
    private static final String SIDEBAR_ACTIVE_STYLE =
            "-fx-background-color: #2563eb; -fx-text-fill: #ffffff; -fx-cursor: hand; -fx-font-weight: bold; -fx-background-radius: 8;";

    @FXML private StackPane rootHomePane;
    @FXML private Button btnTrangChu;
    @FXML private Button btnDanhSachDauGia;
    @FXML private Button btnDangSanPham;
    @FXML private Button btnLichSu;
    @FXML private Button btnNapTien;
    @FXML private Button btnQuanLyNguoiDung;
    @FXML private Button btnAdminPanel;
    @FXML private Button btnUserProfile;
    @FXML private Button btnLogout;
    @FXML private Button btnBrowseAuctions;
    @FXML private Button btnHowItWorks;
    @FXML private Label lblStatProducts;
    @FXML private Label lblStatAuctions;
    @FXML private Label lblStatUsers;
    @FXML private StackPane paneHowItWorksOverlay;

    private final Gson gson = new Gson();

    @FXML
    public void initialize() {
        applyUnifiedSidebarStyles();
        applyCurrentUserSession();
        loadDashboardStats();

        if (paneHowItWorksOverlay != null) {
            SceneNavigator.bindEscapeAction(paneHowItWorksOverlay, () -> {
                if (paneHowItWorksOverlay.isVisible()) {
                    paneHowItWorksOverlay.setVisible(false);
                }
            });
        }
    }

    private void applyUnifiedSidebarStyles() {
        if (btnTrangChu != null) btnTrangChu.setStyle(SIDEBAR_ACTIVE_STYLE);
        if (btnDanhSachDauGia != null) btnDanhSachDauGia.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnDangSanPham != null) btnDangSanPham.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnLichSu != null) btnLichSu.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnNapTien != null) btnNapTien.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnQuanLyNguoiDung != null) btnQuanLyNguoiDung.setStyle(SIDEBAR_INACTIVE_STYLE);
    }

    private void applyCurrentUserSession() {
        User currentUser = UserSession.getInstance().getCurrentUser();
        if (currentUser == null) {
            setUserContext("Guest", false);
            setNodeVisible(btnDangSanPham, false);
            return;
        }

        String username = currentUser.getUsername() != null ? currentUser.getUsername() : "User";
        String role = currentUser.getRoleDescription() != null ? currentUser.getRoleDescription().name() : "BIDDER";
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        boolean isSeller = "SELLER".equalsIgnoreCase(role);

        setUserContext(username, isAdmin);
        setNodeVisible(btnDangSanPham, isSeller);
        setNodeVisible(btnLichSu, !isAdmin);

        if (isSeller && btnNapTien != null) {
            btnNapTien.setText("💰  Ví & Nạp/Rút");
        }
    }

    private void setNodeVisible(Button button, boolean visible) {
        if (button != null) {
            button.setVisible(visible);
            button.setManaged(visible);
        }
    }

    public void setUserContext(String username, boolean isAdmin) {
        if (btnUserProfile != null && username != null && !username.isBlank()) {
            btnUserProfile.setText("👤 " + username);
        }
        setAdminVisible(isAdmin);
    }

    public void setAdminVisible(boolean isAdmin) {
        setNodeVisible(btnAdminPanel, isAdmin);
    }

    public void updateStats(long totalProducts, long totalAuctions, long totalUsers) {
        if (lblStatProducts != null) {
            lblStatProducts.setText(String.format("%,d", totalProducts));
        }
        if (lblStatAuctions != null) {
            lblStatAuctions.setText(String.format("%,d", totalAuctions));
        }
        if (lblStatUsers != null) {
            lblStatUsers.setText(String.format("%,d", totalUsers));
        }
    }

    private void loadDashboardStats() {
        CompletableFuture.runAsync(() -> {
            try {
                ApiRequest req = new ApiRequest("GET_DASHBOARD_STATS", "{}");
                ApiResponse res = ApiClient.getInstance().request(req);
                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isBlank()) {
                    JsonObject obj = gson.fromJson(res.getData(), JsonObject.class);
                    if (obj != null) {
                        long products = 0;
                        if (obj.has("totalProducts")) products = obj.get("totalProducts").getAsLong();
                        else if (obj.has("totalItems")) products = obj.get("totalItems").getAsLong();
                        else if (obj.has("totalAuctions")) products = obj.get("totalAuctions").getAsLong();

                        long auctions = 0;
                        if (obj.has("activeAuctions")) auctions = obj.get("activeAuctions").getAsLong();
                        else if (obj.has("activeAuction")) auctions = obj.get("activeAuction").getAsLong();

                        long users = obj.has("totalUsers") ? obj.get("totalUsers").getAsLong() : 0;

                        final long fProducts = products;
                        final long fAuctions = auctions;
                        final long fUsers = users;
                        Platform.runLater(() -> updateStats(fProducts, fAuctions, fUsers));
                    }
                }
            } catch (Exception e) {
                System.err.println("[HomeController] Lỗi tải thống kê: " + e.getMessage());
            }
        });
    }

    @FXML
    private void handleNavHome(ActionEvent event) {
        if (paneHowItWorksOverlay != null) {
            paneHowItWorksOverlay.setVisible(false);
        }
    }

    @FXML
    private void handleBrowseAuctions(ActionEvent event) {
        openMainWithTab(event, SceneNavigator.APP_NAME + " - Danh sách đấu giá",
                controller -> controller.openInitialTab(MainController.TAB_AUCTIONS));
    }

    @FXML
    private void handleMenuPostProduct(ActionEvent event) {
        User currentUser = UserSession.getInstance().getCurrentUser();
        String role = (currentUser != null && currentUser.getRoleDescription() != null)
                ? currentUser.getRoleDescription().name() : "";
        if (!"SELLER".equalsIgnoreCase(role)) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Chức năng đăng sản phẩm chỉ dành cho tài khoản Seller!");
            return;
        }
        SceneNavigator.switchToFullScreen(
                event,
                SceneNavigator.VIEW_SELLER_PRODUCT,
                SceneNavigator.APP_NAME + " - Quản lý sản phẩm bán"
        );
    }

    @FXML
    private void handleMenuHistory(ActionEvent event) {
        User currentUser = UserSession.getInstance().getCurrentUser();
        String role = (currentUser != null && currentUser.getRoleDescription() != null)
                ? currentUser.getRoleDescription().name() : "";
        if ("ADMIN".equalsIgnoreCase(role)) {
            handleBrowseAuctions(event);
            return;
        }
        openMainWithTab(event, SceneNavigator.APP_NAME + " - Lịch sử đấu giá",
                controller -> controller.openInitialTab(MainController.TAB_HISTORY));
    }

    @FXML
    private void handleOpenWallet(ActionEvent event) {
        openMainWithTab(event, SceneNavigator.APP_NAME + " - Ví & Nạp/Rút",
                controller -> controller.openInitialTab(MainController.TAB_WALLET));
    }

    @FXML
    private void handleOpenProfile(ActionEvent event) {
        openMainWithTab(event, SceneNavigator.APP_NAME + " - Quản lý tài khoản",
                controller -> controller.openInitialTab(MainController.TAB_PROFILE));
    }

    @FXML
    private void handleOpenAdmin(ActionEvent event) {
        User currentUser = UserSession.getInstance().getCurrentUser();
        String role = (currentUser != null && currentUser.getRoleDescription() != null)
                ? currentUser.getRoleDescription().name() : "";
        if (!"ADMIN".equalsIgnoreCase(role)) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Chức năng này chỉ dành cho Quản trị viên!");
            return;
        }
        SceneNavigator.switchToFullScreen(
                event,
                SceneNavigator.VIEW_ADMIN,
                SceneNavigator.APP_NAME + " - Quản trị hệ thống"
        );
    }

    @FXML
    private void handleLogOut(ActionEvent event) {
        SceneNavigator.switchToLogin(event);
    }

    @FXML
    private void handleHowItWorks(ActionEvent event) {
        if (paneHowItWorksOverlay != null) {
            paneHowItWorksOverlay.setVisible(true);
        }
    }

    @FXML
    private void handleCloseHowItWorks(ActionEvent event) {
        if (paneHowItWorksOverlay != null) {
            paneHowItWorksOverlay.setVisible(false);
        }
    }

    private void openMainWithTab(ActionEvent event, String title, Consumer<MainController> tabAction) {
        SceneNavigator.switchToFullScreen(event, SceneNavigator.VIEW_MAIN, title, tabAction);
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        if (rootHomePane != null && rootHomePane.getScene() != null) {
            Window owner = rootHomePane.getScene().getWindow();
            alert.initOwner(owner);
            alert.initModality(Modality.WINDOW_MODAL);
        }
        alert.showAndWait();
    }
}