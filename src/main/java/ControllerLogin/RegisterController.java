package ControllerLogin;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;

public class RegisterController {

    // Thêm 2 trường cấu hình server ở màn hình đăng ký
    @FXML
    private TextField hostField;

    @FXML
    private TextField portField;

    @FXML
    private TextField usernameField;

    @FXML
    private TextField emailField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private PasswordField confirmPasswordField;

    @FXML
    public void handleRegister(ActionEvent event) {
        String username = usernameField != null ? usernameField.getText().trim() : "";
        String email = emailField != null ? emailField.getText().trim() : "";
        String password = passwordField != null ? passwordField.getText().trim() : "";
        String confirmPassword = confirmPasswordField != null ? confirmPasswordField.getText().trim() : "";

        // Kiểm tra trống
        if (username.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            showAlert(AlertType.WARNING, "Cảnh báo", "Vui lòng điền đầy đủ tất cả các trường thông tin!");
            return;
        }

        // Kiểm tra mật khẩu khớp nhau
        if (!password.equals(confirmPassword)) {
            showAlert(AlertType.ERROR, "Lỗi đăng ký", "Mật khẩu xác nhận không khớp!");
            return;
        }

        // Thực hiện đăng ký vào bộ nhớ chung
        boolean success = UserManager.register(username, password);
        if (!success) {
            showAlert(AlertType.ERROR, "Lỗi đăng ký", "Tên đăng nhập này đã tồn tại, vui lòng chọn tên khác!");
            return;
        }

        // Đăng ký thành công -> Thông báo và chuyển về trang đăng nhập
        showAlert(AlertType.INFORMATION, "Thành công", "Đăng ký tài khoản thành công! Hãy đăng nhập lại.");
        switchToLogin(event);
    }
    @FXML
    public void handleBackToLogin(ActionEvent event) {
        switchToLogin(event);
    }

    private void switchToLogin(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/demo2/giaodiendangnhap.fxml"));
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showAlert(AlertType.ERROR, "Lỗi hệ thống", "Không thể quay lại màn hình đăng nhập: " + e.getMessage());
        }
    }

    private void showAlert(AlertType alertType, String title, String content) {
        Alert alert = new Alert(alertType);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}