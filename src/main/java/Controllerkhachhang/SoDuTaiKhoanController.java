package Controllerkhachhang;

import ControllerLogin.UserManager;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.text.DecimalFormat;

public class SoDuTaiKhoanController {

    @FXML private Label lblSoDuKhaDung;
    @FXML private Label lblTongSoDu;

    @FXML private TextField txtSoTienNap;
    @FXML private TextField txtSoTienRut;

    @FXML private ListView<String> listLichSu;

    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private String currentUsername;

    @FXML
    public void initialize() {
        currentUsername = UserManager.getCurrentUser();
        if (currentUsername == null || currentUsername.isEmpty()) {
            currentUsername = "SellerA";
        }
        updateUI();
    }

    // MỞ POPUP XÁC NHẬN NẠP TIỀN (naptienvaotaikhoan.fxml)
    @FXML
    public void handleOpenNapTienPopup(ActionEvent event) {
        String input = txtSoTienNap != null ? txtSoTienNap.getText().trim() : "";
        double amount = parseAmount(input);

        if (amount <= 0) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng nhập số tiền nạp hợp lệ trước khi bấm Nạp tiền!");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/Manhinhchinhdaugiasanpham/naptienvaotaikhoan.fxml"));
            Parent root = loader.load();

            // Truyền thông tin tài khoản và số tiền sang controller của Popup
            NapTienVaoTaiKhoanController popupController = loader.getController();
            if (popupController != null) {
                popupController.setDepositData(currentUsername, amount);
            }

            // Tạo cửa sổ Popup Modal
            Stage popupStage = new Stage();
            popupStage.setTitle("Xác nhận chuyển khoản nạp tiền");
            popupStage.initModality(Modality.APPLICATION_MODAL);
            popupStage.initOwner(((Node) event.getSource()).getScene().getWindow());
            popupStage.setScene(new Scene(root));
            popupStage.showAndWait(); // Đợi đến khi người dùng đóng Popup

            // Làm sạch ô nhập và cập nhật số dư + lịch sử ngay lập tức
            if (txtSoTienNap != null) txtSoTienNap.clear();
            updateUI();

        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể nạp giao diện chuyển khoản!");
        }
    }

    // GỌI CHUNG VỚI MỞ POPUP NẠP TIỀN
    @FXML
    public void handleNapTien(ActionEvent event) {
        handleOpenNapTienPopup(event);
    }

    // RÚT TIỀN TRỰC TIẾP
    @FXML
    public void handleRutTien(ActionEvent event) {
        String input = txtSoTienRut != null ? txtSoTienRut.getText().trim() : "";
        double amount = parseAmount(input);

        if (amount <= 0) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Vui lòng nhập số tiền rút hợp lệ!");
            return;
        }

        boolean success = WalletManager.getInstance().withdraw(currentUsername, amount);
        if (!success) {
            showAlert(Alert.AlertType.ERROR, "Thất bại", "Số dư không đủ để thực hiện rút tiền!");
            return;
        }

        showAlert(Alert.AlertType.INFORMATION, "Thành công", "Rút thành công " + formatter.format(amount) + " VNĐ!");
        if (txtSoTienRut != null) txtSoTienRut.clear();
        updateUI();
    }

    // CẬP NHẬT GIAO DIỆN SỐ DƯ VÀ BẢNG LỊCH SỬ GIAO DỊCH
    public void updateUI() {
        double balance = WalletManager.getInstance().getBalance(currentUsername);
        String formattedBalance = formatter.format(balance);

        if (lblSoDuKhaDung != null) lblSoDuKhaDung.setText(formattedBalance);
        if (lblTongSoDu != null) lblTongSoDu.setText(formattedBalance);

        if (listLichSu != null) {
            listLichSu.getItems().clear();
            ObservableList<Transaction> rawTransactions = WalletManager.getInstance().getTransactionsByUser(currentUsername);
            for (Transaction t : rawTransactions) {
                String prefix = "Nạp tiền".equals(t.getType()) ? "[+] NẠP" : "[-] RÚT";
                String item = String.format("%s  |  %-8s  |  %15s VNĐ  |  %s",
                        t.getFormattedDateTime(),
                        prefix,
                        formatter.format(t.getAmount()),
                        t.getUsername());
                listLichSu.getItems().add(item);
            }
        }
    }

    private double parseAmount(String text) {
        if (text == null || text.isEmpty()) return 0;
        try {
            String cleanText = text.replaceAll(",", "").replaceAll("\\.", "").trim();
            return Double.parseDouble(cleanText);
        } catch (NumberFormatException e) {
            return 0;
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