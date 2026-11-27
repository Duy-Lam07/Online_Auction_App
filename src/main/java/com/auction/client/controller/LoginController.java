package com.auction.client.controller;

import com.auction.client.controller.temp.UserSession;
import com.auction.client.microservice.ServiceOperationException;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.auction.server.network.ClientSocket;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class LoginController {

    private static final String DEFAULT_SERVER_HOST = "localhost";
    private static final int DEFAULT_SERVER_PORT = 12345;

    // --- 2 KHUNG CHỨA ĐỂ BẬT/TẮT QUA LẠI ---
    @FXML private VBox loginPane;
    @FXML private VBox registerPane;

    // --- CẤU HÌNH SERVER TRÊN GIAO DIỆN ---
    @FXML private TextField hostField;
    @FXML private TextField portField;

    // --- CÁC Ô NHẬP BÊN ĐĂNG NHẬP ---
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;

    // --- CÁC Ô NHẬP BÊN ĐĂNG KÝ ---
    @FXML private TextField regUsernameField;
    @FXML private TextField regEmailField;
    @FXML private PasswordField regPasswordField;
    @FXML private PasswordField regConfirmPasswordField;
    @FXML private ComboBox<String> roleComboBox;

    private final Gson gson = new Gson();
    private String connectedHost = "";
    private int connectedPort = -1;

    @FXML
    public void initialize() {
        showError("");
        if (loginPane != null) loginPane.setVisible(true);
        if (registerPane != null) registerPane.setVisible(false);

        if (hostField != null) hostField.setPromptText(DEFAULT_SERVER_HOST);
        if (portField != null) portField.setPromptText(String.valueOf(DEFAULT_SERVER_PORT));

        if (roleComboBox != null) {
            roleComboBox.getItems().setAll("Bidder", "Seller");
        }
    }

    // ================= PHẦN XỬ LÝ ĐĂNG NHẬP =================

    @FXML
    public void handleLogin(ActionEvent event) {
        String username = usernameField != null ? usernameField.getText().trim() : "";
        String password = passwordField != null ? passwordField.getText().trim() : "";

        if (username.isEmpty() || password.isEmpty()) {
            showError("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu!");
            return;
        }

        String host = getServerHostInput();
        int port = getServerPortInput();
        if (port <= 0) {
            showError("Cổng (Port) Server không hợp lệ!");
            return;
        }

        showError("Đang kết nối tới " + host + ":" + port + "...");
        if (loginButton != null) loginButton.setDisable(true);

        new Thread(() -> {
            try {
                if (!ensureServerConnected(host, port)) {
                    Platform.runLater(() -> {
                        if (loginButton != null) loginButton.setDisable(false);
                        showError("Không kết nối được tới Server (" + host + ":" + port + "). Hãy chạy ServerApp trước!");
                    });
                    return;
                }

                JsonObject payload = new JsonObject();
                payload.addProperty("username", username);
                payload.addProperty("password", password);

                ApiRequest req = new ApiRequest("LOGIN", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    if (loginButton != null) loginButton.setDisable(false);

                    if (res != null && res.isSuccess()) {
                        showError("");
                        saveSessionFromResponse(res.getData(), username);
                        String role = UserSession.getRole();

                        if ("Admin".equalsIgnoreCase(role)) {
                            loadStage(event, "/com/auction/view/dau-gia.fxml", "AuctionUET - Quản trị Admin", true);
                        } else {
                            loadStage(event, "/com/auction/view/main.fxml", "AuctionUET - Khách Hàng", true);
                        }
                    } else {
                        showError(res != null && res.getMessage() != null
                                ? res.getMessage()
                                : "Tài khoản hoặc mật khẩu không chính xác!");
                    }
                });
            } catch (ServiceOperationException e) {
                Platform.runLater(() -> {
                    if (loginButton != null) loginButton.setDisable(false);
                    showError("Lỗi kết nối Server: " + e.getMessage());
                });
            }
        }).start();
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

        String host = getServerHostInput();
        int port = getServerPortInput();
        if (port <= 0) {
            showAlert(Alert.AlertType.ERROR, "Lỗi cấu hình", "Cổng (Port) Server không hợp lệ!");
            return;
        }

        new Thread(() -> {
            try {
                if (!ensureServerConnected(host, port)) {
                    Platform.runLater(() -> showAlert(
                            Alert.AlertType.ERROR,
                            "Lỗi mạng",
                            "Không kết nối được tới Server (" + host + ":" + port + "). Hãy chạy ServerApp trước!"
                    ));
                    return;
                }

                JsonObject payload = new JsonObject();
                payload.addProperty("username", username);
                payload.addProperty("password", password);
                payload.addProperty("role", role.toUpperCase());
                payload.addProperty("email", email);

                ApiRequest req = new ApiRequest("REGISTER", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    if (res != null && res.isSuccess()) {
                        clearRegisterForm();
                        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đăng ký tài khoản thành công! Vui lòng đăng nhập.");
                        handleBackToLogin(event);
                    } else {
                        String errMsg = (res != null && res.getMessage() != null)
                                ? res.getMessage()
                                : "Tài khoản đã tồn tại hoặc không thể đăng ký!";
                        showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", errMsg);
                    }
                });
            } catch (ServiceOperationException e) {
                Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi mạng", "Không thể kết nối Server: " + e.getMessage()));
            }
        }).start();
    }

    // ================= KẾT NỐI SOCKET =================

    private synchronized boolean ensureServerConnected(String host, int port) {
        ClientSocket socket = ClientSocket.getInstance();
        boolean needReconnect = connectedPort == -1
                || !host.equals(connectedHost)
                || port != connectedPort
                || !socket.isConnected();

        if (needReconnect) {
            ClientSocket.resetInstance();
            socket = ClientSocket.getInstance();
            socket.connect(host, port);
            if (socket.isConnected()) {
                connectedHost = host;
                connectedPort = port;
                return true;
            }
            connectedHost = "";
            connectedPort = -1;
            return false;
        }
        return true;
    }

    private String getServerHostInput() {
        if (hostField != null && !hostField.getText().trim().isEmpty()) {
            return hostField.getText().trim();
        }
        return DEFAULT_SERVER_HOST;
    }

    private int getServerPortInput() {
        if (portField != null && !portField.getText().trim().isEmpty()) {
            try {
                return Integer.parseInt(portField.getText().trim());
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return DEFAULT_SERVER_PORT;
    }

    private void saveSessionFromResponse(String jsonData, String fallbackUsername) {
        String role = "admin".equalsIgnoreCase(fallbackUsername) ? "Admin" : "Bidder";
        int userId = -1;
        String actualUsername = fallbackUsername;
        double balance = 0.0;

        try {
            if (jsonData != null && !jsonData.isEmpty()) {
                JsonObject obj = gson.fromJson(jsonData, JsonObject.class);
                if (obj != null) {
                    if (obj.has("userId") && !obj.get("userId").isJsonNull()) {
                        userId = obj.get("userId").getAsInt();
                    } else if (obj.has("id") && !obj.get("id").isJsonNull()) {
                        userId = obj.get("id").getAsInt();
                    }
                    if (obj.has("username") && !obj.get("username").isJsonNull()) {
                        actualUsername = obj.get("username").getAsString();
                    }
                    if (obj.has("role") && !obj.get("role").isJsonNull() && !"admin".equalsIgnoreCase(fallbackUsername)) {
                        role = obj.get("role").getAsString();
                    }
                    if (obj.has("balance") && !obj.get("balance").isJsonNull()) {
                        balance = obj.get("balance").getAsDouble();
                    }
                }
            }
        } catch (Exception ignored) {
        }

        UserSession.setSession(userId, actualUsername, role, balance);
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

    private void showError(String message) {
        if (errorLabel != null) errorLabel.setText(message);
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}