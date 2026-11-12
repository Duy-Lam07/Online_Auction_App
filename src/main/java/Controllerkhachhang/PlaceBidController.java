package Controllerkhachhang;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;

public class PlaceBidController {

    // --- CÁC THÀNH PHẦN KHUNG TRÊN & BÊN TRÁI ---
    @FXML private ImageView imgProduct;
    @FXML private Label lblProductName;
    @FXML private Label lblCurrentBid;
    @FXML private Label lblRemainingTime;

    // --- KHUNG THÔNG TIN CHI TIẾT BÊN PHẢI ---
    @FXML private TextArea txtDescription;
    @FXML private Label lblStartingPrice;
    @FXML private Label lblStepPrice;
    @FXML private Label lblStatus;
    @FXML private Label lblCategory;
    @FXML private Label lblOrigin;
    @FXML private Label lblSeller;

    private Product currentProduct;
    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private void showAlert(Alert.AlertType alertType, String title, String content) {
        Alert alert = new Alert(alertType);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
    // NHẬN VÀ HIỂN THỊ DỮ LIỆU SẢN PHẨM ĐƯỢC CHỌN
    public void setProduct(Product product) {
        this.currentProduct = product;
        if (product == null) return;

        // 1. Tên & Giá hiện tại
        if (lblProductName != null) {
            lblProductName.setText(product.getName());
        }
        if (lblCurrentBid != null) {
            lblCurrentBid.setText("Current Bid: " + formatter.format(product.getCurrentPrice()) + " VNĐ");
        }

        // 2. Hình ảnh sản phẩm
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

        // 3. Khung mô tả
        if (txtDescription != null) {
            txtDescription.setText(product.getDescription() != null ? product.getDescription() : "");
            txtDescription.setEditable(false);
        }

        // 4. Thời gian đếm ngược/còn lại
        if (lblRemainingTime != null) {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime end = product.getEndDateTime();
            if (end == null || now.isAfter(end)) {
                lblRemainingTime.setText("Hết giờ");
            } else {
                Duration d = Duration.between(now, end);
                long hours = d.toHours();
                long minutes = d.toMinutesPart();
                long seconds = d.toSecondsPart();
                lblRemainingTime.setText(String.format("%02d:%02d:%02d", hours, minutes, seconds));
            }
        }

        // 5. Chi tiết thông số sản phẩm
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

    // Nút BACK quay về Màn hình chính
    @FXML
    private void handleBack(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/Manhinhchinhdaugiasanpham/Mainmenu.fxml"));
            Parent root = loader.load();
            Scene scene = ((Node) event.getSource()).getScene();
            scene.setRoot(root);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể quay lại màn hình chính!");
        }
    }

    // Nút Join Bidding Room
    @FXML
    private void handleJoinBiddingRoom(ActionEvent event) {
        if (currentProduct == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Không tìm thấy thông tin sản phẩm!");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/Manhinhchinhdaugiasanpham/JoinBidingRoom.fxml"));
            Parent root = loader.load();

            // (Tùy chọn) Nếu muốn truyền thông tin sản phẩm sang phòng đấu giá,
            // ní có thể gọi hàm nhận product ở JoinBiddingRoomController nếu có.

            Scene scene = ((Node) event.getSource()).getScene();
            scene.setRoot(root);

        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi chuyển cảnh", "Không thể vào phòng đấu giá trực tuyến!");
        }
    }
}