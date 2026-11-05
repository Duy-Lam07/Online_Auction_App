package Controllerkhachhang;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class PlaceBidController {

    @FXML
    public void handleJoinRoom(ActionEvent event) {
        try {
            URL url = getClass().getResource("/Manhinhchinhdaugiasanpham/JoinBidingRoom.fxml");
            if (url == null) return;

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root);

            // 👉 BIND KÍCH THƯỚC CHO PHÒNG ĐẤU GIÁ
            if (root instanceof Region region) {
                region.prefWidthProperty().bind(scene.widthProperty());
                region.prefHeightProperty().bind(scene.heightProperty());
            }

            stage.setScene(scene);
            stage.setTitle("AuctionUET - Phòng Đấu Giá Trực Tuyến");
            stage.setMaximized(true);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void handleBack(ActionEvent event) {
        try {
            URL url = getClass().getResource("/Manhinhchinhdaugiasanpham/Mainmenu.fxml");
            if (url == null) return;

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root);

            // 👉 BIND KÍCH THƯỚC CHO MAIN MENU KHI QUAY VỀ
            if (root instanceof Region region) {
                region.prefWidthProperty().bind(scene.widthProperty());
                region.prefHeightProperty().bind(scene.heightProperty());
            }

            stage.setScene(scene);
            stage.setTitle("AuctionUET - Khách Hàng");
            stage.setMaximized(true);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}