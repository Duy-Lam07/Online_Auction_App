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

    // Khai báo các trường nhập liệu giao diện
    @FXML private TextField usernameField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private ComboBox<String> roleComboBox; // Khớp với fx:id trong file giaodiendangki.fxml

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Nạp danh sách lựa chọn vai trò vào ComboBox khi mở màn hình đăng ký
        if (roleComboBox != null) {
            roleComboBox.getItems().addAll("Bidder", "Seller");
            // Đặt mặc định nếu muốn: roleComboBox.setValue("Bidder");
        }
    }

    @FXML
    public void handleRegister(ActionEvent event) {
        String username = usernameField != null ? usernameField.getText().trim() : "";
        String email = emailField != null ? emailField.getText().trim() : "";
        String password = passwordField != null ? passwordField.getText().trim() : "";
        String confirmPassword = confirmPasswordField != null ? confirmPasswordField.getText().trim() : "";
        String role = roleComboBox != null ? roleComboBox.getValue() : null;

        // Kiểm tra dữ liệu đầu vào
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
        // (Lưu ý: Nếu UserManager của bạn hỗ trợ lưu role, hãy truyền thêm role vào hàm register)
        boolean success = UserManager.register(username, password);

        if (!success) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", "Tài khoản đã tồn tại! Vui lòng chọn tên khác.");
            return;
        }

        // Đăng ký thành công -> Thông báo và quay về trang đăng nhập
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đăng ký tài khoản thành công! Vui lòng đăng nhập lại.");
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
            showAlert(Alert.AlertType.ERROR, "Lỗi chuyển cảnh", "Không tìm thấy file FXML Đăng nhập!");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 900, 600));
            stage.setTitle("AuctionUET - Đăng nhập");
            stage.setResizable(false);
            stage.centerOnScreen();
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể nạp màn hình Đăng nhập!");
        }
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}