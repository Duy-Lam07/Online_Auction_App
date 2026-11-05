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
import javafx.stage.FileChooser;

import java.io.File;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class SellerDashboardController {

    // --- CÁC TRƯỜNG NHẬP LIỆU BÊN TRÁI ---
    @FXML private TextField txtProductName;
    @FXML private TextField txtStartingPrice;
    @FXML private TextField txtStepPrice;
    @FXML private TextArea txtDescription;

    @FXML private ToggleGroup categoryGroup;
    @FXML private ToggleButton btnCategoryArt;
    @FXML private ToggleButton btnCategoryElectronic;
    @FXML private ToggleButton btnCategoryVehicle;

    @FXML private DatePicker dpStartDate;
    @FXML private TextField txtStartHour;
    @FXML private TextField txtStartMinute;
    @FXML private TextField txtStartSecond;

    @FXML private DatePicker dpEndDate;
    @FXML private TextField txtEndHour;
    @FXML private TextField txtEndMinute;
    @FXML private TextField txtEndSecond;

    @FXML private ImageView imgProduct;

    // --- BẢNG BÊN PHẢI ---
    @FXML private TableView<Product> tableProduct;
    @FXML private TableColumn<Product, String> colName;
    @FXML private TableColumn<Product, String> colStartingPrice;
    @FXML private TableColumn<Product, String> colEndTime;
    @FXML private TableColumn<Product, String> colStatus;
    @FXML private TableColumn<Product, String> colCurrentPrice;

    // Lấy danh sách sản phẩm dùng chung từ ProductManager
    private final ObservableList<Product> productList = ProductManager.getInstance().getProductList();
    private String selectedImagePath = "";
    private final DecimalFormat formatter = new DecimalFormat("#,###");

    @FXML
    public void initialize() {
        // 1. Ánh xạ dữ liệu cột không xài Reflection (Khắc phục lỗi trống cột Tên)
        colName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getName()));
        colStartingPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getStartingPrice())));
        colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getFormattedEndTime()));
        colStatus.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getStatus()));
        colCurrentPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getCurrentPrice())));

        tableProduct.setItems(productList);

        // 2. Click sản phẩm bên bảng -> Tự động đổ thông tin sang Form bên trái
        tableProduct.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                fillFormFromProduct(newVal);
            }
        });
    }

    // Nút phân loại sản phẩm
    @FXML
    private void handleSelectCategory(ActionEvent event) {
        ToggleButton btn = (ToggleButton) event.getSource();
        if (btn.isSelected()) {
            btn.setStyle("-fx-background-color: #3B82F6; -fx-text-fill: #FFFFFF; -fx-border-color: #CBD5E1; -fx-background-radius: 6px; -fx-border-radius: 6px;");
        }
    }

    // Upload Ảnh
    @FXML
    private void handleUploadPhoto() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn ảnh sản phẩm");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg"));

        File file = fileChooser.showOpenDialog(txtProductName.getScene().getWindow());
        if (file != null) {
            selectedImagePath = file.toURI().toString();
            imgProduct.setImage(new Image(selectedImagePath));
        }
    }

    // NÚT THÊM SẢN PHẨM (MÀU XANH BIỂN)
    @FXML
    private void handleAddProduct() {
        if (!validateInput()) return;

        Product newProduct = buildProductFromInputs();
        productList.add(newProduct);
        ProductManager.getInstance().saveProductsToFile(); // Lưu dữ liệu xuống file tĩnh

        tableProduct.getSelectionModel().select(newProduct);
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã thêm sản phẩm mới vào danh sách!");
    }

    // NÚT CẬP NHẬT (MÀU XANH LÁ)
    @FXML
    private void handleUpdateProduct() {
        Product selectedProduct = tableProduct.getSelectionModel().getSelectedItem();

        if (selectedProduct == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng bên phải để cập nhật!");
            return;
        }

        if (!validateInput()) return;

        double newStartingPrice = parsePrice(txtStartingPrice.getText());

        selectedProduct.setName(txtProductName.getText().trim());
        selectedProduct.setStartingPrice(newStartingPrice);
        selectedProduct.setCurrentPrice(newStartingPrice); // <-- BỔ SUNG DÒNG NÀY ĐỂ ĐỒNG BỘ GIÁ HIỆN TẠI
        selectedProduct.setStepPrice(parsePrice(txtStepPrice.getText()));
        selectedProduct.setDescription(txtDescription.getText().trim());
        selectedProduct.setCategory(getSelectedCategoryText());
        selectedProduct.setStartDateTime(parseDateTime(dpStartDate.getValue(), txtStartHour.getText(), txtStartMinute.getText(), txtStartSecond.getText()));
        selectedProduct.setEndDateTime(parseDateTime(dpEndDate.getValue(), txtEndHour.getText(), txtEndMinute.getText(), txtEndSecond.getText()));
        selectedProduct.setImagePath(selectedImagePath);

        tableProduct.refresh();
        ProductManager.getInstance().saveProductsToFile(); // Lưu xuống file tĩnh
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã lưu cập nhật thông tin sản phẩm!");
    }
    // NÚT XÓA (MÀU ĐỎ)
    @FXML
    private void handleDeleteProduct() {
        Product selectedProduct = tableProduct.getSelectionModel().getSelectedItem();

        if (selectedProduct == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng trước khi xóa!");
            return;
        }

        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("Xác nhận xóa");
        confirmAlert.setHeaderText(null);
        confirmAlert.setContentText("Bạn có chắc muốn xóa sản phẩm '" + selectedProduct.getName() + "' không?");

        confirmAlert.showAndWait().ifPresent(buttonType -> {
            if (buttonType == ButtonType.OK) {
                productList.remove(selectedProduct);
                clearForm();
                ProductManager.getInstance().saveProductsToFile(); // Lưu dữ liệu xuống file tĩnh
                showAlert(Alert.AlertType.INFORMATION, "Thông báo", "Đã xóa sản phẩm khỏi danh sách!");
            }
        });
    }

    // NÚT QUAY LẠI MÀN HÌNH CHÍNH
    @FXML
    private void handleBackToMain(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/Manhinhchinhdaugiasanpham/Mainmenu.fxml"));
            Parent root = loader.load();
            Scene currentScene = ((Node) event.getSource()).getScene();
            currentScene.setRoot(root);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi chuyển cảnh", "Không thể tải giao diện màn hình chính!");
        }
    }

    // --- HÀM HỖ TRỢ ---

    private void fillFormFromProduct(Product p) {
        txtProductName.setText(p.getName());
        txtStartingPrice.setText(formatter.format(p.getStartingPrice()));
        txtStepPrice.setText(formatter.format(p.getStepPrice()));
        txtDescription.setText(p.getDescription());

        if ("🎨 Art".equals(p.getCategory())) categoryGroup.selectToggle(btnCategoryArt);
        else if ("💻 Electronic".equals(p.getCategory())) categoryGroup.selectToggle(btnCategoryElectronic);
        else if ("🚗 Vehicle".equals(p.getCategory())) categoryGroup.selectToggle(btnCategoryVehicle);
        else categoryGroup.selectToggle(null);

        if (p.getStartDateTime() != null) {
            dpStartDate.setValue(p.getStartDateTime().toLocalDate());
            txtStartHour.setText(String.format("%02d", p.getStartDateTime().getHour()));
            txtStartMinute.setText(String.format("%02d", p.getStartDateTime().getMinute()));
            txtStartSecond.setText(String.format("%02d", p.getStartDateTime().getSecond()));
        }

        if (p.getEndDateTime() != null) {
            dpEndDate.setValue(p.getEndDateTime().toLocalDate());
            txtEndHour.setText(String.format("%02d", p.getEndDateTime().getHour()));
            txtEndMinute.setText(String.format("%02d", p.getEndDateTime().getMinute()));
            txtEndSecond.setText(String.format("%02d", p.getEndDateTime().getSecond()));
        }

        selectedImagePath = p.getImagePath();
        if (selectedImagePath != null && !selectedImagePath.isEmpty()) {
            imgProduct.setImage(new Image(selectedImagePath));
        } else {
            imgProduct.setImage(null);
        }
    }

    private void clearForm() {
        txtProductName.clear();
        txtStartingPrice.clear();
        txtStepPrice.clear();
        txtDescription.clear();
        if (categoryGroup != null) categoryGroup.selectToggle(null);
        dpStartDate.setValue(null);
        txtStartHour.clear(); txtStartMinute.clear(); txtStartSecond.clear();
        dpEndDate.setValue(null);
        txtEndHour.clear(); txtEndMinute.clear(); txtEndSecond.clear();
        imgProduct.setImage(null);
        selectedImagePath = "";
        tableProduct.getSelectionModel().clearSelection();
    }

    private Product buildProductFromInputs() {
        String name = txtProductName.getText().trim();
        double startPrice = parsePrice(txtStartingPrice.getText());
        double stepPrice = parsePrice(txtStepPrice.getText());
        String desc = txtDescription.getText().trim();
        String category = getSelectedCategoryText();
        LocalDateTime startDT = parseDateTime(dpStartDate.getValue(), txtStartHour.getText(), txtStartMinute.getText(), txtStartSecond.getText());
        LocalDateTime endDT = parseDateTime(dpEndDate.getValue(), txtEndHour.getText(), txtEndMinute.getText(), txtEndSecond.getText());

        return new Product(name, startPrice, stepPrice, desc, category, startDT, endDT, selectedImagePath);
    }

    private double parsePrice(String text) {
        if (text == null) return 0;
        String cleanText = text.replaceAll(",", "").replaceAll("\\s+", "").trim();
        return Double.parseDouble(cleanText);
    }

    private String getSelectedCategoryText() {
        Toggle selected = categoryGroup.getSelectedToggle();
        return (selected != null) ? ((ToggleButton) selected).getText() : "";
    }

    private LocalDateTime parseDateTime(LocalDate date, String h, String m, String s) {
        if (date == null) return null;
        int hour = (h == null || h.trim().isEmpty()) ? 0 : Integer.parseInt(h.trim());
        int minute = (m == null || m.trim().isEmpty()) ? 0 : Integer.parseInt(m.trim());
        int second = (s == null || s.trim().isEmpty()) ? 0 : Integer.parseInt(s.trim());
        return LocalDateTime.of(date, LocalTime.of(hour, minute, second));
    }

    private boolean validateInput() {
        if (txtProductName.getText().trim().isEmpty() ||
                txtStartingPrice.getText().trim().isEmpty() ||
                txtStepPrice.getText().trim().isEmpty() ||
                dpStartDate.getValue() == null ||
                dpEndDate.getValue() == null) {
            showAlert(Alert.AlertType.ERROR, "Lỗi nhập liệu", "Vui lòng nhập đầy đủ các thông tin bắt buộc bên trái!");
            return false;
        }

        try {
            double price = parsePrice(txtStartingPrice.getText());
            double step = parsePrice(txtStepPrice.getText());
            if (price <= 0 || step <= 0) {
                showAlert(Alert.AlertType.ERROR, "Lỗi nhập liệu", "Giá khởi điểm và Bước giá phải lớn hơn 0!");
                return false;
            }
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi nhập liệu", "Giá khởi điểm và Bước giá phải là định dạng số!");
            return false;
        }

        return true;
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}