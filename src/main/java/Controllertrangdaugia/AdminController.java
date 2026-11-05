package Controllertrangdaugia;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class AdminController {

    @FXML
    private VBox contentArea;

    @FXML
    private Button btnSanPham;

    @FXML
    private Button btnNguoiDung;

    @FXML
    private Button btnPhienDauGia;

    @FXML
    private Button btnNapTien; // Đã thêm nút Nạp tiền khớp với FXML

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
        showSanPham();
    }

    @FXML
    public void showSanPham() {
        hienThiGiaoDien(
                "/trangdaugia/quanlysanpham.fxml",
                btnSanPham
        );
    }

    @FXML
    public void showNguoiDung() {
        hienThiGiaoDien(
                "/trangdaugia/quanlynguoidung.fxml",
                btnNguoiDung
        );
    }

    @FXML
    public void showPhienDauGia() {
        hienThiGiaoDien(
                "/trangdaugia/quanlyphiendaugia.fxml",
                btnPhienDauGia
        );
    }

    @FXML
    public void showNapTien() {
        hienThiGiaoDien(
                "/trangdaugia/naptien.fxml", // Ní tạo file fxml naptien tương ứng nếu có nhé
                btnNapTien
        );
    }

    /**
     * Xử lý sự kiện Đăng xuất quay về màn hình Login
     */
    @FXML
    public void handleLogOut(ActionEvent event) {
        try {
            URL url = getClass().getResource("/com/example/demo2/giaodiendangnhap.fxml");
            if (url == null) {
                System.err.println("Không tìm thấy file giao diện đăng nhập!");
                return;
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root, 900, 600);
            stage.setTitle("AuctionUET - Đăng nhập");
            stage.setScene(scene);
            stage.setResizable(false);
            stage.centerOnScreen();
            stage.show();

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void hienThiGiaoDien(String duongDan, Button nutDuocChon) {
        try {
            URL url = getClass().getResource(duongDan);

            if (url == null) {
                throw new IOException(
                        "Không tìm thấy file FXML: " + duongDan
                );
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent view = loader.load();

            if (view instanceof Region region) {
                region.setMaxSize(
                        Double.MAX_VALUE,
                        Double.MAX_VALUE
                );

                VBox.setVgrow(region, Priority.ALWAYS);
            }

            // Thay giao diện cũ bằng giao diện mới
            contentArea.getChildren().setAll(view);

            // Đưa tất cả các nút về trạng thái bình thường
            if (btnSanPham != null) btnSanPham.setStyle(STYLE_NORMAL);
            if (btnNguoiDung != null) btnNguoiDung.setStyle(STYLE_NORMAL);
            if (btnPhienDauGia != null) btnPhienDauGia.setStyle(STYLE_NORMAL);
            if (btnNapTien != null) btnNapTien.setStyle(STYLE_NORMAL);

            // Đổi màu nút đang được chọn
            if (nutDuocChon != null) {
                nutDuocChon.setStyle(STYLE_SELECTED);
            }

        } catch (IOException | RuntimeException e) {
            System.err.println(
                    "Lỗi khi tải giao diện: " + duongDan
            );
            e.printStackTrace();
        }
    }
}