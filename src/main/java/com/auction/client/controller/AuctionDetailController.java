package com.auction.client.controller;

import com.auction.client.controller.temp.Product;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;

public class AuctionDetailController {

    // 2 Khung chuyển đổi qua lại giữa Chi tiết sản phẩm & Phòng đấu giá
    @FXML private Pane paneProductDetail;
    @FXML private Pane paneBiddingRoom;

    // --- THÀNH PHẦN CHI TIẾT SẢN PHẨM (PlaceBid) ---
    @FXML private StackPane imageContainer;
    @FXML private ImageView imgProduct;
    @FXML private Label lblProductName;
    @FXML private Label lblCurrentBid;
    @FXML private Label lblRemainingTime;

    @FXML private TextArea txtDescription;
    @FXML private Label lblStartingPrice;
    @FXML private Label lblStepPrice;
    @FXML private Label lblStatus;
    @FXML private Label lblCategory;
    @FXML private Label lblOrigin;
    @FXML private Label lblSeller;

    // --- THÀNH PHẦN PHÒNG ĐẤU GIÁ (JoinBiddingRoom) ---
    @FXML private Label lblRoomProductName;
    @FXML private Label lblRoomTimer;
    @FXML private Label lblRoomCurrentBid;
    @FXML private TextField txtGiaThuCong;
    @FXML private TableView<?> tableLichSuDatGia;
    @FXML private TableColumn<?, ?> colTime;
    @FXML private TableColumn<?, ?> colUser;
    @FXML private TableColumn<?, ?> colAmount;
    @FXML private TextArea txtThongBao;

    private Product currentProduct;
    private final DecimalFormat formatter = new DecimalFormat("#,###");

    @FXML
    public void initialize() {
        if (paneProductDetail != null) paneProductDetail.managedProperty().bind(paneProductDetail.visibleProperty());
        if (paneBiddingRoom != null) paneBiddingRoom.managedProperty().bind(paneBiddingRoom.visibleProperty());

        if (imgProduct != null && imageContainer != null) {
            imgProduct.fitWidthProperty().bind(imageContainer.widthProperty().subtract(20));
            imgProduct.fitHeightProperty().bind(imageContainer.heightProperty().subtract(20));
        }

        showProductDetailPane();
    }

    private void showProductDetailPane() {
        if (paneProductDetail != null) paneProductDetail.setVisible(true);
        if (paneBiddingRoom != null) paneBiddingRoom.setVisible(false);
    }

    private void showBiddingRoomPane() {
        if (paneProductDetail != null) paneProductDetail.setVisible(false);
        if (paneBiddingRoom != null) paneBiddingRoom.setVisible(true);
    }

    public void setProduct(Product product) {
        this.currentProduct = product;
        if (product == null) return;

        String priceText = "Current Bid: " + formatter.format(product.getCurrentPrice()) + " VNĐ";

        if (lblProductName != null) lblProductName.setText(product.getName());
        if (lblCurrentBid != null) lblCurrentBid.setText(priceText);
        if (lblRoomProductName != null) lblRoomProductName.setText(product.getName());
        if (lblRoomCurrentBid != null) lblRoomCurrentBid.setText(priceText);

        if (imgProduct != null) {
            String imagePath = product.getImagePath();
            if (imagePath != null && !imagePath.isEmpty()) {
                try {
                    imgProduct.setImage(new Image(imagePath));
                } catch (Exception e) {
                    imgProduct.setImage(null);
                }
            } else {
                imgProduct.setImage(null);
            }
        }

        if (txtDescription != null) {
            txtDescription.setText(product.getDescription() != null ? product.getDescription() : "");
            txtDescription.setEditable(false);
        }

        if (lblRemainingTime != null) {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime end = product.getEndDateTime();
            if (end == null || now.isAfter(end)) {
                lblRemainingTime.setText("Hết giờ");
            } else {
                Duration d = Duration.between(now, end);
                lblRemainingTime.setText(String.format("%02d:%02d:%02d", d.toHours(), d.toMinutesPart(), d.toSecondsPart()));
            }
        }

        if (lblStartingPrice != null) lblStartingPrice.setText(formatter.format(product.getStartingPrice()) + " VNĐ");
        if (lblStepPrice != null) lblStepPrice.setText(formatter.format(product.getStepPrice()) + " VNĐ");
        if (lblStatus != null) lblStatus.setText(product.getStatus());
        if (lblCategory != null) lblCategory.setText(product.getCategory() != null ? product.getCategory() : "Khác");
        if (lblOrigin != null) lblOrigin.setText("Việt Nam");
        if (lblSeller != null) {
            String seller = product.getOwnerUsername();
            lblSeller.setText((seller != null && !seller.isEmpty()) ? seller : "Hệ thống");
        }
    }

    @FXML
    private void handleBack(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/view/main.fxml"));
            Parent root = loader.load();
            Scene scene = ((Node) event.getSource()).getScene();
            scene.setRoot(root);
            ((Stage) scene.getWindow()).setTitle("AuctionUET - Khách Hàng");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể quay lại màn hình chính!");
        }
    }

    @FXML
    private void handleJoinBiddingRoom(ActionEvent event) {
        if (currentProduct == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Không tìm thấy thông tin sản phẩm!");
            return;
        }
        showBiddingRoomPane();
    }

    @FXML
    public void handleLeaveRoom(ActionEvent event) {
        showProductDetailPane();
    }

    private void showAlert(Alert.AlertType alertType, String title, String content) {
        Alert alert = new Alert(alertType);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}