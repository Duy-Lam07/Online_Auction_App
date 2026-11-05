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

public class JoinBiddingRoomController {

    @FXML
    public void initialize() {
        System.out.println("Đã vào phòng đấu giá trực tuyến!");
    }

    /**
     * Bấm nút LEAVE ROOM (màu đỏ) -> Quay lại trang placebid.fxml (Giữ Fullscreen & Căng tràn)
     */
    @FXML
    public void handleLeaveRoom(ActionEvent event) {
        try {
            URL url = getClass().getResource("/Manhinhchinhdaugiasanpham/placebid.fxml");
            if (url == null) {
                System.err.println("Không tìm thấy file placebid.fxml");
                return;
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            Scene scene = new Scene(root);

            // 👉 BIND KÍCH THƯỚC ĐỂ KHUNG VBOX TỰ ĐỘNG CĂNG FULL MÀN HÌNH
            if (root instanceof Region region) {
                region.prefWidthProperty().bind(scene.widthProperty());
                region.prefHeightProperty().bind(scene.heightProperty());
            }

            stage.setScene(scene);
            stage.setTitle("AuctionUET - Chi tiết sản phẩm & Đặt giá");
            stage.setMaximized(true); // 👈 BẮT BUỘC PHẢI CÓ ĐỂ GIỮ TRẠNG THÁI PHÓNG TO
            stage.show();

        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}