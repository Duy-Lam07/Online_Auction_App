package com.auction.client.controller;

import com.auction.client.session.UserSession;
import com.auction.common.model.users.User;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.net.URL;
import java.util.function.Consumer;

public class SceneNavigator {

    public static final String APP_NAME = "THE CURATOR";
    public static final String VIEW_LOGIN = "/com/auction/view/login.fxml";
    public static final String VIEW_HOME = "/com/auction/view/home.fxml";
    public static final String VIEW_MAIN = "/com/auction/view/main.fxml";
    public static final String VIEW_AUCTION_DETAIL = "/com/auction/view/auction_detail.fxml";
    public static final String VIEW_SELLER_PRODUCT = "/com/auction/view/seller_product.fxml";
    public static final String VIEW_ADMIN = "/com/auction/view/dau-gia.fxml";

    public static final String SIDEBAR_INACTIVE_STYLE =
            "-fx-background-color: #1e293b; -fx-text-fill: #cbd5e1; -fx-cursor: hand; -fx-font-weight: normal; -fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 0 14;";
    public static final String SIDEBAR_ACTIVE_STYLE =
            "-fx-background-color: #2563eb; -fx-text-fill: #ffffff; -fx-cursor: hand; -fx-font-weight: bold; -fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 0 14;";

    public static void bindEscapeAction(Node nodeInScene, Runnable onEscape) {
        if (nodeInScene == null || onEscape == null) return;

        EventHandler<KeyEvent> escFilter = event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                Scene currentScene = nodeInScene.getScene();
                if (currentScene == null) return;
                if (currentScene.getFocusOwner() instanceof ComboBoxBase<?> cb && cb.isShowing()) {
                    return;
                }
                event.consume();
                onEscape.run();
            }
        };

        if (nodeInScene.getScene() != null) {
            nodeInScene.getScene().addEventFilter(KeyEvent.KEY_PRESSED, escFilter);
        }

        nodeInScene.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (oldScene != null) {
                oldScene.removeEventFilter(KeyEvent.KEY_PRESSED, escFilter);
            }
            if (newScene != null) {
                newScene.addEventFilter(KeyEvent.KEY_PRESSED, escFilter);
            }
        });
    }

    public static boolean isCurrentUserAdmin() {
        User currentUser = UserSession.getInstance().getCurrentUser();
        return currentUser != null
                && currentUser.getRoleDescription() != null
                && "ADMIN".equalsIgnoreCase(currentUser.getRoleDescription().name().trim());
    }

    public static void openAdminTab(Event event, String tabName) {
        if (!isCurrentUserAdmin()) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Không có quyền");
            alert.setHeaderText(null);
            alert.setContentText("Chức năng này chỉ dành cho Quản trị viên!");
            alert.showAndWait();
            return;
        }
        switchToFullScreen(
                event,
                VIEW_ADMIN,
                APP_NAME + " - Quản trị hệ thống",
                (AdminController controller) -> {
                    if (tabName != null) {
                        controller.openInitialTab(tabName);
                    }
                }
        );
    }

    public static void switchToFullScreen(Event event, String fxmlPath, String title) {
        switchToFullScreen(event, fxmlPath, title, null);
    }

    public static <T> void switchToFullScreen(Event event, String fxmlPath, String title, Consumer<T> controllerSetup) {
        Stage stage = resolveStage(event);
        if (stage == null) return;
        switchToFullScreen(stage, fxmlPath, title, controllerSetup);
    }

    public static <T> void switchToFullScreen(Stage stage, String fxmlPath, String title, Consumer<T> controllerSetup) {
        if (stage == null) return;
        try {
            URL url = SceneNavigator.class.getResource(fxmlPath);
            if (url == null) {
                showErrorAlert(stage, "Lỗi giao diện", "Không tìm thấy file FXML: " + fxmlPath);
                return;
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            T controller = loader.getController();
            if (controller != null && controllerSetup != null) {
                controllerSetup.accept(controller);
            }

            stage.setResizable(true);
            stage.setTitle(title);

            if (stage.getScene() != null) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
            }

            if (!stage.isMaximized()) {
                stage.setMaximized(true);
            }
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showErrorAlert(stage, "Lỗi chuyển màn hình", "Không thể mở " + fxmlPath + ": " + e.getMessage());
        }
    }

    public static void switchToLogin(Event event) {
        UserSession.getInstance().cleanUserSession();
        Stage stage = resolveStage(event);
        if (stage == null) return;

        try {
            URL url = SceneNavigator.class.getResource(VIEW_LOGIN);
            if (url == null) {
                showErrorAlert(stage, "Lỗi đăng xuất", "Không tìm thấy giao diện đăng nhập!");
                return;
            }

            Parent root = FXMLLoader.load(url);
            stage.setFullScreen(false);
            stage.setMaximized(false);
            stage.setResizable(true);

            stage.setScene(new Scene(root, 900, 600));
            stage.setWidth(900);
            stage.setHeight(600);
            stage.setTitle(APP_NAME + " - Đăng nhập");
            stage.centerOnScreen();
            stage.setResizable(false);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showErrorAlert(stage, "Lỗi đăng xuất", "Không thể tải giao diện đăng nhập!");
        }
    }

    private static Stage resolveStage(Event event) {
        if (event != null && event.getSource() instanceof Node node && node.getScene() != null) {
            Window window = node.getScene().getWindow();
            if (window instanceof Stage stage) {
                return stage;
            }
        }
        return null;
    }

    private static void showErrorAlert(Window owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.showAndWait();
    }
}