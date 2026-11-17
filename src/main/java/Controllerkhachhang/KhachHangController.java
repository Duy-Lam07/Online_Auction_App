package Controllerkhachhang;

import ControllerLogin.UserSession;
import ControllerLogin.UserManager;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.ResourceBundle;

public class KhachHangController implements Initializable {

    @FXML private BorderPane mainLayout;
    @FXML private VBox contentArea;

    // Nút hiển thị Vai trò + Tên tài khoản ở góc phải trên cùng
    @FXML private Button accButton;

    // Các nút Menu bên trái
    @FXML private Button btnDanhSachDauGia;
    @FXML private Button btnDangSanPham;
    @FXML private Button btnLichSu;
    @FXML private Button btnNapTien;
    @FXML private Button btnLogout;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // --- 1. HIỂN THỊ VAI TRÒ VÀ TÊN TÀI KHOẢN LÊN NÚT ACC ---
        String role = UserSession.getRole();       // Lấy "Seller" hoặc "Bidder"
        String username = UserSession.getUsername();// Lấy tên tài khoản

        if (role != null && username != null) {
            accButton.setText(role + " - " + username);
            UserManager.setCurrentUser(username);
        } else {
            accButton.setText("Guest");
        }

        // Mặc định load trang danh sách đấu giá khi mở màn hình chính
        showDanhSachDauGia();
    }

    // --- 2. CÁC HÀM ĐIỀU HƯỚNG MENU & ĐỔI MÀU NÚT ACTIVE ---

    @FXML
    public void showDanhSachDauGia(ActionEvent event) {
        showDanhSachDauGia();
    }

    public void showDanhSachDauGia() {
        setActiveButton(btnDanhSachDauGia);
        loadPageWithFallback("DanhSachDauGia.fxml", "danhsachdaugia.fxml", "dau-gia.fxml");
    }

    @FXML
    public void handleDangSanPham(ActionEvent event) {
        setActiveButton(btnDangSanPham);
        loadPageWithFallback("DangSanPham.fxml", "dangsanpham.fxml", "SellerDashboard.fxml", "sellerdashboard.fxml");
    }

    @FXML
    public void showLichSu(ActionEvent event) {
        setActiveButton(btnLichSu);
        loadPageWithFallback("LichSuDauGia.fxml", "lichsudaugia.fxml", "LichSuDauGia.fxml");
    }

    @FXML
    public void showNapTien(ActionEvent event) {
        setActiveButton(btnNapTien);
        // Load trang giao diện ví tiền ban đầu (sodutaikhoan.fxml)
        loadPageWithFallback("sodutaikhoan.fxml", "SoDuTaiKhoan.fxml");
    }

    // Hàm đổi màu nền nút đang chọn thành màu xanh lá nổi bật
    private void setActiveButton(Button selectedButton) {
        String defaultStyle = "-fx-background-color: #172033; -fx-text-fill: #cbd5e1; -fx-cursor: hand;";
        String activeStyle  = "-fx-background-color: #10b981; -fx-text-fill: white; -fx-cursor: hand; -fx-font-weight: bold;";

        if (btnDanhSachDauGia != null) btnDanhSachDauGia.setStyle(defaultStyle);
        if (btnDangSanPham != null) btnDangSanPham.setStyle(defaultStyle);
        if (btnLichSu != null) btnLichSu.setStyle(defaultStyle);
        if (btnNapTien != null) btnNapTien.setStyle(defaultStyle);

        if (selectedButton != null) {
            selectedButton.setStyle(activeStyle);
        }
    }

    // --- 3. XỬ LÝ ĐĂNG XUẤT ---
    @FXML
    public void handleLogOut(ActionEvent event) {
        UserSession.clearSession();
        UserManager.setCurrentUser(null);

        try {
            URL url = getClass().getResource("/com/example/demo2/giaodiendangnhap.fxml");
            if (url == null) {
                url = getClass().getResource("/ControllerLogin/Login.fxml");
            }

            Parent root = FXMLLoader.load(url);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 900, 600));
            stage.setTitle("AuctionUET - Đăng nhập");
            stage.setResizable(false);
            stage.centerOnScreen();
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // --- 4. HÀM LOAD TRANG CON VÀ BIND KÍCH THƯỚC TRẦN MÀN HÌNH ---
    private void loadPageWithFallback(String... fxmlFileNames) {
        try {
            if (UserSession.getUsername() != null) {
                UserManager.setCurrentUser(UserSession.getUsername());
            }

            URL fileUrl = null;
            for (String fileName : fxmlFileNames) {
                fileUrl = getClass().getResource("/Controllerkhachhang/" + fileName);
                if (fileUrl == null) fileUrl = getClass().getResource("/Manhinhchinhdaugiasanpham/" + fileName);
                if (fileUrl == null) fileUrl = getClass().getResource("/Controllertrangdaugia/" + fileName);
                if (fileUrl == null) fileUrl = getClass().getResource("/com/example/demo2/" + fileName);
                if (fileUrl == null) fileUrl = getClass().getResource("/" + fileName);

                if (fileUrl != null) break;
            }

            if (fileUrl != null) {
                Parent page = FXMLLoader.load(fileUrl);

                if (page instanceof Region) {
                    Region region = (Region) page;
                    region.prefWidthProperty().bind(contentArea.widthProperty());
                    region.prefHeightProperty().bind(contentArea.heightProperty());
                    region.setMaxWidth(Double.MAX_VALUE);
                    region.setMaxHeight(Double.MAX_VALUE);
                }
                VBox.setVgrow(page, Priority.ALWAYS);

                contentArea.getChildren().clear();
                contentArea.getChildren().setAll(page);
            } else {
                System.out.println("Không tìm thấy file FXML cho chức năng này!");
            }
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }
}