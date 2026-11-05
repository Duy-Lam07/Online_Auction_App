package Controllerkhachhang;

import ControllerLogin.UserManager;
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
import javafx.stage.Stage;

import java.io.File;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class SellerDashboardController {

    // --- FORM NHẬP THÔNG TIN (BÊN TRÁI) ---
    @FXML private TextField txtProductName;
    @FXML private TextField txtStartingPrice;
    @FXML private TextField txtStepPrice;
    @FXML private TextArea txtDescription;

    // 3 Nút danh mục
    @FXML private Button btnArt;
    @FXML private Button btnElectronic;
    @FXML private Button btnVehicle;

    // Thời gian bắt đầu
    @FXML private DatePicker dpStartDate;
    @FXML private TextField txtStartHour;
    @FXML private TextField txtStartMin;
    @FXML private TextField txtStartSec;

    // Thời gian kết thúc
    @FXML private DatePicker dpEndDate;
    @FXML private TextField txtEndHour;
    @FXML private TextField txtEndMin;
    @FXML private TextField txtEndSec;

    // Ảnh xem trước
    @FXML private ImageView imgProductPreview;

    // --- BẢNG DANH SÁCH SẢN PHẨM (BÊN PHẢI) ---
    @FXML private TableView<Product> tableProducts;
    @FXML private TableColumn<Product, String> colProductName;
    @FXML private TableColumn<Product, String> colStartingPrice;
    @FXML private TableColumn<Product, String> colEndTime;
    @FXML private TableColumn<Product, String> colStatus;
    @FXML private TableColumn<Product, String> colCurrentPrice;

    private String selectedCategory = "Art"; // Mặc định danh mục chọn ban đầu
    private String uploadedImagePath = "";
    private final DecimalFormat formatter = new DecimalFormat("#,###");

    @FXML
    public void initialize() {
        // Cấu hình các cột cho Bảng
        if (colProductName != null) colProductName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getName()));
        if (colStartingPrice != null) colStartingPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getStartingPrice()) + " VNĐ"));
        if (colEndTime != null) colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getFormattedEndTime()));
        if (colStatus != null) colStatus.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getStatus()));
        if (colCurrentPrice != null) colCurrentPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getCurrentPrice()) + " VNĐ"));

        // Lắng nghe sự kiện chọn dòng trên bảng để đổ dữ liệu ngược lại Form
        tableProducts.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                populateForm(newVal);
            }
        });

        // Đặt màu mặc định cho 3 nút danh mục (Art được chọn đầu tiên)
        updateCategoryButtonsUI();

        // Nạp danh sách sản phẩm hiện tại
        loadProductData();
    }

    // XỬ LÝ SỰ KIỆN CHỌN 1 TRONG 3 NÚT DANH MỤC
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

    // Cập nhật giao diện nổi bật cho 1 nút được chọn và mờ 2 nút còn lại
    private void updateCategoryButtonsUI() {
        String activeStyle = "-fx-background-color: #2b7fff; -fx-text-fill: white; -fx-background-radius: 6px; -fx-cursor: hand; -fx-font-weight: bold;";
        String inactiveStyle = "-fx-background-color: #a0aec0; -fx-text-fill: white; -fx-background-radius: 6px; -fx-cursor: hand;";

        if (btnArt != null) btnArt.setStyle("Art".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
        if (btnElectronic != null) btnElectronic.setStyle("Electronic".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
        if (btnVehicle != null) btnVehicle.setStyle("Vehicle".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
    }

    // TẢI ẢNH TỪ MÁY TÍNH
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
                imgProductPreview.setImage(new Image(uploadedImagePath));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // THÊM SẢN PHẨM MỚI
    @FXML
    private void handleAddProduct(ActionEvent event) {
        Product p = buildProductFromInput();
        if (p == null) return;

        ProductManager.getInstance().addProduct(p);
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã thêm sản phẩm đăng đấu giá thành công!");
        clearForm();
        loadProductData();
    }

    // CẬP NHẬT SẢN PHẨM DANG CHỌN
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

        tableProducts.refresh();
        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Cập nhật thông tin sản phẩm thành công!");
    }

    // XÓA SẢN PHẨM DANG CHỌN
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

    // QUAY LẠI MÀN HÌNH CHÍNH
    @FXML
    private void handleBackToMain(ActionEvent event) {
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

    private void loadProductData() {
        ObservableList<Product> products = ProductManager.getInstance().getAllProducts();
        tableProducts.setItems(products);
        tableProducts.refresh();
    }

    private Product buildProductFromInput() {
        String name = txtProductName.getText().trim();
        String startPriceStr = txtStartingPrice.getText().trim();
        String stepPriceStr = txtStepPrice.getText().trim();
        String desc = txtDescription.getText().trim();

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

        // Xử lý ngày kết thúc
        LocalDate endDate = dpEndDate.getValue() != null ? dpEndDate.getValue() : LocalDate.now().plusDays(1);
        int hour = parseTime(txtEndHour != null ? txtEndHour.getText() : "10", 10);
        int min = parseTime(txtEndMin != null ? txtEndMin.getText() : "00", 0);
        LocalDateTime endDateTime = endDate.atTime(hour, min);

        String currentUser = UserManager.getCurrentUser();
        Product product = new Product(name, startPrice, stepPrice, desc, uploadedImagePath, endDateTime);
        product.setCategory(selectedCategory);
        product.setOwnerUsername(currentUser != null ? currentUser : "SellerA");
        return product;
    }

    private void populateForm(Product p) {
        txtProductName.setText(p.getName());
        txtStartingPrice.setText(String.valueOf((long) p.getStartingPrice()));
        txtStepPrice.setText(String.valueOf((long) p.getStepPrice()));
        txtDescription.setText(p.getDescription());

        selectedCategory = p.getCategory() != null ? p.getCategory() : "Art";
        updateCategoryButtonsUI();

        uploadedImagePath = p.getImagePath();
        if (uploadedImagePath != null && !uploadedImagePath.isEmpty()) {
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
        }
    }

    private void clearForm() {
        txtProductName.clear();
        txtStartingPrice.clear();
        txtStepPrice.clear();
        txtDescription.clear();
        imgProductPreview.setImage(null);
        uploadedImagePath = "";
        selectedCategory = "Art";
        updateCategoryButtonsUI();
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