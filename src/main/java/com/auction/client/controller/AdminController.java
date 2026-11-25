package com.auction.client.controller;

import com.auction.client.controller.temp.Product;
import com.auction.client.controller.temp.ProductManager;
import com.auction.client.controller.temp.UserManager;
import com.auction.client.controller.temp.UserSession;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDateTime;

public class AdminController {

    @FXML private VBox contentArea;
    @FXML private Button btnSanPham;
    @FXML private Button btnNguoiDung;
    @FXML private Button btnPhienDauGia;
    @FXML private Button btnNapTien;

    // 3 Label thống kê ở góc dưới bên trái sidebar
    @FXML private Label lblTongSanPham;
    @FXML private Label lblTongNguoiDung;
    @FXML private Label lblTongPhienDauGia;

    private String currentViewPath = "/com/auction/view/quanlynguoidung.fxml";
    private Button currentSelectedButton;

    private static final String STYLE_NORMAL =
            "-fx-background-color: #172033;" +
                    "-fx-text-fill: #cbd5e1;" +
                    "-fx-background-radius: 6px;" +
                    "-fx-cursor: hand;";

    private static final String STYLE_SELECTED =
            "-fx-background-color: #2196F3;" +
                    "-fx-text-fill: white;" +
                    "-fx-background-radius: 6px;" +
                    "-fx-cursor: hand;";

    @FXML
    public void initialize() {
        updateSidebarStats();
        showNguoiDung();
    }

    /**
     * Cập nhật 3 chỉ số tổng hợp ở góc dưới bên trái:
     * 1. Sản phẩm: Tổng số sản phẩm đã tạo
     * 2. Người dùng: Số tài khoản đã tạo ngoài admin
     * 3. Phiên đấu giá: Số sản phẩm vẫn còn hạn
     */
    public void updateSidebarStats() {
        ObservableList<Product> allProducts = ProductManager.getInstance().getLiveProducts();
        int totalProducts = (allProducts != null) ? allProducts.size() : 0;

        LocalDateTime now = LocalDateTime.now();
        long activeAuctions = 0;
        if (allProducts != null) {
            activeAuctions = allProducts.stream()
                    .filter(p -> p.getEndDateTime() != null && p.getEndDateTime().isAfter(now))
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
    public void showNapTien() {
        updateSidebarStats();
        hienThiGiaoDien("/com/auction/view/naptien.fxml", btnNapTien);
    }

    @FXML
    public void handleLogOut(ActionEvent event) {
        UserSession.clearSession();
        UserManager.setCurrentUser(null);

        try {
            URL url = getClass().getResource("/com/auction/view/login.fxml");
            if (url == null) {
                url = getClass().getResource("/ControllerLogin/Login.fxml");
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();

            stage.setFullScreen(false);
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

            if (btnSanPham != null) btnSanPham.setStyle(STYLE_NORMAL);
            if (btnNguoiDung != null) btnNguoiDung.setStyle(STYLE_NORMAL);
            if (btnPhienDauGia != null) btnPhienDauGia.setStyle(STYLE_NORMAL);
            if (btnNapTien != null) btnNapTien.setStyle(STYLE_NORMAL);

            if (nutDuocChon != null) {
                nutDuocChon.setStyle(STYLE_SELECTED);
            }

        } catch (IOException | RuntimeException e) {
            System.err.println("Lỗi khi tải giao diện: " + duongDan);
            e.printStackTrace();
        }
    }
}