package Controllertrangdaugia;

import com.auction.client.controller.temp.UserSession;
import com.auction.client.controller.temp.UserManager;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class LichSuDauGiaController {

    @FXML private TextField searchField;
    @FXML private Button btnRefresh;
    @FXML private Label lblTongPhiên;
    @FXML private Label lblDaThang;
    @FXML private Label lblDaThua;
    @FXML private Label lblTongTien;

    // TableView và các cột
    @FXML private TableView<HistoryModel> tableLichSu;
    @FXML private TableColumn<HistoryModel, String> colSanPham;
    @FXML private TableColumn<HistoryModel, String> colGiaBanDat;
    @FXML private TableColumn<HistoryModel, String> colGiaCuoi;
    @FXML private TableColumn<HistoryModel, String> colKetQua;
    @FXML private TableColumn<HistoryModel, String> colThoiGianKetThuc;
    @FXML private TableColumn<HistoryModel, String> colNguoiBan;

    private ObservableList<HistoryModel> masterData = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        // Kiểm tra xem các thành phần FXML có bị null (lệch tên fx:id) không
        System.out.println("=== DEBUG GIAO DIỆN LỊCH SỬ ===");
        System.out.println("tableLichSu null? " + (tableLichSu == null));
        System.out.println("colSanPham null? " + (colSanPham == null));

        // 1. Ánh xạ các cột
        if (colSanPham != null) colSanPham.setCellValueFactory(new PropertyValueFactory<>("productName"));
        if (colGiaBanDat != null) colGiaBanDat.setCellValueFactory(new PropertyValueFactory<>("bidPrice"));
        if (colGiaCuoi != null) colGiaCuoi.setCellValueFactory(new PropertyValueFactory<>("finalPrice"));
        if (colKetQua != null) colKetQua.setCellValueFactory(new PropertyValueFactory<>("result"));
        if (colThoiGianKetThuc != null) colThoiGianKetThuc.setCellValueFactory(new PropertyValueFactory<>("endTime"));
        if (colNguoiBan != null) colNguoiBan.setCellValueFactory(new PropertyValueFactory<>("seller"));

        // 2. Tải dữ liệu
        loadData();

        // 3. Tìm kiếm
        if (searchField != null) {
            searchField.textProperty().addListener((observable, oldValue, newValue) -> {
                filterData(newValue);
            });
        }
    }

    @FXML
    public void handleRefresh(ActionEvent event) {
        loadData();
        System.out.println("Đã làm mới danh sách lịch sử đấu giá!");
    }

    private void loadData() {
        String username = UserSession.getUsername();
        if (username == null || username.trim().isEmpty()) {
            username = UserManager.getCurrentUser();
        }
        if (username == null) username = "Guest";

        masterData.clear();
        List<HistoryModel> list = new ArrayList<>();

        // Thêm dữ liệu mẫu cho tài khoản ngocanh
        if ("ngocanh".equalsIgnoreCase(username)) {
            list.add(new HistoryModel("UET Logo Pin", "1,000,000 VNĐ", "1,000,000 VNĐ", "Đã thắng", "18/11/2026 11:37", "SellerA"));
        } else {
            list.add(new HistoryModel("Sản phẩm mẫu", "500,000 VNĐ", "600,000 VNĐ", "Đã thua", "18/11/2026 15:00", "SellerB"));
        }

        masterData.addAll(list);

        if (tableLichSu != null) {
            tableLichSu.setItems(masterData);
            tableLichSu.refresh(); // Ép bảng làm mới hiển thị
            System.out.println("Đã nạp " + list.size() + " dòng vào tableLichSu thành công!");
        } else {
            System.out.println("LỖI: tableLichSu đang bị NULL do lệch fx:id trong file FXML!");
        }

        updateStats(list);
    }

    private void filterData(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            if (tableLichSu != null) tableLichSu.setItems(masterData);
            return;
        }
        String lowerKey = keyword.toLowerCase();
        ObservableList<HistoryModel> filtered = FXCollections.observableArrayList();
        for (HistoryModel item : masterData) {
            if (item.getProductName().toLowerCase().contains(lowerKey) ||
                    item.getSeller().toLowerCase().contains(lowerKey) ||
                    item.getResult().toLowerCase().contains(lowerKey)) {
                filtered.add(item);
            }
        }
        if (tableLichSu != null) tableLichSu.setItems(filtered);
    }

    private void updateStats(List<HistoryModel> list) {
        int total = list.size();
        int won = 0;
        int lost = 0;
        long totalMoney = 0;

        for (HistoryModel item : list) {
            if (item.getResult() != null && item.getResult().contains("thắng")) {
                won++;
            } else {
                lost++;
            }
            try {
                String clean = item.getBidPrice().replaceAll("[^0-9]", "");
                if (!clean.isEmpty()) {
                    totalMoney += Long.parseLong(clean);
                }
            } catch (Exception ignored) {}
        }

        if (lblTongPhiên != null) lblTongPhiên.setText(String.valueOf(total));
        if (lblDaThang != null) lblDaThang.setText(String.valueOf(won));
        if (lblDaThua != null) lblDaThua.setText(String.valueOf(lost));
        if (lblTongTien != null) lblTongTien.setText(String.format("%,d VNĐ", totalMoney).replace(',', '.'));
    }

    public static class HistoryModel implements Serializable {
        private static final long serialVersionUID = 1L;
        private String productName;
        private String bidPrice;
        private String finalPrice;
        private String result;
        private String endTime;
        private String seller;

        public HistoryModel(String productName, String bidPrice, String finalPrice, String result, String endTime, String seller) {
            this.productName = productName;
            this.bidPrice = bidPrice;
            this.finalPrice = finalPrice;
            this.result = result;
            this.endTime = endTime;
            this.seller = seller;
        }

        public String getProductName() { return productName; }
        public String getBidPrice() { return bidPrice; }
        public String getFinalPrice() { return finalPrice; }
        public String getResult() { return result; }
        public String getEndTime() { return endTime; }
        public String getSeller() { return seller; }
    }
}