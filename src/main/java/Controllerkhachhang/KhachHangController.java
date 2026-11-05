package Controllerkhachhang;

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

public class KhachHangController {

    @FXML private VBox contentArea;
    @FXML private Button btnDanhSachDauGia;
    @FXML private Button btnDangSanPham;
    @FXML private Button btnLichSu;
    @FXML private Button btnNapTien;

    private static final String STYLE_NORMAL =
            "-fx-background-color: #172033; -fx-text-fill: #cbd5e1; -fx-background-radius: 6px; -fx-cursor: hand;";
    private static final String STYLE_SELECTED =
            "-fx-background-color: #38bdf8; -fx-text-fill: #0f172a; -fx-font-weight: bold; -fx-background-radius: 6px; -fx-cursor: hand;";

    @FXML
    public void initialize() {
        showDanhSachDauGia();
    }

    @FXML
    public void showDanhSachDauGia() {
        hienThiGiaoDien("/Manhinhchinhdaugiasanpham/danhsachdaugia.fxml", btnDanhSachDauGia);
    }

    @FXML
    public void showNguoiDung() {
        hienThiGiaoDien("/Manhinhchinhdaugiasanpham/quanlynguoidung.fxml", btnDangSanPham);
    }

    @FXML
    public void showLichSu() {
        hienThiGiaoDien("/Manhinhchinhdaugiasanpham/Lichsudaugia.fxml", btnLichSu);
    }

    @FXML
    public void showNapTien() {
        // 👉 Đổi từ naptienvaotaikhoan.fxml sang Sodutaikhoan.fxml
        hienThiGiaoDien("/Manhinhchinhdaugiasanpham/Sodutaikhoan.fxml", btnNapTien);
    }

    @FXML
    public void handleLogOut(ActionEvent event) {
        try {
            URL url = getClass().getResource("/com/example/demo2/giaodiendangnhap.fxml");
            if (url == null) return;

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root, 900, 600); // Màn hình đăng nhập giữ kích thước chuẩn nhỏ gọn
            stage.setScene(scene);
            stage.setMaximized(false); // Tắt phóng to ở màn hình đăng nhập
            stage.centerOnScreen();
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    @FXML
    public void handleDangSanPham(ActionEvent event) {
        try {
            URL url = getClass().getResource("/Manhinhchinhdaugiasanpham/sellerdashboard.fxml");
            if (url == null) {
                System.err.println("Không tìm thấy file sellerdashboard.fxml");
                return;
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root);

            if (root instanceof javafx.scene.layout.Region region) {
                region.prefWidthProperty().bind(scene.widthProperty());
                region.prefHeightProperty().bind(scene.heightProperty());
            }

            stage.setScene(scene);
            stage.setTitle("AuctionUET - Đăng & Quản lý sản phẩm");
            stage.setMaximized(true);
            stage.show();

        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    private void hienThiGiaoDien(String duongDan, Button nutDuocChon) {
        try {
            URL url = getClass().getResource(duongDan);
            if (url == null) return;

            FXMLLoader loader = new FXMLLoader(url);
            Parent view = loader.load();

            if (view instanceof Region region) {
                region.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
                VBox.setVgrow(region, Priority.ALWAYS);
            }

            contentArea.getChildren().setAll(view);

            if (btnDanhSachDauGia != null) btnDanhSachDauGia.setStyle(STYLE_NORMAL);
            if (btnDangSanPham != null) btnDangSanPham.setStyle(STYLE_NORMAL);
            if (btnLichSu != null) btnLichSu.setStyle(STYLE_NORMAL);
            if (btnNapTien != null) btnNapTien.setStyle(STYLE_NORMAL);
            if (nutDuocChon != null) nutDuocChon.setStyle(STYLE_SELECTED);

        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
        }
    }
}