package com.auction.client.controller;

import com.auction.common.dto.AuctionSummary;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import javafx.application.Platform;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.lang.reflect.Type;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class QuanLySanPhamController {

    @FXML private TextField txtSearch;
    @FXML private Label lblTotalProducts;
    @FXML private Label lblActiveProducts;
    @FXML private Label lblPendingProducts;

    @FXML private TableView<AuctionSummary> tableProducts;
    @FXML private TableColumn<AuctionSummary, Number> colId;
    @FXML private TableColumn<AuctionSummary, String> colName;
    @FXML private TableColumn<AuctionSummary, String> colCategory;
    @FXML private TableColumn<AuctionSummary, String> colCurrentPrice;
    @FXML private TableColumn<AuctionSummary, String> colSeller;
    @FXML private TableColumn<AuctionSummary, String> colStatus;
    @FXML private TableColumn<AuctionSummary, String> colEndTime;
    @FXML private TableColumn<AuctionSummary, Void> colAction;

    private final ObservableList<AuctionSummary> productList = FXCollections.observableArrayList();
    private FilteredList<AuctionSummary> filteredData;
    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final Gson gson = new Gson();

    @FXML
    public void initialize() {
        setupColumns();
        filteredData = new FilteredList<>(productList, p -> true);
        if (tableProducts != null) {
            tableProducts.setItems(filteredData);
        }
        loadData();
    }

    private void setupColumns() {
        if (colId != null) {
            colId.setCellValueFactory(cell -> {
                try {
                    return new SimpleIntegerProperty(Integer.parseInt(cell.getValue().getItemId()));
                } catch (Exception e) {
                    return new SimpleIntegerProperty(productList.indexOf(cell.getValue()) + 1);
                }
            });
        }
        if (colName != null) {
            colName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getItemName()));
        }
        if (colCategory != null) {
            colCategory.setCellValueFactory(cell -> {
                String cat = cell.getValue().getCategory();
                return new SimpleStringProperty(cat != null && !cat.isEmpty() ? cat : "Khác");
            });
        }
        if (colCurrentPrice != null) {
            colCurrentPrice.setCellValueFactory(cell ->
                    new SimpleStringProperty(formatter.format(cell.getValue().getCurrentHighestBid()) + " VNĐ"));
        }
        if (colSeller != null) {
            colSeller.setCellValueFactory(cell -> {
                String leader = cell.getValue().getLeadingBidderUsername();
                return new SimpleStringProperty(leader != null && !leader.isEmpty() ? leader : "--");
            });
        }
        if (colStatus != null) {
            colStatus.setCellValueFactory(cell -> new SimpleStringProperty(formatStatus(cell.getValue())));
        }
        if (colEndTime != null) {
            colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getEndTime()));
        }
        if (colAction != null) {
            colAction.setCellFactory(param -> new TableCell<>() {
                private final Button btnDelete = new Button("Xóa");

                {
                    btnDelete.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 4 12;");
                    btnDelete.setOnAction(event -> {
                        AuctionSummary selected = getTableView().getItems().get(getIndex());
                        handleDeleteProduct(selected);
                    });
                }

                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty) {
                        setGraphic(null);
                    } else {
                        HBox box = new HBox(btnDelete);
                        box.setAlignment(Pos.CENTER);
                        setGraphic(box);
                    }
                }
            });
        }
    }

    @FXML
    public void loadData() {
        new Thread(() -> {
            List<AuctionSummary> fetched = new ArrayList<>();
            try {
                ApiResponse res = ApiClient.getInstance().request(new ApiRequest("GET_ALL_AUCTIONS", "{}"));
                if (res != null && res.isSuccess() && res.getData() != null) {
                    Type listType = new TypeToken<List<AuctionSummary>>() {}.getType();
                    List<AuctionSummary> list = gson.fromJson(res.getData(), listType);
                    if (list != null) fetched.addAll(list);
                }
            } catch (Exception e) {
                System.err.println("Không tải được danh sách sản phẩm Admin: " + e.getMessage());
            }

            LocalDateTime now = LocalDateTime.now();
            long activeCount = fetched.stream().filter(p -> {
                String st = p.getStatus() != null ? p.getStatus() : "";
                boolean isOpen = "OPEN".equalsIgnoreCase(st) || "RUNNING".equalsIgnoreCase(st);
                LocalDateTime end = parseDateTime(p.getEndTime());
                return isOpen && (end == null || end.isAfter(now));
            }).count();

            long pendingCount = fetched.stream().filter(p -> {
                LocalDateTime start = parseDateTime(p.getStartTime());
                return start != null && start.isAfter(now);
            }).count();

            Platform.runLater(() -> {
                productList.setAll(fetched);
                if (lblTotalProducts != null) lblTotalProducts.setText(String.valueOf(fetched.size()));
                if (lblActiveProducts != null) lblActiveProducts.setText(String.valueOf(activeCount));
                if (lblPendingProducts != null) lblPendingProducts.setText(String.valueOf(pendingCount));
                handleSearch();
            });
        }).start();
    }

    @FXML
    private void handleSearch() {
        if (filteredData == null) return;
        String keyword = (txtSearch != null && txtSearch.getText() != null)
                ? txtSearch.getText().trim().toLowerCase() : "";

        filteredData.setPredicate(p -> {
            if (keyword.isEmpty()) return true;
            String name = p.getItemName() != null ? p.getItemName().toLowerCase() : "";
            String cat = p.getCategory() != null ? p.getCategory().toLowerCase() : "";
            String status = formatStatus(p).toLowerCase();
            return name.contains(keyword) || cat.contains(keyword) || status.contains(keyword);
        });
    }

    @FXML
    private void handleRefresh() {
        if (txtSearch != null) txtSearch.clear();
        loadData();
    }

    private void handleDeleteProduct(AuctionSummary product) {
        if (product == null) return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận xóa sản phẩm");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc chắn muốn xóa sản phẩm \"" + product.getItemName() + "\" không?");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            new Thread(() -> {
                try {
                    JsonObject payload = new JsonObject();
                    payload.addProperty("auctionId", product.getAuctionId());
                    payload.addProperty("itemId", product.getItemId());
                    payload.addProperty("adminAction", true);

                    ApiResponse res = ApiClient.getInstance().request(new ApiRequest("DELETE_AUCTION", gson.toJson(payload)));
                    Platform.runLater(() -> {
                        if (res != null && res.isSuccess()) {
                            loadData();
                        } else {
                            Alert err = new Alert(Alert.AlertType.ERROR);
                            err.setHeaderText(null);
                            err.setContentText(res != null && res.getMessage() != null ? res.getMessage() : "Không thể xóa sản phẩm!");
                            err.showAndWait();
                        }
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();
        }
    }

    private String formatStatus(AuctionSummary a) {
        String st = a.getStatus() != null ? a.getStatus() : "";
        LocalDateTime end = parseDateTime(a.getEndTime());
        if ("CANCELED".equalsIgnoreCase(st)) return "Đã hủy";
        if ("FINISHED".equalsIgnoreCase(st) || "PAID".equalsIgnoreCase(st) || (end != null && !end.isAfter(LocalDateTime.now()))) {
            return "Đã kết thúc";
        }
        return "Đang hoạt động";
    }

    private LocalDateTime parseDateTime(String text) {
        if (text == null || text.isBlank()) return null;
        try {
            return LocalDateTime.parse(text.trim().replace(" ", "T"));
        } catch (Exception e) {
            return null;
        }
    }
}