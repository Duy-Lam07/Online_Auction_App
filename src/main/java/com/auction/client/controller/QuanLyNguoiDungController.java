package com.auction.client.controller;

import com.auction.client.controller.temp.UserManager;
import com.auction.client.controller.temp.WalletManager;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.util.Map;

public class QuanLyNguoiDungController {

    public static class UserItem {
        private int id;
        private String username;
        private String email;
        private String role;
        private double balance;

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

    private ObservableList<UserItem> userList = FXCollections.observableArrayList();
    private FilteredList<UserItem> filteredData;

    @FXML
    public void initialize() {
        if (colId != null) colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        if (colUsername != null) colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        if (colEmail != null) colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        if (colRole != null) colRole.setCellValueFactory(new PropertyValueFactory<>("role"));
        if (colBalance != null) colBalance.setCellValueFactory(new PropertyValueFactory<>("balance"));

        loadUserData();
        setupSearchFeature();

        // --- TÍCH HỢP CHUỘT PHẢI ĐỂ XÓA TÀI KHOẢN ---
        setupContextMenu();
    }

    @FXML
    public void loadUserData() {
        userList.clear();
        int total = 0, bidders = 0, sellers = 0;

        Map<String, String> allUsers = UserManager.getAllUsers();
        int idCounter = 1;

        for (Map.Entry<String, String> entry : allUsers.entrySet()) {
            String username = entry.getKey();

            String role = "Bidder";
            if (username.equalsIgnoreCase("admin")) {
                role = "Admin";
            } else if (username.toLowerCase().startsWith("seller")) {
                role = "Seller";
            }

            String email = username + "@gmail.com";
            double balance = WalletManager.getInstance().getBalance(username);

            userList.add(new UserItem(idCounter++, username, email, role, balance));

            total++;
            if (role.equalsIgnoreCase("Bidder")) {
                bidders++;
            } else if (role.equalsIgnoreCase("Seller")) {
                sellers++;
            }
        }

        if (lblTotalUsers != null) lblTotalUsers.setText(String.valueOf(total));
        if (lblBidderCount != null) lblBidderCount.setText(String.valueOf(bidders));
        if (lblSellerCount != null) lblSellerCount.setText(String.valueOf(sellers));
    }

    private void setupSearchFeature() {
        if (txtSearch == null || tableUsers == null) return;

        filteredData = new FilteredList<>(userList, b -> true);
        tableUsers.setItems(filteredData);
    }

    // --- CÀI ĐẶT MENU CHUỘT PHẢI XÓA TÀI KHOẢN ---
    private void setupContextMenu() {
        if (tableUsers == null) return;

        ContextMenu contextMenu = new ContextMenu();
        MenuItem deleteItem = new MenuItem("Xóa tài khoản");

        // Làm nổi bật nút xóa màu đỏ
        deleteItem.setStyle("-fx-text-fill: red; -fx-font-weight: bold; -fx-cursor: hand;");

        deleteItem.setOnAction(event -> {
            UserItem selectedUser = tableUsers.getSelectionModel().getSelectedItem();
            if (selectedUser != null) {
                String username = selectedUser.getUsername();

                // Ngăn chặn xóa tài khoản admin gốc
                if ("admin".equalsIgnoreCase(username)) {
                    System.out.println("Không thể xóa tài khoản Quản trị viên (Admin)!");
                    return;
                }

                // Gọi hàm xóa tài khoản trong UserManager
                boolean success = UserManager.deleteUser(username);

                if (success) {
                    System.out.println("Đã xóa thành công tài khoản: " + username);
                    // Load lại dữ liệu bảng và cập nhật thống kê ngay lập tức
                    loadUserData();
                    if (filteredData != null) {
                        filteredData.setPredicate(b -> true);
                    }
                } else {
                    System.out.println("Xóa tài khoản thất bại!");
                }
            }
        });

        contextMenu.getItems().add(deleteItem);

        // Gắn ContextMenu vào từng dòng trong TableView
        tableUsers.setRowFactory(tv -> {
            TableRow<UserItem> row = new TableRow<>();
            row.contextMenuProperty().bind(
                    javafx.beans.binding.Bindings.when(row.emptyProperty())
                            .then((ContextMenu) null)
                            .otherwise(contextMenu)
            );
            return row;
        });
    }

    @FXML
    private void handleSearch() {
        if (filteredData == null) return;

        String keyword = txtSearch.getText();
        filteredData.setPredicate(user -> {
            if (keyword == null || keyword.trim().isEmpty()) {
                return true;
            }
            String lowerCaseFilter = keyword.toLowerCase().trim();
            return user.getUsername().toLowerCase().contains(lowerCaseFilter) ||
                    user.getEmail().toLowerCase().contains(lowerCaseFilter);
        });
    }

    @FXML
    private void handleRefresh() {
        if (txtSearch != null) {
            txtSearch.clear();
        }
        loadUserData();
        if (filteredData != null) {
            filteredData.setPredicate(b -> true);
        }
    }
}