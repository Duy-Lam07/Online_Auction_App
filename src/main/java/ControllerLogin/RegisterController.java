package ControllerLogin;

import javafx.event.Event;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.net.URL;
import java.util.ResourceBundle;

public class RegisterController implements Initializable {

    // --- KHAI BÁO CÁC THÀNH PHẦN GIAO DIỆN (Đã gom gọn, không bị trùng) ---
    @FXML private TextField usernameField;
    @FXML private TextField txtUsername;
    @FXML private TextField emailField;

    @FXML private PasswordField passwordField;
    @FXML private PasswordField txtPassword;

    @FXML private PasswordField confirmPasswordField;
    @FXML private PasswordField txtConfirmPassword;

    @FXML private ComboBox<String> roleComboBox; // Khớp với fx:id trong file FXML

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Nạp danh sách lựa chọn vào ComboBox khi mở màn hình đăng ký
        if (roleComboBox != null) {
            roleComboBox.getItems().addAll("Bidder", "Seller");
        }
    }

    @FXML
    public void handleRegister(ActionEvent event) {
        String username = getUsernameInput();
        String password = getPasswordInput();
        String confirmPassword = getConfirmPasswordInput();
        String role = roleComboBox != null ? roleComboBox.getValue() : null;

        // Kiểm tra thông tin bắt buộc
        if (username.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", "Vui lòng điền đầy đủ tên đăng nhập và mật khẩu!");
            return;
        }

        if (!password.equals(confirmPassword)) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", "Mật khẩu xác nhận không trùng khớp!");
            return;
        }

        if (role == null || role.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", "Vui lòng chọn vai trò (Bidder hoặc Seller)!");
            return;
        }

        // Thực hiện đăng ký tài khoản qua UserManager
        // Lưu ý: Nếu lớp UserManager của bạn hỗ trợ lưu role, bạn hãy truyền thêm role vào đây
        // (Ví dụ: boolean success = UserManager.register(username, password, role);)
        boolean success = UserManager.register(username, password);

        if (!success) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", "Tài khoản đã tồn tại! Vui lòng chọn tên khác.");
            return;
        }

        // Đăng ký thành công -> Thông báo và quay về trang đăng nhập
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đăng ký tài khoản thành công! Bạn sẽ được chuyển về màn hình đăng nhập.");
        switchToLogin(event);
    }

    // Xử lý khi bấm nút / link "Quay lại đăng nhập"
    @FXML
    public void handleBackToLogin(Event event) {
        switchToLogin(event);
    }

    private void switchToLogin(Event event) {
        String[] possiblePaths = {
                "/com/example/demo2/giaodiendangnhap.fxml",
                "/ControllerLogin/Login.fxml",
                "/com/example/demo2/Login.fxml",
                "/giaodiendangnhap.fxml",
                "/Login.fxml"
        };

        URL url = null;
        for (String path : possiblePaths) {
            url = getClass().getResource(path);
            if (url != null) break;
        }

        if (url == null) {
            showAlert(Alert.AlertType.ERROR, "Lỗi chuyển cảnh", "Không tìm thấy file FXML Đăng nhập (giaodiendangnhap.fxml)!");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 900, 600));
            stage.setTitle("AuctionUET - Đăng nhập");
            stage.setResizable(false);
            stage.setMaximized(false);
            stage.centerOnScreen();
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể nạp màn hình Đăng nhập!");
        }
    }

    // --- HÀM HỖ TRỢ ĐỌC DỮ LIỆU AN TOÀN ---
    private String getUsernameInput() {
        if (usernameField != null && !usernameField.getText().trim().isEmpty()) return usernameField.getText().trim();
        if (txtUsername != null && !txtUsername.getText().trim().isEmpty()) return txtUsername.getText().trim();
        if (usernameField != null) return usernameField.getText().trim();
        if (txtUsername != null) return txtUsername.getText().trim();
        return "";
    }

    private String getPasswordInput() {
        if (passwordField != null && !passwordField.getText().trim().isEmpty()) return passwordField.getText().trim();
        if (txtPassword != null && !txtPassword.getText().trim().isEmpty()) return txtPassword.getText().trim();
        if (passwordField != null) return passwordField.getText().trim();
        if (txtPassword != null) return txtPassword.getText().trim();
        return "";
    }

    private String getConfirmPasswordInput() {
        if (confirmPasswordField != null && !confirmPasswordField.getText().trim().isEmpty()) return confirmPasswordField.getText().trim();
        if (txtConfirmPassword != null && !txtConfirmPassword.getText().trim().isEmpty()) return txtConfirmPassword.getText().trim();
        if (confirmPasswordField != null) return confirmPasswordField.getText().trim();
        if (txtConfirmPassword != null) return txtConfirmPassword.getText().trim();
        return "";
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}