package com.auction.client.controller;

import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.lang.reflect.Type;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class QuanLySanPhamController {

    @FXML private TextField txtSearch;
    @FXML private Label lblTotalProducts;
    @FXML private Label lblActiveProducts;
    @FXML private Label lblPendingProducts;

    @FXML private TableView<ProductRow> tableProducts;
    @FXML private TableColumn<ProductRow, String> colId;
    @FXML private TableColumn<ProductRow, String> colName;
    @FXML private TableColumn<ProductRow, String> colCategory;
    @FXML private TableColumn<ProductRow, String> colCurrentPrice;
    @FXML private TableColumn<ProductRow, String> colSeller;
    @FXML private TableColumn<ProductRow, String> colStatus;
    @FXML private TableColumn<ProductRow, String> colEndTime;
    @FXML private TableColumn<ProductRow, Void> colAction;

    private final ObservableList<ProductRow> productList = FXCollections.observableArrayList();
    private FilteredList<ProductRow> filteredList;
    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final DateTimeFormatter inputFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final DateTimeFormatter displayFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final Gson gson = new Gson();

    public static class ProductRow {
        private String auctionId;
        private String itemId;
        private String itemName;
        private String description;
        private String category;
        private String imageUrl;
        private double startingPrice;
        private double currentHighestBid;
        private double stepPrice;
        private String startTime;
        private String endTime;
        private String status;
        private String sellerUsername;
        private String sellerId;

        public String getDisplayId() {
            if (itemId != null && !itemId.isBlank()) return itemId;
            return auctionId != null ? auctionId : "--";
        }

        public String getAuctionId() { return auctionId; }
        public String getItemId() { return itemId; }
        public String getItemName() { return itemName != null ? itemName : "Không tên"; }
        public String getDescription() { return description; }
        public String getCategory() { return category != null ? category.toUpperCase() : "OTHER"; }
        public String getImageUrl() { return imageUrl; }
        public double getStartingPrice() { return startingPrice; }
        public double getCurrentHighestBid() { return currentHighestBid; }
        public double getStepPrice() { return stepPrice; }
        public String getStartTime() { return startTime; }
        public String getEndTime() { return endTime; }
        public String getStatus() { return status; }

        public String getSellerDisplay() {
            if (sellerUsername != null && !sellerUsername.isBlank()) return sellerUsername;
            if (sellerId != null && !sellerId.isBlank()) return sellerId;
            return "Seller";
        }
    }

    @FXML
    public void initialize() {
        setupTableColumns();
        filteredList = new FilteredList<>(productList, p -> true);
        tableProducts.setItems(filteredList);

        loadProductsFromServer();
    }

    private void setupTableColumns() {
        colId.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDisplayId()));
        colName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getItemName()));
        colCategory.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory()));

        colCurrentPrice.setCellValueFactory(c -> {
            double price = Math.max(c.getValue().getStartingPrice(), c.getValue().getCurrentHighestBid());
            return new SimpleStringProperty(formatter.format(price) + " VND");
        });

        colSeller.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSellerDisplay()));
        colEndTime.setCellValueFactory(c -> new SimpleStringProperty(formatDisplayTime(c.getValue().getEndTime())));

        colStatus.setCellValueFactory(c -> new SimpleStringProperty(formatStatusLabel(c.getValue().getStatus())));
        colStatus.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label badge = new Label(item);
                badge.setPadding(new Insets(3, 8, 3, 8));
                badge.setStyle(switch (item) {
                    case "Chờ duyệt" -> "-fx-background-color: #fef3c7; -fx-text-fill: #d97706; -fx-background-radius: 10; -fx-font-size: 11px; -fx-font-weight: bold;";
                    case "Đang đấu giá" -> "-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-background-radius: 10; -fx-font-size: 11px; -fx-font-weight: bold;";
                    case "Đã từ chối" -> "-fx-background-color: #fee2e2; -fx-text-fill: #dc2626; -fx-background-radius: 10; -fx-font-size: 11px; -fx-font-weight: bold;";
                    default -> "-fx-background-color: #e2e8f0; -fx-text-fill: #475569; -fx-background-radius: 10; -fx-font-size: 11px; -fx-font-weight: bold;";
                });
                setGraphic(badge);
                setText(null);
            }
        });

        colAction.setCellFactory(param -> new TableCell<>() {
            private final Button btnDetail = new Button("Xem");
            private final Button btnDelete = new Button("Xóa");
            private final HBox actionBox = new HBox(5, btnDetail, btnDelete);

            {
                btnDetail.setStyle("-fx-background-color: #0284c7; -fx-text-fill: white; -fx-background-radius: 5; -fx-cursor: hand; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 4 7;");
                btnDelete.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-background-radius: 5; -fx-cursor: hand; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 4 7;");
                actionBox.setAlignment(Pos.CENTER);

                btnDetail.setOnAction(e -> {
                    int idx = getIndex();
                    if (idx >= 0 && idx < getTableView().getItems().size()) {
                        showProductDetail(getTableView().getItems().get(idx));
                    }
                });

                btnDelete.setOnAction(e -> {
                    int idx = getIndex();
                    if (idx >= 0 && idx < getTableView().getItems().size()) {
                        handleDeleteProduct(getTableView().getItems().get(idx));
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                } else {
                    setGraphic(actionBox);
                }
            }
        });
    }

    @FXML
    public void handleSearch() {
        if (filteredList == null) return;
        String keyword = (txtSearch != null && txtSearch.getText() != null)
                ? txtSearch.getText().trim().toLowerCase() : "";

        filteredList.setPredicate(item -> {
            if (keyword.isEmpty()) return true;
            return item.getDisplayId().toLowerCase().contains(keyword)
                    || item.getItemName().toLowerCase().contains(keyword)
                    || item.getCategory().toLowerCase().contains(keyword)
                    || item.getSellerDisplay().toLowerCase().contains(keyword)
                    || formatStatusLabel(item.getStatus()).toLowerCase().contains(keyword);
        });
    }

    @FXML
    public void handleRefresh() {
        loadProductsFromServer();
    }

    private void loadProductsFromServer() {
        new Thread(() -> {
            try {
                ApiRequest req = new ApiRequest("GET_ALL_AUCTIONS", "{}");
                ApiResponse res = ApiClient.getInstance().request(req);

                if (res != null && res.isSuccess() && res.getData() != null) {
                    Type listType = new TypeToken<List<ProductRow>>() {}.getType();
                    List<ProductRow> list = gson.fromJson(res.getData(), listType);
                    if (list == null) list = new ArrayList<>();

                    final List<ProductRow> finalList = list;
                    Platform.runLater(() -> {
                        productList.setAll(finalList);
                        updateSummaryCards();
                        handleSearch();
                    });
                }
            } catch (Exception e) {
                Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi tải dữ liệu", e.getMessage()));
            }
        }).start();
    }

    private void updateSummaryCards() {
        int total = productList.size();
        long active = productList.stream().filter(p -> isActive(p.getStatus())).count();
        long pending = productList.stream().filter(p -> isPending(p.getStatus())).count();

        if (lblTotalProducts != null) lblTotalProducts.setText(String.valueOf(total));
        if (lblActiveProducts != null) lblActiveProducts.setText(String.valueOf(active));
        if (lblPendingProducts != null) lblPendingProducts.setText(String.valueOf(pending));
    }

    private void handleDeleteProduct(ProductRow item) {
        if (item == null) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận xóa");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc chắn muốn xóa sản phẩm \"" + item.getItemName() + "\" không?");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) return;

        new Thread(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("auctionId", item.getAuctionId());
                payload.addProperty("itemId", item.getItemId());

                ApiRequest req = new ApiRequest("DELETE_AUCTION", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    if (res != null && res.isSuccess()) {
                        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã xóa sản phẩm \"" + item.getItemName() + "\"!");
                        loadProductsFromServer();
                    } else {
                        showAlert(Alert.AlertType.ERROR, "Thất bại",
                                res != null ? res.getMessage() : "Không thể xóa sản phẩm trên Server!");
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage()));
            }
        }).start();
    }

    private void showProductDetail(ProductRow item) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Chi tiết sản phẩm");
        dialog.setHeaderText(item.getItemName());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox content = new VBox(12);
        content.setPadding(new Insets(12));
        content.setPrefWidth(440);

        if (item.getImageUrl() != null && !item.getImageUrl().isBlank()) {
            try {
                ImageView img = new ImageView(new Image(item.getImageUrl(), 400, 190, true, true));
                content.getChildren().add(img);
            } catch (Exception ignored) {
            }
        }

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(8);
        grid.addRow(0, new Label("ID:"), new Label(item.getDisplayId()));
        grid.addRow(1, new Label("Người bán:"), new Label(item.getSellerDisplay()));
        grid.addRow(2, new Label("Loại:"), new Label(item.getCategory()));
        grid.addRow(3, new Label("Giá khởi điểm:"), new Label(formatter.format(item.getStartingPrice()) + " VND"));
        grid.addRow(4, new Label("Giá hiện tại:"), new Label(formatter.format(Math.max(item.getStartingPrice(), item.getCurrentHighestBid())) + " VND"));
        grid.addRow(5, new Label("Bước giá:"), new Label(formatter.format(item.getStepPrice()) + " VND"));
        grid.addRow(6, new Label("Kết thúc:"), new Label(formatDisplayTime(item.getEndTime())));
        grid.addRow(7, new Label("Trạng thái:"), new Label(formatStatusLabel(item.getStatus())));

        TextArea txtDesc = new TextArea(
                item.getDescription() != null && !item.getDescription().isBlank()
                        ? item.getDescription() : "Không có mô tả."
        );
        txtDesc.setEditable(false);
        txtDesc.setWrapText(true);
        txtDesc.setPrefHeight(85);

        content.getChildren().addAll(grid, new Label("Mô tả sản phẩm:"), txtDesc);
        dialog.getDialogPane().setContent(content);
        dialog.showAndWait();
    }

    private boolean isPending(String status) {
        return status != null && ("PENDING".equalsIgnoreCase(status) || "Chờ duyệt".equalsIgnoreCase(status));
    }

    private boolean isActive(String status) {
        return status != null && ("OPEN".equalsIgnoreCase(status) || "RUNNING".equalsIgnoreCase(status) || "ACTIVE".equalsIgnoreCase(status));
    }

    private String formatStatusLabel(String status) {
        if (isPending(status)) return "Chờ duyệt";
        if (isActive(status)) return "Đang đấu giá";
        if (status != null && ("CANCELED".equalsIgnoreCase(status) || "REJECTED".equalsIgnoreCase(status))) {
            return "Đã từ chối";
        }
        return "Đã kết thúc";
    }

    private String formatDisplayTime(String raw) {
        if (raw == null || raw.isBlank() || "null".equalsIgnoreCase(raw)) return "--";
        try {
            String normalized = raw.trim().replace("T", " ");
            if (normalized.length() > 19) normalized = normalized.substring(0, 19);
            LocalDateTime dt = LocalDateTime.parse(normalized, inputFmt);
            return dt.format(displayFmt);
        } catch (Exception e) {
            return raw;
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