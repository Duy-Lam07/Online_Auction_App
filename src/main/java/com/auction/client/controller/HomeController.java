package com.auction.client.controller;

import com.auction.client.session.UserSession;
import com.auction.common.model.users.User;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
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

    private static final String SIDEBAR_INACTIVE_STYLE = SceneNavigator.SIDEBAR_INACTIVE_STYLE;
    private static final String SIDEBAR_ACTIVE_STYLE = SceneNavigator.SIDEBAR_ACTIVE_STYLE;

    @FXML private StackPane rootHomePane;
    @FXML private Label lblMenuTitle;
    @FXML private Button btnTrangChu;
    @FXML private Button btnDanhSachDauGia;
    @FXML private Button btnAdminSanPham;
    @FXML private Button btnAdminNguoiDung;
    @FXML private Button btnAdminPhienDauGia;
    @FXML private Button btnAdminPheDuyet;
    @FXML private Button btnDangSanPham;
    @FXML private Button btnLichSu;
    @FXML private Button btnNapTien;
    @FXML private Button btnQuanLyNguoiDung;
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
        if (btnAdminSanPham != null) btnAdminSanPham.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnAdminNguoiDung != null) btnAdminNguoiDung.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnAdminPhienDauGia != null) btnAdminPhienDauGia.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnAdminPheDuyet != null) btnAdminPheDuyet.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnDangSanPham != null) btnDangSanPham.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnLichSu != null) btnLichSu.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnNapTien != null) btnNapTien.setStyle(SIDEBAR_INACTIVE_STYLE);
        if (btnQuanLyNguoiDung != null) btnQuanLyNguoiDung.setStyle(SIDEBAR_INACTIVE_STYLE);
    }

    private void applyCurrentUserSession() {
        User currentUser = UserSession.getInstance().getCurrentUser();
        if (currentUser == null) {
            setUserContext("Guest");
            setNodeVisible(btnDangSanPham, false);
            setAdminMenuVisible(false);
            return;
        }

        String username = currentUser.getUsername() != null ? currentUser.getUsername() : "User";
        String role = currentUser.getRoleDescription() != null ? currentUser.getRoleDescription().name() : "BIDDER";
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        boolean isSeller = "SELLER".equalsIgnoreCase(role);

        setUserContext(username);
        setAdminMenuVisible(isAdmin);
        setNodeVisible(btnDangSanPham, isSeller);
        setNodeVisible(btnLichSu, !isAdmin);
        setNodeVisible(btnNapTien, !isAdmin);

        if (lblMenuTitle != null) {
            lblMenuTitle.setText(isAdmin ? "MENU QUẢN TRỊ" : "MENU");
        }
        if (btnQuanLyNguoiDung != null) {
            btnQuanLyNguoiDung.setText(isAdmin ? "👤  Hồ sơ cá nhân" : "👤  Quản lý người dùng");
        }
        if (isSeller && btnNapTien != null) {
            btnNapTien.setText("💰  Ví & Nạp/Rút");
        }
    }

    private void setAdminMenuVisible(boolean isAdmin) {
        setNodeVisible(btnAdminSanPham, isAdmin);
        setNodeVisible(btnAdminNguoiDung, isAdmin);
        setNodeVisible(btnAdminPhienDauGia, isAdmin);
        setNodeVisible(btnAdminPheDuyet, isAdmin);
    }

    private void setNodeVisible(Button button, boolean visible) {
        if (button != null) {
            button.setVisible(visible);
            button.setManaged(visible);
        }
    }

    public void setUserContext(String username) {
        if (btnUserProfile != null && username != null && !username.isBlank()) {
            btnUserProfile.setText("👤 " + username);
        }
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
                long products = 0;
                long auctions = 0;
                long users = 0;

                ApiRequest req = new ApiRequest("GET_DASHBOARD_STATS", "{}");
                ApiResponse res = ApiClient.getInstance().request(req);
                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isBlank()) {
                    JsonObject obj = gson.fromJson(res.getData(), JsonObject.class);
                    if (obj != null) {
                        products = extractLong(obj, "totalProducts", "totalItems", "products");
                        auctions = extractLong(obj, "activeAuctions", "activeAuction", "totalAuctions", "openAuctions", "auctions");
                        users = extractLong(obj, "totalUsers", "userCount", "totalBidders", "totalMembers", "users");

                        if (products <= 0) {
                            products = extractLong(obj, "totalAuctions");
                        }
                    }
                }

                // Dự phòng: nếu server cũ chưa trả totalUsers thì lấy trực tiếp từ GET_ALL_USERS
                if (users <= 0) {
                    ApiResponse userRes = ApiClient.getInstance().request(new ApiRequest("GET_ALL_USERS", "{}"));
                    if (userRes != null && userRes.isSuccess() && userRes.getData() != null && !userRes.getData().isBlank()) {
                        JsonArray userArr = gson.fromJson(userRes.getData(), JsonArray.class);
                        if (userArr != null) {
                            users = userArr.size();
                        }
                    }
                }

                // Dự phòng: nếu activeAuctions vẫn bằng 0 thì lấy từ GET_OPEN_AUCTIONS
                if (auctions <= 0) {
                    ApiResponse aucRes = ApiClient.getInstance().request(new ApiRequest("GET_OPEN_AUCTIONS", "{}"));
                    if (aucRes != null && aucRes.isSuccess() && aucRes.getData() != null && !aucRes.getData().isBlank()) {
                        JsonArray aucArr = gson.fromJson(aucRes.getData(), JsonArray.class);
                        if (aucArr != null) {
                            auctions = aucArr.size();
                        }
                    }
                }

                final long fProducts = products;
                final long fAuctions = auctions;
                final long fUsers = users;
                Platform.runLater(() -> updateStats(fProducts, fAuctions, fUsers));
            } catch (Exception e) {
                System.err.println("[HomeController] Lỗi tải thống kê: " + e.getMessage());
            }
        });
    }

    private long extractLong(JsonObject obj, String... keys) {
        for (String key : keys) {
            if (obj.has(key) && !obj.get(key).isJsonNull()) {
                try {
                    return obj.get(key).getAsLong();
                } catch (Exception ignored) {
                }
            }
        }
        return 0;
    }

    @FXML
    private void handleNavHome(ActionEvent event) {
        loadDashboardStats();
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
        if (SceneNavigator.isCurrentUserAdmin()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Quản trị viên (Admin) không sử dụng chức năng nạp tiền!");
            return;
        }
        openMainWithTab(event, SceneNavigator.APP_NAME + " - Ví & Nạp/Rút",
                controller -> controller.openInitialTab(MainController.TAB_WALLET));
    }

    @FXML
    private void handleOpenProfile(ActionEvent event) {
        openMainWithTab(event, SceneNavigator.APP_NAME + " - Quản lý tài khoản",
                controller -> controller.openInitialTab(MainController.TAB_PROFILE));
    }

    @FXML
    private void handleAdminProducts(ActionEvent event) {
        SceneNavigator.openAdminTab(event, AdminController.TAB_PRODUCTS);
    }

    @FXML
    private void handleAdminUsers(ActionEvent event) {
        SceneNavigator.openAdminTab(event, AdminController.TAB_USERS);
    }

    @FXML
    private void handleAdminAuctions(ActionEvent event) {
        SceneNavigator.openAdminTab(event, AdminController.TAB_AUCTIONS);
    }

    @FXML
    private void handleAdminApproval(ActionEvent event) {
        SceneNavigator.openAdminTab(event, AdminController.TAB_APPROVAL);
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