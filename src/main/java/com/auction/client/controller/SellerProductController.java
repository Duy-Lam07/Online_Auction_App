package com.auction.client.controller;

import com.auction.client.session.UserSession;
import com.auction.common.dto.AuctionSummary;
import com.auction.common.model.users.User;
import com.auction.common.util.ImageSyncUtil;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;

import java.io.File;
import java.text.DecimalFormat;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class SellerProductController {

    private static final long MAX_ALLOWED_PRICE = 10_000_000_000_000L; // Tối đa 10.000 tỷ VNĐ, tránh tràn BIGINT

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

    @FXML private Button btnAddProduct;
    @FXML private Button btnUpdateProduct;
    @FXML private Button btnDeleteProduct;
    @FXML private Button btnBackToMain;

    @FXML private TableView<AuctionSummary> tableProducts;
    @FXML private TableColumn<AuctionSummary, String> colProductName;
    @FXML private TableColumn<AuctionSummary, String> colStartingPrice;
    @FXML private TableColumn<AuctionSummary, String> colEndTime;
    @FXML private TableColumn<AuctionSummary, String> colStatus;
    @FXML private TableColumn<AuctionSummary, String> colCurrentPrice;

    private String selectedCategory = "Art";
    private String uploadedImagePath = "";
    private String uploadedImageBase64 = "";
    private String uploadedImageExt = "";
    private boolean isAddingProduct = false;
    private boolean isUpdatingProduct = false;
    private boolean isDeletingProduct = false;
    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final Gson gson = new Gson();

    @FXML
    public void initialize() {
        if (colProductName != null) {
            colProductName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getItemName()));
        }
        if (colStartingPrice != null) {
            colStartingPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getStartingPrice()) + " VNĐ"));
        }
        if (colEndTime != null) {
            colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getEndTime()));
        }
        if (colStatus != null) {
            colStatus.setCellValueFactory(cell -> {
                AuctionSummary item = cell.getValue();
                String st = item.getStatus();
                if ("PENDING".equalsIgnoreCase(st)) return new SimpleStringProperty("Chờ Admin duyệt");
                if ("REJECTED".equalsIgnoreCase(st)) return new SimpleStringProperty("Bị từ chối");
                if ("CANCELED".equalsIgnoreCase(st)) return new SimpleStringProperty("Đã hủy");
                if (isAuctionEnded(item)) return new SimpleStringProperty("Đã kết thúc");
                if ("OPEN".equalsIgnoreCase(st)) return new SimpleStringProperty("Chờ mở phiên");
                if ("RUNNING".equalsIgnoreCase(st)) return new SimpleStringProperty("Đang đấu giá");
                return new SimpleStringProperty(st != null ? st : "");
            });
        }
        if (colCurrentPrice != null) {
            colCurrentPrice.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getCurrentHighestBid()) + " VNĐ"));
        }

        if (dpStartDate != null) dpStartDate.setValue(LocalDate.now());
        if (dpEndDate != null) dpEndDate.setValue(LocalDate.now().plusDays(1));

        if (tableProducts != null) {
            tableProducts.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal != null) {
                    populateForm(newVal);
                }
                updateActionButtonsState(newVal);
            });
        }

        updateCategoryButtonsUI();
        updateActionButtonsState(null);
        loadProductData();
        SceneNavigator.bindEscapeAction(txtProductName, () -> handleBackToMain(null));
    }

    private String getCurrentUserIdString() {
        User u = UserSession.getInstance().getCurrentUser();
        if (u != null && u.getId() != null && !u.getId().isBlank()) {
            return u.getId();
        }
        return String.valueOf(UserSession.getInstance().getUserId());
    }

    private boolean isAuctionEnded(AuctionSummary p) {
        if (p == null) return false;
        String st = p.getStatus() != null ? p.getStatus().trim() : "";
        if ("FINISHED".equalsIgnoreCase(st)
                || "PAID".equalsIgnoreCase(st)
                || "CLOSED".equalsIgnoreCase(st)
                || "CANCELED".equalsIgnoreCase(st)
                || "Đã kết thúc".equalsIgnoreCase(st)) {
            return true;
        }
        String endStr = p.getEndTime();
        if (endStr != null && !endStr.isBlank()) {
            try {
                LocalDateTime endDt = LocalDateTime.parse(endStr.trim().replace(" ", "T"));
                if (!endDt.isAfter(LocalDateTime.now())) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    private boolean hasPlacedBids(AuctionSummary p) {
        if (p == null) return false;
        return p.getCurrentHighestBid() > p.getStartingPrice();
    }

    private void updateActionButtonsState(AuctionSummary selected) {
        if (selected == null) {
            if (btnAddProduct != null) {
                btnAddProduct.setText("Thêm sản phẩm");
                btnAddProduct.setDisable(isAddingProduct);
            }
            if (btnUpdateProduct != null) {
                btnUpdateProduct.setDisable(true);
            }
            if (btnDeleteProduct != null) {
                btnDeleteProduct.setDisable(true);
            }
            return;
        }

        boolean ended = isAuctionEnded(selected);
        boolean bidded = hasPlacedBids(selected);
        boolean canModify = !ended && !bidded;

        if (btnAddProduct != null) {
            btnAddProduct.setText(ended ? "Đăng phiên mới" : "Thêm sản phẩm");
            btnAddProduct.setDisable(isAddingProduct);
        }
        if (btnUpdateProduct != null) {
            btnUpdateProduct.setDisable(isUpdatingProduct || !canModify);
        }
        if (btnDeleteProduct != null) {
            btnDeleteProduct.setDisable(isDeletingProduct || !canModify);
        }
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

        boolean isArt = "Art".equalsIgnoreCase(selectedCategory)
                || "ARTS".equalsIgnoreCase(selectedCategory);
        boolean isElectronic = "Electronic".equalsIgnoreCase(selectedCategory)
                || "ELECTRONICS".equalsIgnoreCase(selectedCategory);
        boolean isVehicle = "Vehicle".equalsIgnoreCase(selectedCategory)
                || "VEHICLES".equalsIgnoreCase(selectedCategory);

        if (btnArt != null) btnArt.setStyle(isArt ? activeStyle : inactiveStyle);
        if (btnElectronic != null) btnElectronic.setStyle(isElectronic ? activeStyle : inactiveStyle);
        if (btnVehicle != null) btnVehicle.setStyle(isVehicle ? activeStyle : inactiveStyle);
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
            try {
                uploadedImageBase64 = ImageSyncUtil.encodeFileToBase64(selectedFile);
                uploadedImageExt = ImageSyncUtil.getFileExtension(selectedFile);
                uploadedImagePath = selectedFile.toURI().toString();

                if (imgProductPreview != null) {
                    imgProductPreview.setImage(new Image(uploadedImagePath));
                }
            } catch (Exception e) {
                uploadedImageBase64 = "";
                uploadedImageExt = "";
                showAlert(Alert.AlertType.WARNING, "Lỗi chọn ảnh", e.getMessage());
            }
        }
    }

    @FXML
    private void handleAddProduct(ActionEvent event) {
        if (isAddingProduct) return;

        JsonObject payload = buildPayloadFromInput();
        if (payload == null) return;

        isAddingProduct = true;
        if (btnAddProduct != null) btnAddProduct.setDisable(true);

        CompletableFuture.runAsync(() -> {
            try {
                ApiRequest req = new ApiRequest("CREATE_PRODUCT", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    isAddingProduct = false;
                    if (btnAddProduct != null) btnAddProduct.setDisable(false);

                    if (res != null && res.isSuccess()) {
                        boolean pendingApproval = "PENDING_APPROVAL".equalsIgnoreCase(res.getMessage());
                        if (!pendingApproval && res.getData() != null && !res.getData().isBlank()) {
                            try {
                                JsonObject dataObj = gson.fromJson(res.getData(), JsonObject.class);
                                if (dataObj != null && dataObj.has("requiresApproval")) {
                                    pendingApproval = dataObj.get("requiresApproval").getAsBoolean();
                                }
                            } catch (Exception ignored) {
                            }
                        }

                        if (pendingApproval) {
                            showAlert(
                                    Alert.AlertType.INFORMATION,
                                    "Chờ Admin phê duyệt",
                                    "Sản phẩm đã được tạo thành công!\nDo chế độ duyệt sản phẩm đang bật, sản phẩm cần chờ Admin phê duyệt trước khi mở bán đấu giá."
                            );
                        } else {
                            showAlert(
                                    Alert.AlertType.INFORMATION,
                                    "Thành công",
                                    "Đã thêm sản phẩm và tự động mở bán đấu giá thành công!"
                            );
                        }
                        clearForm();
                        loadProductData();
                    } else {
                        showAlert(Alert.AlertType.ERROR, "Lỗi", res != null ? res.getMessage() : "Không thể tạo phiên đấu giá!");
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    isAddingProduct = false;
                    if (btnAddProduct != null) btnAddProduct.setDisable(false);
                    showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage());
                });
            }
        });
    }

    @FXML
    private void handleUpdateProduct(ActionEvent event) {
        if (isUpdatingProduct) return;

        AuctionSummary selected = tableProducts != null ? tableProducts.getSelectionModel().getSelectedItem() : null;
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm trong bảng để cập nhật!");
            return;
        }

        if (isAuctionEnded(selected) || hasPlacedBids(selected)) {
            updateActionButtonsState(selected);
            showAlert(Alert.AlertType.WARNING, "Không thể cập nhật",
                    "Phiên đấu giá đã kết thúc hoặc đã có người đặt giá, không thể chỉnh sửa!\nNếu muốn mở bán lại, hãy chọn ngày giờ mới và bấm \"Đăng phiên mới\".");
            return;
        }

        JsonObject payload = buildPayloadFromInput();
        if (payload == null) return;
        payload.addProperty("itemId", selected.getItemId());

        isUpdatingProduct = true;
        if (btnUpdateProduct != null) btnUpdateProduct.setDisable(true);

        CompletableFuture.runAsync(() -> {
            try {
                ApiRequest req = new ApiRequest("UPDATE_PRODUCT", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    isUpdatingProduct = false;
                    updateActionButtonsState(tableProducts != null ? tableProducts.getSelectionModel().getSelectedItem() : null);

                    if (res != null && res.isSuccess()) {
                        loadProductData();
                        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Cập nhật thông tin sản phẩm thành công!");
                    } else {
                        showAlert(Alert.AlertType.ERROR, "Lỗi", res != null ? res.getMessage() : "Không thể cập nhật sản phẩm!");
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    isUpdatingProduct = false;
                    updateActionButtonsState(tableProducts != null ? tableProducts.getSelectionModel().getSelectedItem() : null);
                    showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage());
                });
            }
        });
    }

    @FXML
    private void handleDeleteProduct(ActionEvent event) {
        if (isDeletingProduct) return;

        AuctionSummary selected = tableProducts != null ? tableProducts.getSelectionModel().getSelectedItem() : null;
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng chọn 1 sản phẩm cần xóa trong bảng!");
            return;
        }

        if (isAuctionEnded(selected) || hasPlacedBids(selected)) {
            updateActionButtonsState(selected);
            showAlert(Alert.AlertType.WARNING, "Không thể xóa",
                    "Phiên đấu giá đã kết thúc hoặc đã có người đặt giá, không thể xóa khỏi lịch sử hệ thống!");
            return;
        }

        JsonObject payload = new JsonObject();
        payload.addProperty("sellerId", getCurrentUserIdString());
        JsonArray itemIds = new JsonArray();
        itemIds.add(selected.getItemId());
        payload.add("itemIds", itemIds);

        isDeletingProduct = true;
        if (btnDeleteProduct != null) btnDeleteProduct.setDisable(true);

        CompletableFuture.runAsync(() -> {
            try {
                ApiRequest req = new ApiRequest("DELETE_ITEMS", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    isDeletingProduct = false;
                    updateActionButtonsState(tableProducts != null ? tableProducts.getSelectionModel().getSelectedItem() : null);

                    if (res != null && res.isSuccess()) {
                        clearForm();
                        loadProductData();
                        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã xóa sản phẩm thành công!");
                    } else {
                        showAlert(Alert.AlertType.ERROR, "Lỗi", res != null ? res.getMessage() : "Không thể xóa sản phẩm!");
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    isDeletingProduct = false;
                    updateActionButtonsState(tableProducts != null ? tableProducts.getSelectionModel().getSelectedItem() : null);
                    showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage());
                });
            }
        });
    }

    @FXML
    private void handleBackToMain(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/view/main.fxml"));
            Parent root = loader.load();
            Scene scene = (txtProductName != null && txtProductName.getScene() != null)
                    ? txtProductName.getScene()
                    : (event != null && event.getSource() instanceof Node node ? node.getScene() : null);
            if (scene != null) {
                scene.setRoot(root);
            }
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể quay lại màn hình chính!");
        }
    }

    private void loadProductData() {
        if (tableProducts == null) return;

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("userId", getCurrentUserIdString());

                ApiRequest req = new ApiRequest("GET_MY_PRODUCTS", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                if (res != null && res.isSuccess() && res.getData() != null) {
                    JsonArray arr = gson.fromJson(res.getData(), JsonArray.class);
                    List<AuctionSummary> list = new ArrayList<>();
                    if (arr != null) {
                        for (JsonElement el : arr) {
                            if (!el.isJsonObject()) continue;
                            JsonObject obj = el.getAsJsonObject();
                            if (!obj.has("itemName") && obj.has("name") && !obj.get("name").isJsonNull()) {
                                obj.addProperty("itemName", obj.get("name").getAsString());
                            }
                            if (!obj.has("startingPrice") && obj.has("currentHighestBid") && !obj.get("currentHighestBid").isJsonNull()) {
                                obj.addProperty("startingPrice", obj.get("currentHighestBid").getAsDouble());
                            }
                            list.add(gson.fromJson(obj, AuctionSummary.class));
                        }
                    }

                    Platform.runLater(() -> {
                        ObservableList<AuctionSummary> observableList = FXCollections.observableArrayList(list);
                        tableProducts.setItems(observableList);
                        tableProducts.refresh();
                        updateActionButtonsState(tableProducts.getSelectionModel().getSelectedItem());
                    });
                }
            } catch (Exception e) {
                System.err.println("[SellerProductController] Không tải được danh sách sản phẩm Seller: " + e.getMessage());
            }
        });
    }

    private JsonObject buildPayloadFromInput() {
        String name = txtProductName != null ? txtProductName.getText().trim() : "";
        String startPriceStr = txtStartingPrice != null ? txtStartingPrice.getText().trim() : "";
        String stepPriceStr = txtStepPrice != null ? txtStepPrice.getText().trim() : "";
        String desc = txtDescription != null ? txtDescription.getText().trim() : "";

        if (name.isEmpty() || startPriceStr.isEmpty() || stepPriceStr.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng điền đầy đủ tên, giá khởi điểm và bước giá!");
            return null;
        }

        double startPrice = parseAmount(startPriceStr);
        double stepPrice = parseAmount(stepPriceStr);

        if (startPrice <= 0 || stepPrice <= 0) {
            showAlert(Alert.AlertType.WARNING, "Giá trị không hợp lệ",
                    "Giá khởi điểm và bước giá phải là số hợp lệ, lớn hơn 0 và không vượt quá "
                            + formatter.format(MAX_ALLOWED_PRICE) + " VNĐ!");
            return null;
        }

        LocalDate startDate = (dpStartDate != null && dpStartDate.getValue() != null)
                ? dpStartDate.getValue() : LocalDate.now();
        int sHour = parseTime(txtStartHour != null ? txtStartHour.getText() : "00", 0);
        int sMin = parseTime(txtStartMin != null ? txtStartMin.getText() : "00", 0);
        int sSec = parseTime(txtStartSec != null ? txtStartSec.getText() : "00", 0);

        LocalDate endDate = (dpEndDate != null && dpEndDate.getValue() != null)
                ? dpEndDate.getValue() : LocalDate.now().plusDays(1);
        int eHour = parseTime(txtEndHour != null ? txtEndHour.getText() : "10", 10);
        int eMin = parseTime(txtEndMin != null ? txtEndMin.getText() : "00", 0);
        int eSec = parseTime(txtEndSec != null ? txtEndSec.getText() : "00", 0);

        LocalDateTime startDateTime;
        LocalDateTime endDateTime;
        try {
            startDateTime = startDate.atTime(sHour, sMin, sSec);
            endDateTime = endDate.atTime(eHour, eMin, eSec);
        } catch (DateTimeException e) {
            showAlert(Alert.AlertType.WARNING, "Sai định dạng giờ", "Giờ phải từ 00–23, phút và giây từ 00–59!");
            return null;
        }

        if (!endDateTime.isAfter(startDateTime)) {
            showAlert(Alert.AlertType.WARNING, "Thời gian không hợp lệ", "Thời gian kết thúc phải sau thời gian bắt đầu đấu giá!");
            return null;
        }

        if (!endDateTime.isAfter(LocalDateTime.now())) {
            showAlert(Alert.AlertType.WARNING, "Thời gian không hợp lệ", "Thời gian kết thúc đấu giá phải lớn hơn thời điểm hiện tại!");
            return null;
        }

        JsonObject payload = new JsonObject();
        payload.addProperty("sellerId", getCurrentUserIdString());
        payload.addProperty("name", name);
        payload.addProperty("category", selectedCategory);
        payload.addProperty("description", desc);
        payload.addProperty("imageUrl", uploadedImagePath);
        if (!uploadedImageBase64.isEmpty()) {
            payload.addProperty("imageBase64", uploadedImageBase64);
            payload.addProperty("imageExt", uploadedImageExt);
        }
        payload.addProperty("startPrice", startPrice);
        payload.addProperty("stepPrice", stepPrice);
        payload.addProperty("startTime", startDateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        payload.addProperty("endTime", endDateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        return payload;
    }

    private void populateForm(AuctionSummary p) {
        if (txtProductName != null) txtProductName.setText(p.getItemName());
        if (txtStartingPrice != null) txtStartingPrice.setText(String.valueOf((long) p.getStartingPrice()));
        if (txtStepPrice != null) txtStepPrice.setText(String.valueOf((long) p.getStepPrice()));
        if (txtDescription != null) txtDescription.setText(p.getDescription() != null ? p.getDescription() : "");

        selectedCategory = p.getCategory() != null ? p.getCategory() : "Art";
        updateCategoryButtonsUI();

        uploadedImagePath = p.getImageUrl() != null ? p.getImageUrl() : "";
        uploadedImageBase64 = "";
        uploadedImageExt = "";
        ImageSyncUtil.loadIntoImageView(uploadedImagePath, imgProductPreview);

        fillDateTimeFields(p.getStartTime(), dpStartDate, txtStartHour, txtStartMin, txtStartSec);
        fillDateTimeFields(p.getEndTime(), dpEndDate, txtEndHour, txtEndMin, txtEndSec);

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject reqPayload = new JsonObject();
                reqPayload.addProperty("itemId", p.getItemId());
                reqPayload.addProperty("sellerId", getCurrentUserIdString());

                ApiResponse res = ApiClient.getInstance().request(
                        new ApiRequest("GET_EDITABLE_PRODUCT", gson.toJson(reqPayload)));
                if (res != null && res.isSuccess() && res.getData() != null) {
                    JsonObject dto = gson.fromJson(res.getData(), JsonObject.class);
                    if (dto != null) {
                        Platform.runLater(() -> {
                            if (dto.has("startingPrice") && txtStartingPrice != null) {
                                txtStartingPrice.setText(String.valueOf(Math.round(dto.get("startingPrice").getAsDouble())));
                            }
                            if (dto.has("stepPrice") && txtStepPrice != null) {
                                txtStepPrice.setText(String.valueOf(Math.round(dto.get("stepPrice").getAsDouble())));
                            }
                        });
                    }
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void fillDateTimeFields(String dtStr, DatePicker dp, TextField hField, TextField mField, TextField sField) {
        if (dtStr == null || dtStr.isBlank()) return;
        try {
            LocalDateTime dt = LocalDateTime.parse(dtStr.trim().replace(" ", "T"));
            if (dp != null) dp.setValue(dt.toLocalDate());
            if (hField != null) hField.setText(String.format("%02d", dt.getHour()));
            if (mField != null) mField.setText(String.format("%02d", dt.getMinute()));
            if (sField != null) sField.setText(String.format("%02d", dt.getSecond()));
        } catch (Exception ignored) {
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
        if (txtStartHour != null) txtStartHour.setText("00");
        if (txtStartMin != null) txtStartMin.setText("00");
        if (txtStartSec != null) txtStartSec.setText("00");
        if (txtEndHour != null) txtEndHour.setText("10");
        if (txtEndMin != null) txtEndMin.setText("00");
        if (txtEndSec != null) txtEndSec.setText("00");
        if (tableProducts != null) tableProducts.getSelectionModel().clearSelection();

        uploadedImagePath = "";
        uploadedImageBase64 = "";
        uploadedImageExt = "";
        selectedCategory = "Art";
        updateCategoryButtonsUI();
        updateActionButtonsState(null);
    }

    private double parseAmount(String text) {
        if (text == null || text.isBlank()) return 0;
        String cleaned = text.trim().replaceAll("(?i)vnđ|vnd|\\s+", "");
        if (cleaned.isEmpty() || cleaned.startsWith("-")) return 0;
        try {
            if (cleaned.matches("^\\d+\\.\\d{1,2}$")) {
                double val = Double.parseDouble(cleaned);
                return val > MAX_ALLOWED_PRICE ? 0 : val;
            }
            String digitsOnly = cleaned.replace(",", "").replace(".", "");
            if (digitsOnly.length() > 14) {
                return 0;
            }
            double val = Double.parseDouble(digitsOnly);
            return val > MAX_ALLOWED_PRICE ? 0 : val;
        } catch (NumberFormatException e) {
            return 0;
        }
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