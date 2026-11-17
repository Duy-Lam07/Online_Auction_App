package com.auction.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ClientApp extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        var url = getClass().getResource("/com/auction/view/login.fxml");

        System.out.println("FXML URL = " + url);

        if (url == null) {
            throw new IllegalStateException("Không tìm thấy login.fxml");
        }

        FXMLLoader loader = new FXMLLoader(url);
        Scene scene = new Scene(loader.load(), 900, 600);

        stage.setTitle("AuctionUET - Đăng nhập");
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}