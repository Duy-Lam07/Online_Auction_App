// package com.auction.client.controller;

// import com.auction.client.controller.temp.UserSession;
// import com.auction.client.microservice.ServiceOperationException;
// import com.auction.common.dto.AuctionSummary;
// import com.auction.server.network.ApiClient;
// import com.auction.server.network.ApiRequest;
// import com.auction.server.network.ApiResponse;
// import com.google.gson.Gson;
// import com.google.gson.JsonObject;
// import com.google.gson.reflect.TypeToken;

// import javafx.application.Platform;
// import javafx.beans.property.SimpleStringProperty;
// import javafx.collections.FXCollections;
// import javafx.collections.ObservableList;
// import javafx.event.ActionEvent;
// import javafx.fxml.FXML;
// import javafx.fxml.FXMLLoader;
// import javafx.scene.Node;
// import javafx.scene.Parent;
// import javafx.scene.Scene;
// import javafx.scene.control.*;
// import javafx.scene.image.Image;
// import javafx.scene.image.ImageView;
// import javafx.stage.FileChooser;

// import java.io.File;
// import java.lang.reflect.Type;
// import java.text.DecimalFormat;
// import java.time.DateTimeException;
// import java.time.LocalDate;
// import java.time.LocalDateTime;
// import java.time.format.DateTimeFormatter;
// import java.util.List;

// public class SellerProductController {

//     @FXML private TextField txtProductName;
//     @FXML private TextField txtStartingPrice;
//     @FXML private TextField txtStepPrice;
//     @FXML private TextArea txtDescription;

//     @FXML private Button btnArt;
//     @FXML private Button btnElectronic;
//     @FXML private Button btnVehicle;

//     @FXML private DatePicker dpStartDate;
//     @FXML private TextField txtStartHour;
//     @FXML private TextField txtStartMin;
//     @FXML private TextField txtStartSec;

//     @FXML private DatePicker dpEndDate;
//     @FXML private TextField txtEndHour;
//     @FXML private TextField txtEndMin;
//     @FXML private TextField txtEndSec;

//     @FXML private ImageView imgProductPreview;

//     @FXML private TableView<AuctionSummary> tableProducts;
//     @FXML private TableColumn<AuctionSummary, String> colProductName;
//     @FXML private TableColumn<AuctionSummary, String> colStartingPrice;
//     @FXML private TableColumn<AuctionSummary, String> colEndTime;
//     @FXML private TableColumn<AuctionSummary, String> colStatus;
//     @FXML private TableColumn<AuctionSummary, String> colCurrentPrice;

//     private String selectedCategory = "Art";
//     private String uploadedImagePath = "";
//     private final DecimalFormat formatter = new DecimalFormat("#,###");
//     private final DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
//     private final Gson gson = new Gson();

//     @FXML
//     public void initialize() {
//         if (colProductName != null) colProductName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getItemName()));
//         if (colStartingPrice != null) colStartingPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getStartingPrice()) + " VNĐ"));
//         if (colEndTime != null) colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getEndTime()));
//         if (colStatus != null) colStatus.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getStatus()));
//         if (colCurrentPrice != null) colCurrentPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getCurrentHighestBid()) + " VNĐ"));

//         if (dpStartDate != null) dpStartDate.setValue(LocalDate.now());
//         if (dpEndDate != null) dpEndDate.setValue(LocalDate.now().plusDays(1));

//         if (tableProducts != null) {
//             tableProducts.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
//                 if (newVal != null) {
//                     populateForm(newVal);
//                 }
//             });
//         }

//         updateCategoryButtonsUI();
//         loadProductData();
//     }

//     @FXML
//     private void handleSelectCategory(ActionEvent event) {
//         Button clickedButton = (Button) event.getSource();
//         if (clickedButton == btnArt) {
//             selectedCategory = "Art";
//         } else if (clickedButton == btnElectronic) {
//             selectedCategory = "Electronic";
//         } else if (clickedButton == btnVehicle) {
//             selectedCategory = "Vehicle";
//         }
//         updateCategoryButtonsUI();
//     }

//     private void updateCategoryButtonsUI() {
//         String activeStyle = "-fx-background-color: #2b7fff; -fx-text-fill: white; -fx-background-radius: 6px; -fx-cursor: hand; -fx-font-weight: bold;";
//         String inactiveStyle = "-fx-background-color: #a0aec0; -fx-text-fill: white; -fx-background-radius: 6px; -fx-cursor: hand;";

