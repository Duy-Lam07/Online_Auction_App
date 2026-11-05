package ControllerLogin;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    @FXML
    public void initialize() {
        if (errorLabel != null) {
            errorLabel.setText("");
        }
    }

    @FXML
    public void handleLogin(ActionEvent event) {
        String username = usernameField != null ? usernameField.getText().trim() : "";
        String password = passwordField != null ? passwordField.getText().trim() : "";

        if (username.isEmpty() || password.isEmpty()) {
            if (errorLabel != null) {
                errorLabel.setText("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu!");
            }
            return;
        }

        boolean isValid = UserManager.checkLogin(username, password);

        if (!isValid) {
            if (errorLabel != null) {
                errorLabel.setText("Tài khoản hoặc mật khẩu không chính xác!");
            }
            return;
        }

        if (errorLabel != null) {
            errorLabel.setText("");
        }

        // PHÂN QUYỀN ĐĂNG NHẬP & BẬT FULLSCREEN (truyền tham số true ở cuối)
        if (username.equals("admin")) {
            loadStage(event, "/trangdaugia/dau-gia.fxml", "AuctionUET - Quản trị Admin", true);
        } else {
            // 👉 Chuyển sang Mainmenu của khách hàng và BẬT PHÓNG TO TOÀN MÀN HÌNH (true)
            loadStage(event, "/Manhinhchinhdaugiasanpham/Mainmenu.fxml", "AuctionUET - Khách Hàng", true);
        }
    }

    private void loadStage(ActionEvent event, String fxmlPath, String title, boolean maximized) {
        try {
            URL url = getClass().getResource(fxmlPath);
            if (url == null) {
                System.err.println("Không tìm thấy file FXML: " + fxmlPath);
                return;
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root); // Không đặt kích thước cứng để giao diện tự co giãn
            stage.setScene(scene);
            stage.setTitle(title);

            // Ép cửa sổ phóng to tối đa
            stage.setMaximized(maximized);
            stage.centerOnScreen();
            stage.show();

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void handleSwitchToRegister(MouseEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/demo2/giaodiendangki.fxml"));
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 900, 600));
            stage.setTitle("AuctionUET - Đăng ký tài khoản");
            stage.setResizable(false);
            stage.setMaximized(false); // Màn đăng ký giữ nguyên nhỏ gọn
            stage.centerOnScreen();
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}