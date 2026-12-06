package com.auction.client.controller;

import com.auction.common.dto.AuctionSummary;
import com.auction.common.model.users.User;
import com.auction.client.session.UserSession;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class AdminController {

    public static final String TAB_PRODUCTS = "PRODUCTS";
    public static final String TAB_USERS = "USERS";
    public static final String TAB_AUCTIONS = "AUCTIONS";
    public static final String TAB_APPROVAL = "APPROVAL";

    @FXML private VBox contentArea;
    @FXML private Button btnTrangChu;
    @FXML private Button btnDanhSachDauGia;
    @FXML private Button btnSanPham;
    @FXML private Button btnNguoiDung;
    @FXML private Button btnPhienDauGia;
    @FXML private Button btnPheDuyetSanPham;
    @FXML private Button btnHoSoCaNhan;
    @FXML private Button btnUserProfile;

    @FXML private Label lblTongSanPham;
    @FXML private Label lblTongNguoiDung;
    @FXML private Label lblTongPhienDauGia;

    private String currentViewPath = "/com/auction/view/quanlynguoidung.fxml";
    private Button currentSelectedButton;
    private boolean initialTabRequested = false;
    private final Gson gson = new Gson();

    private static final String STYLE_NORMAL = SceneNavigator.SIDEBAR_INACTIVE_STYLE;
    private static final String STYLE_SELECTED = SceneNavigator.SIDEBAR_ACTIVE_STYLE;

    @FXML
    public void initialize() {
        User currentUser = UserSession.getInstance().getCurrentUser();
        boolean isAdmin = currentUser != null
                && currentUser.getRoleDescription() != null
                && "ADMIN".equalsIgnoreCase(currentUser.getRoleDescription().name());
        if (!isAdmin) {
            Platform.runLater(() -> {
                if (contentArea != null && contentArea.getScene() != null
                        && contentArea.getScene().getWindow() instanceof Stage stage) {
                    SceneNavigator.switchToFullScreen(
                            stage,
                            SceneNavigator.VIEW_HOME,
                            SceneNavigator.APP_NAME + " - Trang chủ",
                            null
                    );
                }
            });
            return;
        }

        if (btnTrangChu != null) {
            btnTrangChu.setOnAction(this::handleGoHome);
        }
        if (btnUserProfile != null) {
            String username = currentUser.getUsername() != null ? currentUser.getUsername() : "admin";
            btnUserProfile.setText("👤 " + username);
        }

        updateSidebarStats();
        Platform.runLater(() -> {
            if (!initialTabRequested) {
                showNguoiDung();
            }
        });
    }

    public void openInitialTab(String tabName) {
        initialTabRequested = true;
        if (TAB_PRODUCTS.equalsIgnoreCase(tabName)) {
            showSanPham();
        } else if (TAB_AUCTIONS.equalsIgnoreCase(tabName)) {
            showPhienDauGia();
        } else if (TAB_APPROVAL.equalsIgnoreCase(tabName)) {
            showPheDuyetSanPham();
        } else {
            showNguoiDung();
        }
    }

    @FXML
    public void handleGoHome(ActionEvent event) {
        SceneNavigator.switchToFullScreen(
                event,
                SceneNavigator.VIEW_HOME,
                SceneNavigator.APP_NAME + " - Trang chủ"
        );
    }

    @FXML
    public void showDanhSachDauGia(ActionEvent event) {
        SceneNavigator.<MainController>switchToFullScreen(
                event,
                SceneNavigator.VIEW_MAIN,
                SceneNavigator.APP_NAME + " - Danh sách đấu giá",
                controller -> controller.openInitialTab(MainController.TAB_AUCTIONS)
        );
    }

    @FXML
    public void handleOpenProfile(ActionEvent event) {
        SceneNavigator.<MainController>switchToFullScreen(
                event,
                SceneNavigator.VIEW_MAIN,
                SceneNavigator.APP_NAME + " - Hồ sơ cá nhân",
                controller -> controller.openInitialTab(MainController.TAB_PROFILE)
        );
    }

    public void updateSidebarStats() {
        CompletableFuture.runAsync(() -> {
            int totalProducts = 0;
            long activeAuctions = 0;
            long totalUsers = 0;

            try {
                ApiResponse auctionRes = ApiClient.getInstance().request(new ApiRequest("GET_ALL_AUCTIONS", "{}"));
                if (auctionRes != null && auctionRes.isSuccess() && auctionRes.getData() != null) {
                    Type listType = new TypeToken<List<AuctionSummary>>() {}.getType();
                    List<AuctionSummary> list = gson.fromJson(auctionRes.getData(), listType);
                    if (list != null) {
                        totalProducts = list.size();
                        LocalDateTime now = LocalDateTime.now();
                        activeAuctions = list.stream().filter(a -> {
                            String st = a.getStatus() != null ? a.getStatus() : "";
                            boolean isOpenStatus = "OPEN".equalsIgnoreCase(st) || "RUNNING".equalsIgnoreCase(st);
                            LocalDateTime end = parseDateTime(a.getEndTime());
                            return isOpenStatus && (end == null || end.isAfter(now));
                        }).count();
                    }
                }
            } catch (Exception ignored) {
            }

            try {
                ApiResponse userRes = ApiClient.getInstance().request(new ApiRequest("GET_ALL_USERS", "{}"));
                if (userRes != null && userRes.isSuccess() && userRes.getData() != null) {
                    JsonArray arr = gson.fromJson(userRes.getData(), JsonArray.class);
                    if (arr != null) {
                        for (JsonElement el : arr) {
                            if (!el.isJsonObject()) continue;
                            JsonObject obj = el.getAsJsonObject();
                            String role = obj.has("role") && !obj.get("role").isJsonNull()
                                    ? obj.get("role").getAsString() : "";
                            if (!"ADMIN".equalsIgnoreCase(role)) {
                                totalUsers++;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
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

    @FXML
    public void handleRefreshAll(ActionEvent event) {
        updateSidebarStats();
        if (currentViewPath != null) {
            hienThiGiaoDien(currentViewPath, currentSelectedButton);
        }
    }

    @FXML
    public void showSanPham() {
        updateSidebarStats();
        hienThiGiaoDien("/com/auction/view/quanlysanpham.fxml", btnSanPham);
    }

    @FXML
    public void showNguoiDung() {
        updateSidebarStats();
        hienThiGiaoDien("/com/auction/view/quanlynguoidung.fxml", btnNguoiDung);
    }

    @FXML
    public void showPhienDauGia() {
        updateSidebarStats();
        hienThiGiaoDien("/com/auction/view/quanlyphiendaugia.fxml", btnPhienDauGia);
    }

    @FXML
    public void showPheDuyetSanPham() {
        updateSidebarStats();
        hienThiGiaoDien("/com/auction/view/pheduyetsanpham.fxml", btnPheDuyetSanPham);
    }

    @FXML
    public void handleLogOut(ActionEvent event) {
        SceneNavigator.switchToLogin(event);
    }

    private void hienThiGiaoDien(String duongDan, Button nutDuocChon) {
        try {
            URL url = getClass().getResource(duongDan);
            if (url == null) {
                throw new IOException("Không tìm thấy file FXML: " + duongDan);
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent view = loader.load();

            if (view instanceof Region region) {
                region.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
                VBox.setVgrow(region, Priority.ALWAYS);
            }

            contentArea.getChildren().setAll(view);
            this.currentViewPath = duongDan;
            this.currentSelectedButton = nutDuocChon;

            if (btnTrangChu != null) btnTrangChu.setStyle(STYLE_NORMAL);
            if (btnDanhSachDauGia != null) btnDanhSachDauGia.setStyle(STYLE_NORMAL);
            if (btnSanPham != null) btnSanPham.setStyle(STYLE_NORMAL);
            if (btnNguoiDung != null) btnNguoiDung.setStyle(STYLE_NORMAL);
            if (btnPhienDauGia != null) btnPhienDauGia.setStyle(STYLE_NORMAL);
            if (btnPheDuyetSanPham != null) btnPheDuyetSanPham.setStyle(STYLE_NORMAL);
            if (btnHoSoCaNhan != null) btnHoSoCaNhan.setStyle(STYLE_NORMAL);

            if (nutDuocChon != null) {
                nutDuocChon.setStyle(STYLE_SELECTED);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("Lỗi khi tải giao diện: " + duongDan);
            e.printStackTrace();
        }
    }

    private LocalDateTime parseDateTime(String text) {
        if (text == null || text.isBlank()) return null;
        try {
            return LocalDateTime.parse(text.trim().replace(" ", "T"));
        } catch (Exception e) {
            return null;
        }
    }
}