//         if (btnArt != null) btnArt.setStyle("Art".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
//         if (btnElectronic != null) btnElectronic.setStyle("Electronic".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
//         if (btnVehicle != null) btnVehicle.setStyle("Vehicle".equalsIgnoreCase(selectedCategory) ? activeStyle : inactiveStyle);
//     }

//     @FXML
//     private void handleUploadPhoto(ActionEvent event) {
//         FileChooser fileChooser = new FileChooser();
//         fileChooser.setTitle("Chọn ảnh sản phẩm");
//         fileChooser.getExtensionFilters().addAll(
//                 new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg")
//         );
//         File selectedFile = fileChooser.showOpenDialog(((Node) event.getSource()).getScene().getWindow());

//         if (selectedFile != null) {
//             uploadedImagePath = selectedFile.toURI().toString();
//             try {
//                 if (imgProductPreview != null) {
//                     imgProductPreview.setImage(new Image(uploadedImagePath));
//                 }
//             } catch (Exception e) {
//                 e.printStackTrace();
//             }
//         }
//     }

//     @FXML
//     private void handleAddProduct(ActionEvent event) {
//         JsonObject payload = buildPayloadFromInput();
//         if (payload == null) return;

//         new Thread(() -> {
//             try {
//                 ApiRequest req = new ApiRequest("CREATE_AUCTION", gson.toJson(payload));
//                 ApiResponse res = ApiClient.getInstance().request(req);

//                 Platform.runLater(() -> {
//                     if (res != null && res.isSuccess()) {
//                         showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã thêm sản phẩm đăng đấu giá thành công!");
//                         clearForm();
//                         loadProductData();
//                     } else {
//                         showAlert(Alert.AlertType.ERROR, "Lỗi", res != null ? res.getMessage() : "Không thể tạo phiên đấu giá!");
//                     }
//                 });
//             } catch (ServiceOperationException e) {
//                 Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage()));
//             }
//         }).start();
//     }

//     @FXML
//     private void handleUpdateProduct(ActionEvent event) {
//         AuctionSummary selected = tableProducts.getSelectionModel().getSelectedItem();
//         if (selected == null) {
//             showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng để cập nhật!");
//             return;
//         }

//         JsonObject payload = buildPayloadFromInput();
//         if (payload == null) return;
//         payload.addProperty("auctionId", selected.getAuctionId());
//         payload.addProperty("itemId", selected.getItemId());

//         new Thread(() -> {
//             try {
//                 ApiRequest req = new ApiRequest("UPDATE_AUCTION", gson.toJson(payload));
//                 ApiResponse res = ApiClient.getInstance().request(req);

//                 Platform.runLater(() -> {
//                     if (res != null && res.isSuccess()) {
//                         loadProductData();
//                         showAlert(Alert.AlertType.INFORMATION, "Thành công", "Cập nhật thông tin sản phẩm thành công!");
//                     } else {
//                         showAlert(Alert.AlertType.ERROR, "Lỗi", res != null ? res.getMessage() : "Không thể cập nhật sản phẩm!");
//                     }
//                 });
//             } catch (ServiceOperationException e) {
//                 Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage()));
//             }
//         }).start();
//     }

//     @FXML
//     private void handleDeleteProduct(ActionEvent event) {
//         AuctionSummary selected = tableProducts.getSelectionModel().getSelectedItem();
//         if (selected == null) {
//             showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm cần xóa trong bảng!");
//             return;
//         }

//         JsonObject payload = new JsonObject();
//         payload.addProperty("auctionId", selected.getAuctionId());
//         payload.addProperty("itemId", selected.getItemId());
//         payload.addProperty("sellerId", UserSession.getUserId());
//         payload.addProperty("sellerUsername", getLoggedInUsername());

//         new Thread(() -> {
//             try {
//                 ApiRequest req = new ApiRequest("DELETE_AUCTION", gson.toJson(payload));
//                 ApiResponse res = ApiClient.getInstance().request(req);

//                 Platform.runLater(() -> {
//                     if (res != null && res.isSuccess()) {
//                         clearForm();
//                         loadProductData();
//                         showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã xóa sản phẩm thành công!");
//                     } else {
//                         showAlert(Alert.AlertType.ERROR, "Lỗi", res != null ? res.getMessage() : "Không thể xóa sản phẩm!");
//                     }
//                 });
//             } catch (ServiceOperationException e) {
//                 Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage()));
//             }
//         }).start();
//     }

