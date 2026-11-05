package Controllerkhachhang;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;

public class DanhSachDauGiaController {

    // --- CÁC THÀNH PHẦN KHUNG BANNER TRÊN ---
    @FXML private ImageView imgBannerProduct;
    @FXML private Label lblBannerProductName;
    @FXML private Label lblBannerCurrentBid;

    // --- BẢNG BÊN DƯỚI ---
    @FXML private TableView<Product> tableLiveAuctions;
    @FXML private TableColumn<Product, String> colProductName;
    @FXML private TableColumn<Product, String> colCurrentPrice;
    @FXML private TableColumn<Product, String> colEndTime;
    @FXML private TableColumn<Product, String> colRemainingTime;
    @FXML private TableColumn<Product, String> colStatus;

    private final DecimalFormat formatter = new DecimalFormat("#,###");

    @FXML
    public void initialize() {
        // Ánh xạ dữ liệu các cột
        colProductName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getName()));
        colCurrentPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getCurrentPrice()) + " VNĐ"));
        colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getFormattedEndTime()));
        colStatus.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getStatus()));

        colRemainingTime.setCellValueFactory(cell -> {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime end = cell.getValue().getEndDateTime();
            if (end == null || now.isAfter(end)) return new SimpleStringProperty("Hết giờ");

            Duration d = Duration.between(now, end);
            long hours = d.toHours();
            long minutes = d.toMinutesPart();
            return new SimpleStringProperty(String.format("%02dh %02dm", hours, minutes));
        });

        // Tải danh sách các sản phẩm đang diễn ra
        FilteredList<Product> liveProducts = ProductManager.getInstance().getLiveProducts();
        tableLiveAuctions.setItems(liveProducts);

        // Click sản phẩm ở bảng -> Đổi thông tin + ảnh trên khung Banner
        tableLiveAuctions.getSelectionModel().selectedItemProperty().addListener((obs, oldProduct, newProduct) -> {
            if (newProduct != null) {
                updateBanner(newProduct);
            }
        });

        // Mặc định chọn dòng đầu tiên nếu có
        if (!liveProducts.isEmpty()) {
            tableLiveAuctions.getSelectionModel().selectFirst();
        }
    }

    private void updateBanner(Product product) {
        lblBannerProductName.setText(product.getName());
        lblBannerCurrentBid.setText(formatter.format(product.getCurrentPrice()) + " VNĐ");

        String imagePath = product.getImagePath();
        if (imagePath != null && !imagePath.isEmpty()) {
            try {
                imgBannerProduct.setImage(new Image(imagePath));
            } catch (Exception e) {
                imgBannerProduct.setImage(null);
            }
        } else {
            imgBannerProduct.setImage(null);
        }
    }

    // --- BỔ SUNG HÀM SỬA LỖI CANNOT RESOLVE SYMBOL ---
    @FXML
    private void handleOpenPlaceBid(ActionEvent event) {
        Product selectedProduct = tableLiveAuctions.getSelectionModel().getSelectedItem();

        if (selectedProduct == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng để đặt giá!");
            return;
        }

        try {
            // Mở màn hình đặt giá (placebid.fxml)
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/Manhinhchinhdaugiasanpham/placebid.fxml"));
            Parent root = loader.load();

            Scene currentScene = ((Node) event.getSource()).getScene();
            currentScene.setRoot(root);

        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi chuyển cảnh", "Không thể mở giao diện đặt giá!");
        }
    }

    @FXML
    private void handleRefresh() {
        tableLiveAuctions.refresh();
        Product selected = tableLiveAuctions.getSelectionModel().getSelectedItem();
        if (selected != null) {
            updateBanner(selected);
        }
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}