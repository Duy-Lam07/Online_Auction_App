package com.auction.client.controller;

import com.auction.client.controller.temp.Product;
import com.auction.client.controller.temp.ProductManager;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.util.Optional;

public class QuanLyPhienDauGiaController {

    @FXML private Label lblOngoing;
    @FXML private Label lblUpcoming;
    @FXML private Label lblEnded;
    @FXML private Label lblCancelled;

    @FXML private TableView<Product> tableAuctions;
    @FXML private TableColumn<Product, Number> colId;
    @FXML private TableColumn<Product, String> colProduct;
    @FXML private TableColumn<Product, String> colSeller;
    @FXML private TableColumn<Product, String> colCurrentPrice;
    @FXML private TableColumn<Product, String> colStatus;
    @FXML private TableColumn<Product, String> colEndTime;
    @FXML private TableColumn<Product, Void> colAction;

    private final ObservableList<Product> auctionList = FXCollections.observableArrayList();
    private final DecimalFormat formatter = new DecimalFormat("#,###");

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
            colId.setCellValueFactory(cell ->
                    new SimpleIntegerProperty(auctionList.indexOf(cell.getValue()) + 1));
        }
        if (colProduct != null) {
            colProduct.setCellValueFactory(cell ->
                    new SimpleStringProperty(cell.getValue().getName()));
        }
        if (colSeller != null) {
            colSeller.setCellValueFactory(cell -> {
                String owner = cell.getValue().getOwnerUsername();
                return new SimpleStringProperty(owner != null && !owner.isEmpty() ? owner : "SellerA");
            });
        }
        if (colCurrentPrice != null) {
            colCurrentPrice.setCellValueFactory(cell ->
                    new SimpleStringProperty(formatter.format(cell.getValue().getCurrentPrice()) + " VNĐ"));
        }
        if (colStatus != null) {
            colStatus.setCellValueFactory(cell -> {
                Product p = cell.getValue();
                boolean isEnded = p.getEndDateTime() != null && !p.getEndDateTime().isAfter(LocalDateTime.now());
                return new SimpleStringProperty(isEnded ? "Đã kết thúc" : "Đang diễn ra");
            });
        }
        if (colEndTime != null) {
            colEndTime.setCellValueFactory(cell ->
                    new SimpleStringProperty(cell.getValue().getFormattedEndTime()));
        }
        if (colAction != null) {
            colAction.setCellFactory(param -> new TableCell<>() {
                private final Button btnCancel = new Button("Hủy phiên");

                {
                    btnCancel.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 4 10;");
                    btnCancel.setOnAction(event -> {
                        Product selected = getTableView().getItems().get(getIndex());
                        handleCancelAuction(selected);
                    });
                }

                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty) {
                        setGraphic(null);
                    } else {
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
        ObservableList<Product> all = ProductManager.getInstance().getAllProducts();
        auctionList.setAll(all);

        LocalDateTime now = LocalDateTime.now();
        long ongoing = 0;
        long ended = 0;

        for (Product p : all) {
            if (p.getEndDateTime() != null && !p.getEndDateTime().isAfter(now)) {
                ended++;
            } else {
                ongoing++;
            }
        }

        if (lblOngoing != null) lblOngoing.setText(String.valueOf(ongoing));
        if (lblUpcoming != null) lblUpcoming.setText("0");
        if (lblEnded != null) lblEnded.setText(String.valueOf(ended));
        if (lblCancelled != null) lblCancelled.setText("0");
    }

    @FXML
    private void handleRefresh() {
        loadData();
    }

    private void handleCancelAuction(Product product) {
        if (product == null) return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận hủy phiên đấu giá");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc chắn muốn hủy và xóa phiên đấu giá \"" + product.getName() + "\" không?");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            ProductManager.getInstance().removeProduct(product);
            loadData();
        }
    }
}