//     @FXML
//     private void handleBackToMain(ActionEvent event) {
//         try {
//             FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/view/main.fxml"));
//             Parent root = loader.load();
//             Scene scene = ((Node) event.getSource()).getScene();
//             scene.setRoot(root);
//         } catch (Exception e) {
//             e.printStackTrace();
//             showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể quay lại màn hình chính!");
//         }
//     }

//     private void loadProductData() {
//         if (tableProducts == null) return;
//         String currentUser = getLoggedInUsername();

//         new Thread(() -> {
//             try {
//                 JsonObject payload = new JsonObject();
//                 payload.addProperty("userId", UserSession.getUserId());
//                 payload.addProperty("username", currentUser);

//                 ApiRequest req = new ApiRequest("GET_SELLER_AUCTIONS", gson.toJson(payload));
//                 ApiResponse res = ApiClient.getInstance().request(req);

//                 if (res != null && res.isSuccess() && res.getData() != null) {
//                     Type listType = new TypeToken<List<AuctionSummary>>() {}.getType();
//                     List<AuctionSummary> list = gson.fromJson(res.getData(), listType);

//                     Platform.runLater(() -> {
//                         ObservableList<AuctionSummary> observableList = FXCollections.observableArrayList(list);
//                         tableProducts.setItems(observableList);
//                         tableProducts.refresh();
//                     });
//                 }
//             } catch (ServiceOperationException e) {
//                 System.err.println("Không tải được danh sách sản phẩm Seller: " + e.getMessage());
//             }
//         }).start();
//     }

//     private JsonObject buildPayloadFromInput() {
//         String name = txtProductName != null ? txtProductName.getText().trim() : "";
//         String startPriceStr = txtStartingPrice != null ? txtStartingPrice.getText().trim() : "";
//         String stepPriceStr = txtStepPrice != null ? txtStepPrice.getText().trim() : "";
//         String desc = txtDescription != null ? txtDescription.getText().trim() : "";

//         if (name.isEmpty() || startPriceStr.isEmpty() || stepPriceStr.isEmpty()) {
//             showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng điền đầy đủ tên, giá khởi điểm và bước giá!");
//             return null;
//         }

//         double startPrice = parseAmount(startPriceStr);
//         double stepPrice = parseAmount(stepPriceStr);

//         if (startPrice <= 0 || stepPrice <= 0) {
//             showAlert(Alert.AlertType.WARNING, "Giá trị không hợp lệ", "Giá khởi điểm và bước giá phải là con số hợp lệ và lớn hơn 0!");
//             return null;
//         }

//         LocalDate startDate = (dpStartDate != null && dpStartDate.getValue() != null)
//                 ? dpStartDate.getValue() : LocalDate.now();
//         int sHour = parseTime(txtStartHour != null ? txtStartHour.getText() : "00", 0);
//         int sMin = parseTime(txtStartMin != null ? txtStartMin.getText() : "00", 0);
//         int sSec = parseTime(txtStartSec != null ? txtStartSec.getText() : "00", 0);

//         LocalDate endDate = (dpEndDate != null && dpEndDate.getValue() != null)
//                 ? dpEndDate.getValue() : LocalDate.now().plusDays(1);
//         int eHour = parseTime(txtEndHour != null ? txtEndHour.getText() : "10", 10);
//         int eMin = parseTime(txtEndMin != null ? txtEndMin.getText() : "00", 0);
//         int eSec = parseTime(txtEndSec != null ? txtEndSec.getText() : "00", 0);

//         LocalDateTime startDateTime;
//         LocalDateTime endDateTime;
//         try {
//             startDateTime = startDate.atTime(sHour, sMin, sSec);
//             endDateTime = endDate.atTime(eHour, eMin, eSec);
//         } catch (DateTimeException e) {
//             showAlert(Alert.AlertType.WARNING, "Sai định dạng giờ", "Giờ phải từ 00–23, phút và giây từ 00–59!");
//             return null;
//         }

//         if (!endDateTime.isAfter(startDateTime)) {
//             showAlert(Alert.AlertType.WARNING, "Thời gian không hợp lệ", "Thời gian kết thúc phải sau thời gian bắt đầu đấu giá!");
//             return null;
//         }

//         if (!endDateTime.isAfter(LocalDateTime.now())) {
//             showAlert(Alert.AlertType.WARNING, "Thời gian không hợp lệ", "Thời gian kết thúc đấu giá phải lớn hơn thời điểm hiện tại!");
//             return null;
//         }

