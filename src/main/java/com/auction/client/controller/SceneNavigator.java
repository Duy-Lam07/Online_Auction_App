package com.auction.client.controller;

import javafx.event.Event;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class SceneNavigator {

    // Dùng khi chuyển sang các màn hình chính (Main, Seller, Chi tiết đấu giá, Admin)
    public static void switchToFullScreen(Event event, String fxmlPath, String title) {
        try {
            URL url = SceneNavigator.class.getResource(fxmlPath);
            if (url == null) {
                System.err.println("Không tìm thấy FXML: " + fxmlPath);
                return;
            }

            Parent root = FXMLLoader.load(url);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();

            // 1. Bắt buộc mở khóa resizable TRƯỚC khi phóng to
            stage.setResizable(true);
            stage.setTitle(title);

            // 2. Nếu đã ở màn hình lớn thì chỉ thay ruột (setRoot) để không bị co giật khung
            if (stage.getScene() != null && stage.getWidth() > 950) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
            }

            // 3. Reset và ép phóng to toàn màn hình
            stage.setMaximized(false);
            stage.setMaximized(true);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Dùng khi Đăng xuất quay về màn Đăng nhập (cố định 900x600)
    public static void switchToLogin(Event event) {
        try {
            URL url = SceneNavigator.class.getResource("/com/auction/view/login.fxml");
            Parent root = FXMLLoader.load(url);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();

            // 1. Tắt phóng to và mở khóa tạm để Windows cho phép thu nhỏ về 900x600
            stage.setMaximized(false);
            stage.setResizable(true);

            // 2. Gán lại Scene đăng nhập chuẩn kích thước
            stage.setScene(new Scene(root, 900, 600));
            stage.setWidth(900);
            stage.setHeight(600);
            stage.setTitle("AuctionUET - Đăng nhập");
            stage.centerOnScreen();

            // 3. Khóa cố định lại sau cùng
            stage.setResizable(false);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}