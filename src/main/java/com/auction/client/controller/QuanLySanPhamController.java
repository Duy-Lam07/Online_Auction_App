package com.auction.client.controller;

import com.auction.client.controller.temp.Product;
import com.auction.client.controller.temp.ProductManager;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.util.Optional;

public class QuanLySanPhamController {

    @FXML private TextField txtSearch;
    @FXML private Label lblTotalProducts;
    @FXML private Label lblActiveProducts;
    @FXML private Label lblPendingProducts;

    @FXML private TableView<Product> tableProducts;
    @FXML private TableColumn<Product, Number> colId;
    @FXML private TableColumn<Product, String> colName;
    @FXML private TableColumn<Product, String> colCategory;
    @FXML private TableColumn<Product, String> colCurrentPrice;
    @FXML private TableColumn<Product, String> colSeller;
    @FXML private TableColumn<Product, String> colStatus;
    @FXML private TableColumn<Product, String> colEndTime;
    @FXML private TableColumn<Product, Void> colAction;

    private final ObservableList<Product> productList = FXCollections.observableArrayList();
    private FilteredList<Product> filteredData;
    private final DecimalFormat formatter = new DecimalFormat("#,###");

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
            colId.setCellValueFactory(cell ->
                    new SimpleIntegerProperty(productList.indexOf(cell.getValue()) + 1));
        }
        if (colName != null) {
            colName.setCellValueFactory(cell ->
                    new SimpleStringProperty(cell.getValue().getName()));
        }
        if (colCategory != null) {
            colCategory.setCellValueFactory(cell -> {
                String cat = cell.getValue().getCategory();
                return new SimpleStringProperty(cat != null && !cat.isEmpty() ? cat : "Khác");
            });
        }
        if (colCurrentPrice != null) {
            colCurrentPrice.setCellValueFactory(cell ->
                    new SimpleStringProperty(formatter.format(cell.getValue().getCurrentPrice()) + " VNĐ"));
        }
        if (colSeller != null) {
            colSeller.setCellValueFactory(cell -> {
                String owner = cell.getValue().getOwnerUsername();
                return new SimpleStringProperty(owner != null && !owner.isEmpty() ? owner : "SellerA");
            });
        }
        if (colStatus != null) {
            colStatus.setCellValueFactory(cell -> {
                Product p = cell.getValue();
                boolean isEnded = p.getEndDateTime() != null && !p.getEndDateTime().isAfter(LocalDateTime.now());
                return new SimpleStringProperty(isEnded ? "Đã kết thúc" : "Đang hoạt động");
            });
        }
        if (colEndTime != null) {
            colEndTime.setCellValueFactory(cell ->
                    new SimpleStringProperty(cell.getValue().getFormattedEndTime()));
        }
        if (colAction != null) {
            colAction.setCellFactory(param -> new TableCell<>() {
                private final Button btnDelete = new Button("Xóa");

                {
                    btnDelete.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 4 12;");
                    btnDelete.setOnAction(event -> {
                        Product selected = getTableView().getItems().get(getIndex());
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
        ObservableList<Product> all = ProductManager.getInstance().getAllProducts();
        productList.setAll(all);

        LocalDateTime now = LocalDateTime.now();
        long activeCount = all.stream()
                .filter(p -> p.getEndDateTime() == null || p.getEndDateTime().isAfter(now))
                .count();

        if (lblTotalProducts != null) lblTotalProducts.setText(String.valueOf(all.size()));
        if (lblActiveProducts != null) lblActiveProducts.setText(String.valueOf(activeCount));
        if (lblPendingProducts != null) lblPendingProducts.setText("0");

        handleSearch();
    }

    @FXML
    private void handleSearch() {
        if (filteredData == null) return;
        String keyword = (txtSearch != null && txtSearch.getText() != null)
                ? txtSearch.getText().trim().toLowerCase() : "";

        filteredData.setPredicate(p -> {
            if (keyword.isEmpty()) return true;
            String name = p.getName() != null ? p.getName().toLowerCase() : "";
            String cat = p.getCategory() != null ? p.getCategory().toLowerCase() : "";
            String seller = p.getOwnerUsername() != null ? p.getOwnerUsername().toLowerCase() : "";
            return name.contains(keyword) || cat.contains(keyword) || seller.contains(keyword);
        });
    }

    @FXML
    private void handleRefresh() {
        if (txtSearch != null) txtSearch.clear();
        loadData();
    }

    private void handleDeleteProduct(Product product) {
        if (product == null) return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận xóa sản phẩm");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc chắn muốn xóa sản phẩm \"" + product.getName() + "\" không?");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            ProductManager.getInstance().removeProduct(product);
            loadData();
        }
    }
}