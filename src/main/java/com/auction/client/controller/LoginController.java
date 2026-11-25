package com.auction.client.controller;

import com.auction.client.controller.temp.UserManager;
import com.auction.client.controller.temp.UserSession;

import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class LoginController {

    // --- 2 KHUNG CHỨA ĐỂ BẬT/TẮT QUA LẠI ---
    @FXML private Pane loginPane;
    @FXML private Pane registerPane;

    // --- CÁC Ô NHẬP BÊN ĐĂNG NHẬP ---
    @FXML private TextField usernameField;
    @FXML private TextField txtUsername;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField txtPassword;
    @FXML private Label errorLabel;
    @FXML private Label lblError;

    // --- CÁC Ô NHẬP BÊN ĐĂNG KÝ ---
    @FXML private TextField regUsernameField;
    @FXML private TextField regEmailField;
    @FXML private PasswordField regPasswordField;
    @FXML private PasswordField regConfirmPasswordField;
    @FXML private ComboBox<String> roleComboBox;

    @FXML
    public void initialize() {
        showError("");
        if (loginPane != null) loginPane.setVisible(true);
        if (registerPane != null) registerPane.setVisible(false);

        if (roleComboBox != null) {
            roleComboBox.getItems().setAll("Bidder", "Seller");
        }
    }

    // ================= PHẦN XỬ LÝ ĐĂNG NHẬP =================

    @FXML
    public void handleLogin(ActionEvent event) {
        String username = getUsernameInput();
        String password = getPasswordInput();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu!");
            return;
        }

        if (!UserManager.checkLogin(username, password)) {
            showError("Tài khoản hoặc mật khẩu không chính xác!");
            return;
        }

        showError("");

        String role = "admin".equalsIgnoreCase(username) ? "Admin" : UserManager.getRole(username);
        if (role == null || role.trim().isEmpty()) {
            role = "Bidder";
        }

        UserSession.setSession(username, role);
        UserManager.setCurrentUser(username);

        if ("admin".equalsIgnoreCase(username)) {
            loadStage(event, "/com/auction/view/dau-gia.fxml", "AuctionUET - Quản trị Admin", true);
        } else {
            loadStage(event, "/com/auction/view/main.fxml", "AuctionUET - Khách Hàng", true);
        }
    }

    // ================= PHẦN XỬ LÝ ĐĂNG KÝ =================

    @FXML
    public void handleRegister(ActionEvent event) {
        String username = regUsernameField != null ? regUsernameField.getText().trim() : "";
        String email = regEmailField != null ? regEmailField.getText().trim() : "";
        String password = regPasswordField != null ? regPasswordField.getText().trim() : "";
        String confirmPassword = regConfirmPasswordField != null ? regConfirmPasswordField.getText().trim() : "";
        String role = roleComboBox != null ? roleComboBox.getValue() : null;

        if (username.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", "Vui lòng điền đầy đủ tên đăng nhập và mật khẩu!");
            return;
        }

        if (password.length() < 4) {
            showAlert(Alert.AlertType.WARNING, "Mật khẩu yếu", "Mật khẩu phải có ít nhất 4 ký tự!");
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

        boolean success = UserManager.register(username, password, role, email);
        if (!success) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", "Tài khoản đã tồn tại! Vui lòng chọn tên khác.");
            return;
        }

        clearRegisterForm();
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đăng ký tài khoản thành công! Vui lòng đăng nhập.");
        handleBackToLogin(event);
    }

    private void clearRegisterForm() {
        if (regUsernameField != null) regUsernameField.clear();
        if (regEmailField != null) regEmailField.clear();
        if (regPasswordField != null) regPasswordField.clear();
        if (regConfirmPasswordField != null) regConfirmPasswordField.clear();
        if (roleComboBox != null) roleComboBox.getSelectionModel().clearSelection();
    }

    // ================= CHUYỂN ĐỔI QUA LẠI GIỮA 2 KHUNG =================

    @FXML
    public void handleSwitchToRegister(Event event) {
        showError("");
        if (loginPane != null) loginPane.setVisible(false);
        if (registerPane != null) registerPane.setVisible(true);
    }

    @FXML
    public void handleBackToLogin(Event event) {
        showError("");
        if (registerPane != null) registerPane.setVisible(false);
        if (loginPane != null) loginPane.setVisible(true);
    }

    // ================= CÁC HÀM HỖ TRỢ =================

    private void loadStage(ActionEvent event, String fxmlPath, String title, boolean maximized) {
        try {
            URL url = getClass().getResource(fxmlPath);
            if (url == null) {
                showError("Không tìm thấy file FXML: " + fxmlPath);
                return;
            }

            Parent root = FXMLLoader.load(url);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setTitle(title);

            if (maximized) {
                stage.setResizable(true);
                stage.setScene(new Scene(root));
                stage.setMaximized(false);
                stage.setMaximized(true);
            } else {
                stage.setMaximized(false);
                stage.setResizable(true);
                stage.setScene(new Scene(root, 900, 600));
                stage.centerOnScreen();
                stage.setResizable(false);
            }
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showError("Lỗi không thể tải giao diện màn hình chính!");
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

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}