//         JsonObject payload = new JsonObject();
//         payload.addProperty("itemName", name);
//         payload.addProperty("startingPrice", startPrice);
//         payload.addProperty("stepPrice", stepPrice);
//         payload.addProperty("description", desc);
//         payload.addProperty("category", selectedCategory);
//         payload.addProperty("imageUrl", uploadedImagePath);
//         payload.addProperty("startTime", startDateTime.format(dateTimeFormatter));
//         payload.addProperty("endTime", endDateTime.format(dateTimeFormatter));
//         payload.addProperty("sellerId", UserSession.getUserId());
//         payload.addProperty("sellerUsername", getLoggedInUsername());
//         return payload;
//     }

//     private void populateForm(AuctionSummary p) {
//         txtProductName.setText(p.getItemName());
//         txtStartingPrice.setText(String.valueOf((long) p.getStartingPrice()));
//         txtStepPrice.setText(String.valueOf((long) p.getStepPrice()));
//         txtDescription.setText(p.getDescription() != null ? p.getDescription() : "");

//         selectedCategory = p.getCategory() != null ? p.getCategory() : "Art";
//         updateCategoryButtonsUI();

//         uploadedImagePath = p.getImageUrl() != null ? p.getImageUrl() : "";
//         if (!uploadedImagePath.isEmpty()) {
//             try {
//                 imgProductPreview.setImage(new Image(uploadedImagePath));
//             } catch (Exception e) {
//                 imgProductPreview.setImage(null);
//             }
//         } else {
//             imgProductPreview.setImage(null);
//         }

//         if (p.getEndTime() != null && !p.getEndTime().isEmpty()) {
//             try {
//                 LocalDateTime endDt = LocalDateTime.parse(p.getEndTime().replace(" ", "T"));
//                 dpEndDate.setValue(endDt.toLocalDate());
//                 if (txtEndHour != null) txtEndHour.setText(String.format("%02d", endDt.getHour()));
//                 if (txtEndMin != null) txtEndMin.setText(String.format("%02d", endDt.getMinute()));
//                 if (txtEndSec != null) txtEndSec.setText(String.format("%02d", endDt.getSecond()));
//             } catch (Exception ignored) {
//             }
//         }
//     }

//     private void clearForm() {
//         if (txtProductName != null) txtProductName.clear();
//         if (txtStartingPrice != null) txtStartingPrice.clear();
//         if (txtStepPrice != null) txtStepPrice.clear();
//         if (txtDescription != null) txtDescription.clear();
//         if (imgProductPreview != null) imgProductPreview.setImage(null);
//         if (dpStartDate != null) dpStartDate.setValue(LocalDate.now());
//         if (dpEndDate != null) dpEndDate.setValue(LocalDate.now().plusDays(1));
//         if (txtEndHour != null) txtEndHour.setText("10");
//         if (txtEndMin != null) txtEndMin.setText("00");
//         if (txtEndSec != null) txtEndSec.setText("00");
//         if (tableProducts != null) tableProducts.getSelectionModel().clearSelection();

//         uploadedImagePath = "";
//         selectedCategory = "Art";
//         updateCategoryButtonsUI();
//     }

//     private String getLoggedInUsername() {
//         if (UserSession.getUsername() != null && !UserSession.getUsername().isEmpty()) {
//             return UserSession.getUsername();
//         }
//         return "Guest";
//     }

//     private double parseAmount(String text) {
//         if (text == null || text.isBlank()) return 0;
//         String cleaned = text.trim().replaceAll("(?i)vnđ|vnd|\\s+", "");
//         if (cleaned.isEmpty() || cleaned.startsWith("-")) return 0;
//         try {
//             if (cleaned.matches("^\\d+\\.\\d{1,2}$")) {
//                 return Double.parseDouble(cleaned);
//             }
//             String digitsOnly = cleaned.replace(",", "").replace(".", "");
//             return Double.parseDouble(digitsOnly);
//         } catch (NumberFormatException e) {
//             return 0;
//         }
//     }

//     private int parseTime(String text, int defaultVal) {
//         try {
//             return Integer.parseInt(text.trim());
//         } catch (Exception e) {
//             return defaultVal;
//         }
//     }

//     private void showAlert(Alert.AlertType type, String title, String msg) {
//         Alert alert = new Alert(type);
//         alert.setTitle(title);
//         alert.setHeaderText(null);
//         alert.setContentText(msg);
//         alert.showAndWait();
//     }
// }