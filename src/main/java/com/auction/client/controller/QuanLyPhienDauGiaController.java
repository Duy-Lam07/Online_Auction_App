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

public class QuanLyPhienDauGiaController {

    @FXML private Label lblOngoing;
    @FXML private Label lblUpcoming;
    @FXML private Label lblEnded;
    @FXML private Label lblCancelled;

    @FXML private TableView<AuctionSummary> tableAuctions;
    @FXML private TableColumn<AuctionSummary, Number> colId;
    @FXML private TableColumn<AuctionSummary, String> colProduct;
    @FXML private TableColumn<AuctionSummary, String> colSeller;
    @FXML private TableColumn<AuctionSummary, String> colCurrentPrice;
    @FXML private TableColumn<AuctionSummary, String> colStatus;
    @FXML private TableColumn<AuctionSummary, String> colEndTime;
    @FXML private TableColumn<AuctionSummary, Void> colAction;

    private final ObservableList<AuctionSummary> auctionList = FXCollections.observableArrayList();
    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final Gson gson = new Gson();

    @FXML
    public void initialize() {
        setupColumns();
        if (tableAuctions != null) {
            tableAuctions.setItems(auctionList);
        }
        loadData();
    }

    private void setupColumns() {
        if (colId != null) {
            colId.setCellValueFactory(cell -> {
                try {
                    return new SimpleIntegerProperty(Integer.parseInt(cell.getValue().getAuctionId()));
                } catch (Exception e) {
                    return new SimpleIntegerProperty(auctionList.indexOf(cell.getValue()) + 1);
                }
            });
        }
        if (colProduct != null) {
            colProduct.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getItemName()));
        }
        if (colSeller != null) {
            colSeller.setCellValueFactory(cell -> {
                String leader = cell.getValue().getLeadingBidderUsername();
                return new SimpleStringProperty(leader != null && !leader.isEmpty() ? leader : "Chưa có bid");
            });
        }
        if (colCurrentPrice != null) {
            colCurrentPrice.setCellValueFactory(cell ->
                    new SimpleStringProperty(formatter.format(cell.getValue().getCurrentHighestBid()) + " VNĐ"));
        }
        if (colStatus != null) {
            colStatus.setCellValueFactory(cell -> new SimpleStringProperty(formatStatus(cell.getValue())));
        }
        if (colEndTime != null) {
            colEndTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getEndTime()));
        }
        if (colAction != null) {
            colAction.setCellFactory(param -> new TableCell<>() {
                private final Button btnCancel = new Button("Hủy phiên");

                {
                    btnCancel.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 4 10;");
                    btnCancel.setOnAction(event -> {
                        AuctionSummary selected = getTableView().getItems().get(getIndex());
                        handleCancelAuction(selected);
                    });
                }

                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || getIndex() >= getTableView().getItems().size()) {
                        setGraphic(null);
                    } else {
                        AuctionSummary current = getTableView().getItems().get(getIndex());
                        String st = current.getStatus() != null ? current.getStatus() : "";
                        boolean canCancel = "OPEN".equalsIgnoreCase(st) || "RUNNING".equalsIgnoreCase(st);
                        btnCancel.setDisable(!canCancel);
                        HBox box = new HBox(btnCancel);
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
                System.err.println("Không tải được danh sách phiên đấu giá: " + e.getMessage());
            }

            LocalDateTime now = LocalDateTime.now();
            long ongoing = 0, upcoming = 0, ended = 0, cancelled = 0;

            for (AuctionSummary a : fetched) {
                String st = a.getStatus() != null ? a.getStatus() : "";
                LocalDateTime start = parseDateTime(a.getStartTime());
                LocalDateTime end = parseDateTime(a.getEndTime());

                if ("CANCELED".equalsIgnoreCase(st)) {
                    cancelled++;
                } else if ("FINISHED".equalsIgnoreCase(st) || "PAID".equalsIgnoreCase(st) || (end != null && !end.isAfter(now))) {
                    ended++;
                } else if (start != null && start.isAfter(now)) {
                    upcoming++;
                } else {
                    ongoing++;
                }
            }

            final long fOngoing = ongoing;
            final long fUpcoming = upcoming;
            final long fEnded = ended;
            final long fCancelled = cancelled;

            Platform.runLater(() -> {
                auctionList.setAll(fetched);
                if (lblOngoing != null) lblOngoing.setText(String.valueOf(fOngoing));
                if (lblUpcoming != null) lblUpcoming.setText(String.valueOf(fUpcoming));
                if (lblEnded != null) lblEnded.setText(String.valueOf(fEnded));
                if (lblCancelled != null) lblCancelled.setText(String.valueOf(fCancelled));
            });
        }).start();
    }

    @FXML
    private void handleRefresh() {
        loadData();
    }

    private void handleCancelAuction(AuctionSummary auction) {
        if (auction == null) return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận hủy phiên đấu giá");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc chắn muốn hủy phiên đấu giá \"" + auction.getItemName() + "\" không?");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            new Thread(() -> {
                try {
                    JsonObject payload = new JsonObject();
                    payload.addProperty("auctionId", auction.getAuctionId());
                    payload.addProperty("itemId", auction.getItemId());

                    ApiResponse res = ApiClient.getInstance().request(new ApiRequest("CANCEL_AUCTION", gson.toJson(payload)));
                    Platform.runLater(() -> {
                        if (res != null && res.isSuccess()) {
                            loadData();
                        } else {
                            Alert err = new Alert(Alert.AlertType.ERROR);
                            err.setHeaderText(null);
                            err.setContentText(res != null && res.getMessage() != null ? res.getMessage() : "Hủy phiên thất bại!");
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
        LocalDateTime start = parseDateTime(a.getStartTime());
        LocalDateTime end = parseDateTime(a.getEndTime());

        if ("CANCELED".equalsIgnoreCase(st)) return "Đã hủy";
        if ("FINISHED".equalsIgnoreCase(st) || "PAID".equalsIgnoreCase(st) || (end != null && !end.isAfter(LocalDateTime.now()))) {
            return "Đã kết thúc";
        }
        if (start != null && start.isAfter(LocalDateTime.now())) return "Sắp diễn ra";
        return "Đang diễn ra";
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