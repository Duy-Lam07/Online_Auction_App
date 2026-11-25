package com.auction.client.controller;

import com.auction.client.controller.temp.UserManager;
import com.auction.client.controller.temp.WalletManager;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.text.DecimalFormat;
import java.util.Map;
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

    @FXML private Label lblTotalUsers;
    @FXML private Label lblBidderCount;
    @FXML private Label lblSellerCount;

    @FXML private TextField txtSearch;
    @FXML private Button btnRefresh;

    private final ObservableList<UserItem> userList = FXCollections.observableArrayList();
    private FilteredList<UserItem> filteredData;
    private final DecimalFormat currencyFormatter = new DecimalFormat("#,###");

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

        setupSearchFeature();
        loadUserData();
        setupContextMenu();
    }

    @FXML
    public void loadUserData() {
        userList.clear();
        int total = 0, bidders = 0, sellers = 0;

        Map<String, String> allUsers = UserManager.getAllUsers();
        int idCounter = 1;

        for (String username : allUsers.keySet()) {
            String role = "admin".equalsIgnoreCase(username) ? "Admin" : UserManager.getRole(username);
            if (role == null || role.trim().isEmpty()) {
                role = "Bidder";
            }

            String email = UserManager.getEmail(username);
            double balance = WalletManager.getInstance().getBalance(username);

            userList.add(new UserItem(idCounter++, username, email, role, balance));

            total++;
            if ("Bidder".equalsIgnoreCase(role)) {
                bidders++;
            } else if ("Seller".equalsIgnoreCase(role)) {
                sellers++;
            }
        }

        if (lblTotalUsers != null) lblTotalUsers.setText(String.valueOf(total));
        if (lblBidderCount != null) lblBidderCount.setText(String.valueOf(bidders));
        if (lblSellerCount != null) lblSellerCount.setText(String.valueOf(sellers));

        handleSearch();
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

        deleteItem.setOnAction(event -> {
            UserItem selectedUser = tableUsers.getSelectionModel().getSelectedItem();
            if (selectedUser == null) return;

            String username = selectedUser.getUsername();
            if ("admin".equalsIgnoreCase(username)) {
                showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Không thể xóa tài khoản Quản trị viên (Admin)!");
                return;
            }

            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Xác nhận xóa");
            confirm.setHeaderText(null);
            confirm.setContentText("Bạn có chắc chắn muốn xóa tài khoản \"" + username + "\" không?");

            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                if (UserManager.deleteUser(username)) {
                    loadUserData();
                    showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã xóa tài khoản " + username + "!");
                } else {
                    showAlert(Alert.AlertType.ERROR, "Lỗi", "Xóa tài khoản thất bại!");
                }
            }
        });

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