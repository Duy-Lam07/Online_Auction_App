package com.auction.client;

import com.auction.server.network.ClientSocket;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

public class ClientApp extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        Thread connectThread = new Thread(() -> {
            try {
                ClientSocket.getInstance().connect("localhost", 12345);
                System.out.println("connected to server");
            } catch (Exception e) {
                System.out.println("cant connect to server: " + e.getMessage());
            }
        });
        connectThread.setDaemon(true);
        connectThread.start();

        var url = Objects.requireNonNull(
                getClass().getResource("/com/auction/view/login.fxml"),
                "login.fxml not found"
        );
        System.out.println("fxml url: " + url);

        Parent root = FXMLLoader.load(url);
        Scene scene = new Scene(root, 900, 600);

        stage.setTitle("AuctionUET - Đăng nhập");
        stage.setScene(scene);
        stage.setResizable(false);

        stage.setOnCloseRequest(event -> {
            Platform.exit();

            Thread closeThread = new Thread(() -> {
                try {
                    ClientSocket.getInstance().close();
                    System.out.println("connection closed");
                } catch (Exception e) {
                    System.out.println("close error: " + e.getMessage());
                }
            });
            closeThread.start();
        });

        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}