package Controllerkhachhang;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.ObservableList;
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

    // --- KHUNG BANNER DƯỚI DẠNG CARD (PHẦN TRÊN) ---
    @FXML private ImageView imgBannerProduct;
    @FXML private Label lblBannerProductName;
    @FXML private Label lblBannerCurrentBid;

    // --- BẢNG DANH SÁCH (PHẦN DƯỚI) ---
    @FXML private TableView<Product> tableLiveAuctions;
    @FXML private TableColumn<Product, String> colProductName;
    @FXML private TableColumn<Product, String> colCurrentPrice;
    @FXML private TableColumn<Product, String> colEndTime;
    @FXML private TableColumn<Product, String> colRemainingTime;
    @FXML private TableColumn<Product, String> colStatus;

    private final DecimalFormat formatter = new DecimalFormat("#,###");

    @FXML
    public void initialize() {
        // Ánh xạ dữ liệu cột trong Bảng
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

        // Chọn sản phẩm ở bảng -> Cập nhật khung Banner phía trên
        tableLiveAuctions.getSelectionModel().selectedItemProperty().addListener((obs, oldProduct, newProduct) -> {
            if (newProduct != null) {
                updateBanner(newProduct);
            }
        });

        // Nạp danh sách sản phẩm
        loadLiveData();
    }

    @FXML
    private void handleRefresh() {
        loadLiveData();
    }

    private void loadLiveData() {
        ObservableList<Product> liveList = ProductManager.getInstance().getLiveProducts();
        tableLiveAuctions.setItems(liveList);
        tableLiveAuctions.refresh();

        if (!liveList.isEmpty()) {
            tableLiveAuctions.getSelectionModel().selectFirst();
            updateBanner(liveList.get(0));
        } else {
            lblBannerProductName.setText("Chưa có sản phẩm");
            lblBannerCurrentBid.setText("--");
            imgBannerProduct.setImage(null);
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

    // CHUYỂN SANG MÀN HÌNH PLACE BID VÀ TRUYỀN DỮ LIỆU SẢN PHẨM SANG
    @FXML
    private void handleOpenPlaceBid(ActionEvent event) {
        Product selectedProduct = tableLiveAuctions.getSelectionModel().getSelectedItem();

        if (selectedProduct == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng để xem/đặt giá!");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/Manhinhchinhdaugiasanpham/placebid.fxml"));
            Parent root = loader.load();

            // Lấy controller của PlaceBid và truyền đối tượng Product sang
            PlaceBidController controller = loader.getController();
            if (controller != null) {
                controller.setProduct(selectedProduct);
            }

            Scene currentScene = ((Node) event.getSource()).getScene();
            currentScene.setRoot(root);

        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi chuyển cảnh", "Không thể nạp màn hình Place Bid!");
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