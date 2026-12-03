// src/main/java/com/auction/client/controller/LoginController.java
package com.auction.client.controller;

import com.auction.client.microservice.ServiceOperationException;
import com.auction.client.session.UserSession;
import com.auction.common.model.users.Admin;
import com.auction.common.model.users.Bidder;
import com.auction.common.model.users.Seller;
import com.auction.common.model.users.User;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.auction.server.network.ClientSocket;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import javafx.concurrent.Task;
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
    private static final int DEFAULT_SERVER_PORT = 8888;
    private static final String EMAIL_REGEX = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    @FXML private VBox loginPane;
    @FXML private VBox registerPane;

    @FXML private TextField hostField;
    @FXML private TextField portField;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;
    @FXML private Button registerButton;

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
        updateDefaultActionButtons(true);

        if (hostField != null) hostField.setPromptText(DEFAULT_SERVER_HOST);
        if (portField != null) portField.setPromptText(String.valueOf(DEFAULT_SERVER_PORT));

        if (roleComboBox != null) {
            roleComboBox.getItems().setAll("Bidder", "Seller");
        }

        if (registerPane != null) {
            SceneNavigator.bindEscapeAction(registerPane, () -> {
                if (registerPane.isVisible()) {
                    handleBackToLogin(null);
                }
            });
        }
    }

    private void updateDefaultActionButtons(boolean isLoginActive) {
        if (loginButton != null) loginButton.setDefaultButton(isLoginActive);
        if (registerButton != null) registerButton.setDefaultButton(!isLoginActive);
    }

    @FXML
    public void handleLogin(ActionEvent event) {
        String username = usernameField != null ? usernameField.getText().trim() : "";
        String password = passwordField != null ? passwordField.getText() : "";

        if (username.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng nhập đầy đủ thông tin!");
            return;
        }

        String host = getServerHostInput();
        int port = getServerPortInput();
        if (port <= 0) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Cổng (Port) Server không hợp lệ!");
            return;
        }

        setLoginButtonDisabled(true);
        showError("Đang kết nối tới " + host + ":" + port + "...");

        Task<ApiResponse> loginTask = new Task<>() {
            @Override
            protected ApiResponse call() throws Exception {
                if (!ensureServerConnected(host, port)) {
                    throw new IOException("Không thể kết nối đến máy chủ (" + host + ":" + port + ")!");
                }

                JsonObject payload = new JsonObject();
                payload.addProperty("username", username);
                payload.addProperty("password", password);

                ApiRequest req = new ApiRequest("LOGIN", gson.toJson(payload));
                return ApiClient.getInstance().request(req);
            }
        };

        loginTask.setOnSucceeded(e -> {
            setLoginButtonDisabled(false);
            ApiResponse res = loginTask.getValue();

            if (res == null || !res.isSuccess()) {
                String msg = (res != null && res.getMessage() != null && !res.getMessage().isBlank())
                        ? res.getMessage()
                        : "Sai tài khoản hoặc mật khẩu!";
                showError(msg);
                showAlert(Alert.AlertType.ERROR, "Lỗi đăng nhập", msg);
                return;
            }

            showError("");
            User loggedInUser = buildUserFromResponse(res.getData(), username, password);
            UserSession.getInstance().setCurrentUser(loggedInUser);

            if (loggedInUser instanceof Admin) {
                loadStage(event, "/com/auction/view/dau-gia.fxml", "AuctionUET - Quản trị Admin", true);
            } else {
                loadStage(event, "/com/auction/view/main.fxml", "AuctionUET - Khách Hàng", true);
            }
        });

        loginTask.setOnFailed(e -> {
            setLoginButtonDisabled(false);
            Throwable ex = loginTask.getException();
            if (ex instanceof ServiceOperationException) {
                showError(ex.getMessage());
                showAlert(Alert.AlertType.ERROR, "Lỗi hệ thống", ex.getMessage());
            } else if (ex instanceof IOException) {
                showError(ex.getMessage());
                showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", ex.getMessage());
            } else {
                showError("Không thể kết nối đến máy chủ!");
                showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", "Không thể kết nối đến máy chủ!");
            }
        });

        startDaemonTask(loginTask);
    }

    @FXML
    public void handleRegister(ActionEvent event) {
        String username = regUsernameField != null ? regUsernameField.getText().trim() : "";
        String email = regEmailField != null ? regEmailField.getText().trim() : "";
        String password = regPasswordField != null ? regPasswordField.getText() : "";
        String confirmPassword = regConfirmPasswordField != null ? regConfirmPasswordField.getText() : "";
        String role = roleComboBox != null ? roleComboBox.getValue() : null;

        if (username.isEmpty() || email.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng điền đầy đủ tên đăng nhập, email và mật khẩu!");
            return;
        }
        if (!email.matches(EMAIL_REGEX)) {
            showAlert(Alert.AlertType.WARNING, "Email không hợp lệ", "Vui lòng nhập đúng định dạng email (ví dụ: tenban@vnu.edu.vn)!");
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
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn vai trò (Bidder hoặc Seller)!");
            return;
        }

        String host = getServerHostInput();
        int port = getServerPortInput();
        if (port <= 0) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Cổng (Port) Server không hợp lệ!");
            return;
        }

        setRegisterButtonDisabled(true);

        Task<ApiResponse> registerTask = new Task<>() {
            @Override
            protected ApiResponse call() throws Exception {
                if (!ensureServerConnected(host, port)) {
                    throw new IOException("Không thể kết nối đến máy chủ (" + host + ":" + port + ")!");
                }

                JsonObject payload = new JsonObject();
                payload.addProperty("username", username);
                payload.addProperty("password", password);
                payload.addProperty("role", role.toUpperCase());
                payload.addProperty("email", email);

                ApiRequest req = new ApiRequest("REGISTER_BIDDER", gson.toJson(payload));
                return ApiClient.getInstance().request(req);
            }
        };

        registerTask.setOnSucceeded(e -> {
            setRegisterButtonDisabled(false);
            ApiResponse res = registerTask.getValue();
            if (res != null && res.isSuccess()) {
                clearRegisterForm();
                showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đăng ký tài khoản thành công! Vui lòng đăng nhập.");
                handleBackToLogin(event);
            } else {
                String rawMsg = res != null ? res.getMessage() : null;
                String msg;
                if ("DUPLICATE_USERNAME".equalsIgnoreCase(rawMsg)) {
                    msg = "Tên đăng nhập đã tồn tại, vui lòng chọn tên khác!";
                } else if (rawMsg != null && !rawMsg.isBlank()) {
                    msg = rawMsg;
                } else {
                    msg = "Tài khoản đã tồn tại hoặc không thể đăng ký!";
                }
                showAlert(Alert.AlertType.ERROR, "Lỗi đăng ký", msg);
            }
        });

        registerTask.setOnFailed(e -> {
            setRegisterButtonDisabled(false);
            Throwable ex = registerTask.getException();
            if (ex instanceof ServiceOperationException) {
                showAlert(Alert.AlertType.ERROR, "Lỗi hệ thống", ex.getMessage());
            } else if (ex instanceof IOException) {
                showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", ex.getMessage());
            } else {
                showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", "Không thể kết nối đến máy chủ!");
            }
        });

        startDaemonTask(registerTask);
    }

    @FXML
    public void handleSwitchToRegister(Event event) {
        showError("");
        if (loginPane != null) loginPane.setVisible(false);
        if (registerPane != null) registerPane.setVisible(true);
        updateDefaultActionButtons(false);
    }

    @FXML
    public void handleBackToLogin(Event event) {
        showError("");
        if (registerPane != null) registerPane.setVisible(false);
        if (loginPane != null) loginPane.setVisible(true);
        updateDefaultActionButtons(true);
    }

    private void startDaemonTask(Task<?> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private synchronized boolean ensureServerConnected(String host, int port) {
        ClientSocket socket = ClientSocket.getInstance();
        if (socket.isConnectedTo(host, port)) {
            connectedHost = host;
            connectedPort = port;
            return true;
        }

        if (socket.isConnected()) {
            ClientSocket.resetInstance();
            socket = ClientSocket.getInstance();
        }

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

    private User buildUserFromResponse(String jsonData, String fallbackUsername, String fallbackPassword) {
        String id = "-1";
        String actualUsername = fallbackUsername;
        String actualPassword = fallbackPassword;
        String role = "admin".equalsIgnoreCase(fallbackUsername) ? "ADMIN" : "BIDDER";
        long balance = 0L;
        long unavailableBalance = 0L;

        try {
            if (jsonData != null && !jsonData.isBlank()) {
                JsonObject obj = gson.fromJson(jsonData, JsonObject.class);
                if (obj != null) {
                    if (obj.has("userId") && !obj.get("userId").isJsonNull()) {
                        id = obj.get("userId").getAsString();
                    } else if (obj.has("id") && !obj.get("id").isJsonNull()) {
                        id = obj.get("id").getAsString();
                    }
                    if (obj.has("username") && !obj.get("username").isJsonNull()) {
                        actualUsername = obj.get("username").getAsString();
                    }
                    if (obj.has("password") && !obj.get("password").isJsonNull()) {
                        actualPassword = obj.get("password").getAsString();
                    }
                    if (obj.has("role") && !obj.get("role").isJsonNull()) {
                        role = obj.get("role").getAsString();
                    }
                    if (obj.has("balance") && !obj.get("balance").isJsonNull()) {
                        balance = Math.round(obj.get("balance").getAsDouble());
                    }
                    if (obj.has("unavailableBalance") && !obj.get("unavailableBalance").isJsonNull()) {
                        unavailableBalance = Math.round(obj.get("unavailableBalance").getAsDouble());
                    } else if (obj.has("unavailable_balance") && !obj.get("unavailable_balance").isJsonNull()) {
                        unavailableBalance = Math.round(obj.get("unavailable_balance").getAsDouble());
                    }
                }
            }
        } catch (Exception ignored) {
        }

        User user;
        if ("ADMIN".equalsIgnoreCase(role)) {
            user = new Admin(id, actualUsername, actualPassword, balance, unavailableBalance);
        } else if ("SELLER".equalsIgnoreCase(role)) {
            user = new Seller(id, actualUsername, actualPassword, balance, unavailableBalance);
        } else {
            user = new Bidder(id, actualUsername, actualPassword, balance, unavailableBalance);
        }

        user.loadWallet(balance, unavailableBalance);
        return user;
    }

    private void clearRegisterForm() {
        if (regUsernameField != null) regUsernameField.clear();
        if (regEmailField != null) regEmailField.clear();
        if (regPasswordField != null) regPasswordField.clear();
        if (regConfirmPasswordField != null) regConfirmPasswordField.clear();
        if (roleComboBox != null) roleComboBox.getSelectionModel().clearSelection();
    }

    private void loadStage(ActionEvent event, String fxmlPath, String title, boolean maximized) {
        try {
            URL url = getClass().getResource(fxmlPath);
            if (url == null) {
                showAlert(Alert.AlertType.ERROR, "Lỗi giao diện", "Không tìm thấy file FXML: " + fxmlPath);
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
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi giao diện", "Lỗi không thể tải giao diện màn hình chính!");
        }
    }

    private void setLoginButtonDisabled(boolean disabled) {
        if (loginButton != null) {
            loginButton.setDisable(disabled);
        }
    }

    private void setRegisterButtonDisabled(boolean disabled) {
        if (registerButton != null) {
            registerButton.setDisable(disabled);
        }
    }

    private void showError(String message) {
        if (errorLabel != null) {
            errorLabel.setText(message);
        }
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}