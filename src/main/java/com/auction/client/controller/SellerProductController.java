package com.auction.client.controller;

import com.auction.client.controller.temp.Product;
import com.auction.client.controller.temp.ProductManager;
import com.auction.client.controller.temp.UserManager;
import com.auction.client.controller.temp.UserSession;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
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
import javafx.stage.FileChooser;

import java.io.File;
import java.text.DecimalFormat;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class SellerProductController {

    @FXML private TextField txtProductName;
    @FXML private TextField txtStartingPrice;
    @FXML private TextField txtStepPrice;
    @FXML private TextArea txtDescription;

    @FXML private Button btnArt;
    @FXML private Button btnElectronic;
    @FXML private Button btnVehicle;

    @FXML private DatePicker dpStartDate;
    @FXML private TextField txtStartHour;
    @FXML private TextField txtStartMin;
    @FXML private TextField txtStartSec;

    @FXML private DatePicker dpEndDate;
    @FXML private TextField txtEndHour;
    @FXML private TextField txtEndMin;
    @FXML private TextField txtEndSec;

    @FXML private ImageView imgProductPreview;

    @FXML private TableView<Product> tableProducts;
    @FXML private TableColumn<Product, String> colProductName;
    @FXML private TableColumn<Product, String> colStartingPrice;
    @FXML private TableColumn<Product, String> colEndTime;
    @FXML private TableColumn<Product, String> colStatus;
    @FXML private TableColumn<Product, String> colCurrentPrice;

    private String selectedCategory = "Art";
    private String uploadedImagePath = "";
    private final DecimalFormat formatter = new DecimalFormat("#,###");

    @FXML
    public void initialize() {
        if (colProductName != null) colProductName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getName()));
        if (colStartingPrice != null) colStartingPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getStartingPrice()) + " VNĐ"));
        if (colEndTime != null) colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getFormattedEndTime()));
        if (colStatus != null) colStatus.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getStatus()));
        if (colCurrentPrice != null) colCurrentPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getCurrentPrice()) + " VNĐ"));

        if (dpStartDate != null) dpStartDate.setValue(LocalDate.now());
        if (dpEndDate != null) dpEndDate.setValue(LocalDate.now().plusDays(1));

        if (tableProducts != null) {
            tableProducts.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal != null) {
                    populateForm(newVal);
                }
            });
        }

        updateCategoryButtonsUI();
        loadProductData();
    }

    @FXML
    private void handleSelectCategory(ActionEvent event) {
        Button clickedButton = (Button) event.getSource();
        if (clickedButton == btnArt) {
            selectedCategory = "Art";
        } else if (clickedButton == btnElectronic) {
            selectedCategory = "Electronic";
        } else if (clickedButton == btnVehicle) {
            selectedCategory = "Vehicle";
        }
        updateCategoryButtonsUI();
    }

    private void updateCategoryButtonsUI() {
        String activeStyle = "-fx-background-color: #2b7fff; -fx-text-fill: white; -fx-background-radius: 6px; -fx-cursor: hand; -fx-font-weight: bold;";
        String inactiveStyle = "-fx-background-color: #a0aec0; -fx-text-fill: white; -fx-background-radius: 6px; -fx-cursor: hand;";

        if (btnArt != null) btnArt.setStyle("Art".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
        if (btnElectronic != null) btnElectronic.setStyle("Electronic".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
        if (btnVehicle != null) btnVehicle.setStyle("Vehicle".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
    }

    @FXML
    private void handleUploadPhoto(ActionEvent event) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn ảnh sản phẩm");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg")
        );
        File selectedFile = fileChooser.showOpenDialog(((Node) event.getSource()).getScene().getWindow());

        if (selectedFile != null) {
            uploadedImagePath = selectedFile.toURI().toString();
            try {
                if (imgProductPreview != null) {
                    imgProductPreview.setImage(new Image(uploadedImagePath));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @FXML
    private void handleAddProduct(ActionEvent event) {
        Product p = buildProductFromInput();
        if (p == null) return;

        ProductManager.getInstance().addProduct(p);
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã thêm sản phẩm đăng đấu giá thành công!");
        clearForm();
        loadProductData();
    }

    @FXML
    private void handleUpdateProduct(ActionEvent event) {
        Product selected = tableProducts.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng để cập nhật!");
            return;
        }

        Product updatedData = buildProductFromInput();
        if (updatedData == null) return;

        selected.setName(updatedData.getName());
        selected.setStartingPrice(updatedData.getStartingPrice());
        selected.setStepPrice(updatedData.getStepPrice());
        selected.setDescription(updatedData.getDescription());
        selected.setCategory(selectedCategory);
        selected.setImagePath(uploadedImagePath);
        selected.setEndDateTime(updatedData.getEndDateTime());

        ProductManager.getInstance().saveProductsToFile();
        loadProductData();
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Cập nhật thông tin sản phẩm thành công!");
    }

    @FXML
    private void handleDeleteProduct(ActionEvent event) {
        Product selected = tableProducts.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm cần xóa trong bảng!");
            return;
        }

        ProductManager.getInstance().removeProduct(selected);
        clearForm();
        loadProductData();
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã xóa sản phẩm thành công!");
    }

    @FXML
    private void handleBackToMain(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/view/main.fxml"));
            Parent root = loader.load();
            Scene scene = ((Node) event.getSource()).getScene();
            scene.setRoot(root);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể quay lại màn hình chính!");
        }
    }

    private void loadProductData() {
        if (tableProducts == null) return;
        String currentUser = getLoggedInUsername();
        ObservableList<Product> allProducts = ProductManager.getInstance().getAllProducts();

        if ("admin".equalsIgnoreCase(currentUser)) {
            tableProducts.setItems(allProducts);
        } else {
            ObservableList<Product> myProducts = FXCollections.observableArrayList();
            for (Product p : allProducts) {
                if (p.getOwnerUsername() != null && p.getOwnerUsername().equalsIgnoreCase(currentUser)) {
                    myProducts.add(p);
                }
            }
            tableProducts.setItems(myProducts);
        }
        tableProducts.refresh();
    }

    private Product buildProductFromInput() {
        String name = txtProductName != null ? txtProductName.getText().trim() : "";
        String startPriceStr = txtStartingPrice != null ? txtStartingPrice.getText().trim() : "";
        String stepPriceStr = txtStepPrice != null ? txtStepPrice.getText().trim() : "";
        String desc = txtDescription != null ? txtDescription.getText().trim() : "";

        if (name.isEmpty() || startPriceStr.isEmpty() || stepPriceStr.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng điền đầy đủ tên, giá khởi điểm và bước giá!");
            return null;
        }

        double startPrice, stepPrice;
        try {
            startPrice = Double.parseDouble(startPriceStr.replaceAll(",", "").replaceAll("\\.", ""));
            stepPrice = Double.parseDouble(stepPriceStr.replaceAll(",", "").replaceAll("\\.", ""));
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Giá khởi điểm và bước giá phải là con số hợp lệ!");
            return null;
        }

        if (startPrice <= 0 || stepPrice <= 0) {
            showAlert(Alert.AlertType.WARNING, "Giá trị không hợp lệ", "Giá khởi điểm và bước giá phải lớn hơn 0!");
            return null;
        }

        LocalDate endDate = (dpEndDate != null && dpEndDate.getValue() != null)
                ? dpEndDate.getValue() : LocalDate.now().plusDays(1);
        int hour = parseTime(txtEndHour != null ? txtEndHour.getText() : "10", 10);
        int min = parseTime(txtEndMin != null ? txtEndMin.getText() : "00", 0);
        int sec = parseTime(txtEndSec != null ? txtEndSec.getText() : "00", 0);

        LocalDateTime endDateTime;
        try {
            endDateTime = endDate.atTime(hour, min, sec);
        } catch (DateTimeException e) {
            showAlert(Alert.AlertType.WARNING, "Sai định dạng giờ", "Giờ phải từ 00–23, phút và giây từ 00–59!");
            return null;
        }

        if (!endDateTime.isAfter(LocalDateTime.now())) {
            showAlert(Alert.AlertType.WARNING, "Thời gian không hợp lệ", "Thời gian kết thúc đấu giá phải lớn hơn thời điểm hiện tại!");
            return null;
        }

        String currentUser = getLoggedInUsername();
        Product product = new Product(name, startPrice, stepPrice, desc, uploadedImagePath, endDateTime);
        product.setCategory(selectedCategory);
        product.setOwnerUsername(currentUser);
        return product;
    }

    private void populateForm(Product p) {
        txtProductName.setText(p.getName());
        txtStartingPrice.setText(String.valueOf((long) p.getStartingPrice()));
        txtStepPrice.setText(String.valueOf((long) p.getStepPrice()));
        txtDescription.setText(p.getDescription() != null ? p.getDescription() : "");

        selectedCategory = p.getCategory() != null ? p.getCategory() : "Art";
        updateCategoryButtonsUI();

        uploadedImagePath = p.getImagePath() != null ? p.getImagePath() : "";
        if (!uploadedImagePath.isEmpty()) {
            try {
                imgProductPreview.setImage(new Image(uploadedImagePath));
            } catch (Exception e) {
                imgProductPreview.setImage(null);
            }
        } else {
            imgProductPreview.setImage(null);
        }

        if (p.getEndDateTime() != null) {
            dpEndDate.setValue(p.getEndDateTime().toLocalDate());
            if (txtEndHour != null) txtEndHour.setText(String.format("%02d", p.getEndDateTime().getHour()));
            if (txtEndMin != null) txtEndMin.setText(String.format("%02d", p.getEndDateTime().getMinute()));
            if (txtEndSec != null) txtEndSec.setText(String.format("%02d", p.getEndDateTime().getSecond()));
        }
    }

    private void clearForm() {
        if (txtProductName != null) txtProductName.clear();
        if (txtStartingPrice != null) txtStartingPrice.clear();
        if (txtStepPrice != null) txtStepPrice.clear();
        if (txtDescription != null) txtDescription.clear();
        if (imgProductPreview != null) imgProductPreview.setImage(null);
        if (dpStartDate != null) dpStartDate.setValue(LocalDate.now());
        if (dpEndDate != null) dpEndDate.setValue(LocalDate.now().plusDays(1));
        if (txtEndHour != null) txtEndHour.setText("10");
        if (txtEndMin != null) txtEndMin.setText("00");
        if (txtEndSec != null) txtEndSec.setText("00");
        if (tableProducts != null) tableProducts.getSelectionModel().clearSelection();

        uploadedImagePath = "";
        selectedCategory = "Art";
        updateCategoryButtonsUI();
    }

    private String getLoggedInUsername() {
        if (UserSession.getUsername() != null && !UserSession.getUsername().isEmpty()) {
            return UserSession.getUsername();
        }
        String current = UserManager.getCurrentUser();
        return (current != null && !current.isEmpty()) ? current : "Guest";
    }

    private int parseTime(String text, int defaultVal) {
        try {
            return Integer.parseInt(text.trim());
        } catch (Exception e) {
            return defaultVal;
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