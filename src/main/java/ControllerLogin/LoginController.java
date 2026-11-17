package ControllerLogin;

import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.fxml.FXML; // <-- Đảm bảo có dòng này (f và m viết thường)
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private TextField txtUsername;

    @FXML private PasswordField passwordField;
    @FXML private PasswordField txtPassword;

    @FXML private Label errorLabel;
    @FXML private Label lblError;

    @FXML
    public void initialize() {
        showError("");
    }

    @FXML
    public void handleLogin(ActionEvent event) {
        String username = getUsernameInput();
        String password = getPasswordInput();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu!");
            return;
        }

        boolean isValid = UserManager.checkLogin(username, password);

        if (!isValid) {
            showError("Tài khoản hoặc mật khẩu không chính xác!");
            return;
        }

        showError("");

        // --- LẤY VAI TRÒ VÀ LƯU VÀO PHIÊN ĐĂNG NHẬP (USER SESSION) ---
        String role = "admin".equalsIgnoreCase(username) ? "Admin" : UserManager.getRole(username);
        if (role == null || role.trim().isEmpty()) {
            role = "Bidder"; // Mặc định nếu không tìm thấy
        }

        // Lưu thông tin phiên đăng nhập
        UserSession.setSession(username, role);

        // ĐỒNG BỘ TÀI KHOẢN ĐĂNG NHẬP HIỆN TẠI VÀO USERMANAGER
        UserManager.setCurrentUser(username);

        // PHÂN QUYỀN ĐĂNG NHẬP & BẬT FULLSCREEN
        if ("admin".equalsIgnoreCase(username)) {
            loadStage(event, "/trangdaugia/dau-gia.fxml", "AuctionUET - Quản trị Admin", true);
        } else {
            loadStage(event, "/Manhinhchinhdaugiasanpham/Mainmenu.fxml", "AuctionUET - Khách Hàng", true);
        }
    }

    private void loadStage(ActionEvent event, String fxmlPath, String title, boolean maximized) {
        try {
            URL url = getClass().getResource(fxmlPath);
            if (url == null) {
                showError("Không tìm thấy file FXML: " + fxmlPath);
                return;
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle(title);

            // 1. Hiển thị stage lên màn hình trước tiên
            stage.show();

            // 2. Sau đó mới xử lý trạng thái phóng to hoặc căn giữa
            if (maximized) {
                stage.setMaximized(true);
            } else {
                stage.setResizable(false);
                stage.setMaximized(false);
                stage.centerOnScreen();
            }

        } catch (IOException e) {
            e.printStackTrace();
            showError("Lỗi không thể tải giao diện màn hình chính!");
        }
    }

    // XỬ LÝ NÚT/LINK ĐĂNG KÝ
    @FXML
    public void handleSwitchToRegister(Event event) {
        showError("");

        String[] possiblePaths = {
                "/com/example/demo2/giaodiendangki.fxml",
                "/com/example/demo2/giaodiendangky.fxml",
                "/ControllerLogin/Register.fxml",
                "/giaodiendangki.fxml"
        };

        URL url = null;
        for (String path : possiblePaths) {
            url = getClass().getResource(path);
            if (url != null) break;
        }

        if (url == null) {
            showError("Không tìm thấy file FXML Đăng ký (giaodiendangki.fxml)!");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 900, 600));
            stage.setTitle("AuctionUET - Đăng ký tài khoản");
            stage.setResizable(false);
            stage.setMaximized(false);
            stage.centerOnScreen();
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showError("Lỗi không thể nạp màn hình Đăng ký!");
        }
    }

    private String getUsernameInput() {
        if (usernameField != null && !usernameField.getText().trim().isEmpty()) return usernameField.getText().trim();
        if (txtUsername != null && !txtUsername.getText().trim().isEmpty()) return txtUsername.getText().trim();
        return "";
    }

    private String getPasswordInput() {
        if (passwordField != null && !passwordField.getText().trim().isEmpty()) return passwordField.getText().trim();
        if (txtPassword != null && !txtPassword.getText().trim().isEmpty()) return txtPassword.getText().trim();
        return "";
    }

    private void showError(String message) {
        if (errorLabel != null) errorLabel.setText(message);
        if (lblError != null) lblError.setText(message);
    }
}