package com.auction.client.controller;

import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class QuanLyNguoiDungController {

    public static class UserItem {
        private final int id;
        private final String username;
        private final String email;
        private final String role;
        private final double balance;

        public UserItem(int id, String username, String email, String role, double balance) {
            this.id = id;
            this.username = username;
            this.email = email;
            this.role = role;
            this.balance = balance;
        }

        public int getId() { return id; }
        public String getUsername() { return username; }
        public String getEmail() { return email; }
        public String getRole() { return role; }
        public double getBalance() { return balance; }
    }

    @FXML private TableView<UserItem> tableUsers;
    @FXML private TableColumn<UserItem, Integer> colId;
    @FXML private TableColumn<UserItem, String> colUsername;
    @FXML private TableColumn<UserItem, String> colEmail;
    @FXML private TableColumn<UserItem, String> colRole;
    @FXML private TableColumn<UserItem, Double> colBalance;
    @FXML private TableColumn<UserItem, Void> colAction;

    @FXML private Label lblTotalUsers;
    @FXML private Label lblBidderCount;
    @FXML private Label lblSellerCount;

    @FXML private TextField txtSearch;
    @FXML private Button btnRefresh;

    private final ObservableList<UserItem> userList = FXCollections.observableArrayList();
    private FilteredList<UserItem> filteredData;
    private final DecimalFormat currencyFormatter = new DecimalFormat("#,###");
    private final Gson gson = new Gson();

    @FXML
    public void initialize() {
        if (colId != null) colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        if (colUsername != null) colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        if (colEmail != null) colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        if (colRole != null) colRole.setCellValueFactory(new PropertyValueFactory<>("role"));
        if (colBalance != null) {
            colBalance.setCellValueFactory(new PropertyValueFactory<>("balance"));
            colBalance.setCellFactory(column -> new TableCell<>() {
                @Override
                protected void updateItem(Double item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? null : currencyFormatter.format(item) + " VNĐ");
                }
            });
        }
        if (colAction != null) {
            colAction.setCellFactory(column -> new TableCell<>() {
                private final Button btnDelete = new Button("Xóa");
                private final HBox box = new HBox(btnDelete);

                {
                    btnDelete.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-background-radius: 5; -fx-cursor: hand; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 4 10;");
                    box.setAlignment(Pos.CENTER);
                    btnDelete.setOnAction(e -> {
                        int idx = getIndex();
                        if (idx >= 0 && idx < getTableView().getItems().size()) {
                            confirmAndDeleteUser(getTableView().getItems().get(idx));
                        }
                    });
                }

                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    int idx = getIndex();
                    if (empty || idx < 0 || idx >= getTableView().getItems().size()) {
                        setGraphic(null);
                        return;
                    }
                    UserItem user = getTableView().getItems().get(idx);
                    boolean isProtectedAdmin = "admin".equalsIgnoreCase(user.getUsername())
                            || "ADMIN".equalsIgnoreCase(user.getRole());
                    setGraphic(isProtectedAdmin ? null : box);
                }
            });
        }

        setupSearchFeature();
        loadUserData();
        setupContextMenu();
    }

    @FXML
    public void loadUserData() {
        new Thread(() -> {
            List<UserItem> fetched = new ArrayList<>();
            int total = 0, bidders = 0, sellers = 0;

            try {
                ApiResponse res = ApiClient.getInstance().request(new ApiRequest("GET_ALL_USERS", "{}"));
                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isEmpty()) {
                    JsonArray arr = gson.fromJson(res.getData(), JsonArray.class);
                    if (arr != null) {
                        for (JsonElement el : arr) {
                            if (!el.isJsonObject()) continue;
                            JsonObject obj = el.getAsJsonObject();
                            int id = obj.has("userId") && !obj.get("userId").isJsonNull()
                                    ? obj.get("userId").getAsInt()
                                    : (obj.has("id") ? obj.get("id").getAsInt() : 0);
                            String username = obj.has("username") && !obj.get("username").isJsonNull()
                                    ? obj.get("username").getAsString() : "";
                            String email = obj.has("email") && !obj.get("email").isJsonNull()
                                    ? obj.get("email").getAsString() : username.toLowerCase() + "@uet.vnu.edu.vn";
                            String role = obj.has("role") && !obj.get("role").isJsonNull()
                                    ? obj.get("role").getAsString() : "BIDDER";
                            double balance = obj.has("balance") && !obj.get("balance").isJsonNull()
                                    ? obj.get("balance").getAsDouble() : 0.0;

                            fetched.add(new UserItem(id, username, email, role, balance));
                            total++;
                            if ("BIDDER".equalsIgnoreCase(role)) bidders++;
                            else if ("SELLER".equalsIgnoreCase(role)) sellers++;
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("Không tải được danh sách người dùng: " + e.getMessage());
            }

            final int fTotal = total;
            final int fBidders = bidders;
            final int fSellers = sellers;

            Platform.runLater(() -> {
                userList.setAll(fetched);
                if (lblTotalUsers != null) lblTotalUsers.setText(String.valueOf(fTotal));
                if (lblBidderCount != null) lblBidderCount.setText(String.valueOf(fBidders));
                if (lblSellerCount != null) lblSellerCount.setText(String.valueOf(fSellers));
                handleSearch();
            });
        }).start();
    }

    private void setupSearchFeature() {
        if (tableUsers == null) return;
        filteredData = new FilteredList<>(userList, b -> true);
        tableUsers.setItems(filteredData);
    }

    private void setupContextMenu() {
        if (tableUsers == null) return;

        ContextMenu contextMenu = new ContextMenu();
        MenuItem deleteItem = new MenuItem("Xóa tài khoản");
        deleteItem.setStyle("-fx-text-fill: red; -fx-font-weight: bold; -fx-cursor: hand;");

        deleteItem.setOnAction(event -> confirmAndDeleteUser(tableUsers.getSelectionModel().getSelectedItem()));

        contextMenu.getItems().add(deleteItem);

        tableUsers.setRowFactory(tv -> {
            TableRow<UserItem> row = new TableRow<>();
            row.contextMenuProperty().bind(
                    Bindings.when(row.emptyProperty())
                            .then((ContextMenu) null)
                            .otherwise(contextMenu)
            );
            return row;
        });
    }

    private void confirmAndDeleteUser(UserItem selectedUser) {
        if (selectedUser == null) return;

        String username = selectedUser.getUsername();
        if ("admin".equalsIgnoreCase(username) || "ADMIN".equalsIgnoreCase(selectedUser.getRole())) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Không thể xóa tài khoản Quản trị viên (Admin)!");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận xóa");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc chắn muốn xóa tài khoản \"" + username + "\" không?");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            deleteUserOnServer(selectedUser);
        }
    }

    private void deleteUserOnServer(UserItem user) {
        new Thread(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("userId", user.getId());
                payload.addProperty("username", user.getUsername());

                ApiResponse res = ApiClient.getInstance().request(new ApiRequest("DELETE_USER", gson.toJson(payload)));
                Platform.runLater(() -> {
                    if (res != null && res.isSuccess()) {
                        loadUserData();
                        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã xóa tài khoản " + user.getUsername() + "!");
                    } else {
                        String msg = (res != null && res.getMessage() != null) ? res.getMessage() : "Xóa tài khoản thất bại!";
                        showAlert(Alert.AlertType.ERROR, "Lỗi", msg);
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage()));
            }
        }).start();
    }

    @FXML
    private void handleSearch() {
        if (filteredData == null) return;

        String keyword = (txtSearch != null) ? txtSearch.getText() : "";
        filteredData.setPredicate(user -> {
            if (keyword == null || keyword.trim().isEmpty()) {
                return true;
            }
            String lowerCaseFilter = keyword.toLowerCase().trim();
            return user.getUsername().toLowerCase().contains(lowerCaseFilter)
                    || user.getEmail().toLowerCase().contains(lowerCaseFilter)
                    || user.getRole().toLowerCase().contains(lowerCaseFilter);
        });
    }

    @FXML
    private void handleRefresh() {
        if (txtSearch != null) {
            txtSearch.clear();
        }
        loadUserData();
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}