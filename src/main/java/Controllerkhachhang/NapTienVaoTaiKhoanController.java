package Controllerkhachhang;

import ControllerLogin.UserManager;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.text.DecimalFormat;

public class NapTienVaoTaiKhoanController {

    @FXML private Label lblTaiKhoan;
    @FXML private Label lblNoiDungCK;
    @FXML private Label lblSoTienChuyenKhoan;
    @FXML private Label lblSoTienNapQR;
    @FXML private Label lblNoiDungQR;

    private String currentUsername;
    private double amountToDeposit = 0;
    private final DecimalFormat formatter = new DecimalFormat("#,###");

    // PHƯƠNG THỨC NHẬN DỮ LIỆU TỪ SƠ DƯ TÀI KHOẢN CONTROLLER
    public void setDepositData(String username, double amount) {
        this.currentUsername = (username != null && !username.isEmpty()) ? username : "SellerA";
        this.amountToDeposit = amount;

        String formattedAmount = formatter.format(amount);

        if (lblTaiKhoan != null) lblTaiKhoan.setText(this.currentUsername);
        if (lblNoiDungCK != null) lblNoiDungCK.setText(this.currentUsername + " chuyen khoan");
        if (lblSoTienChuyenKhoan != null) lblSoTienChuyenKhoan.setText(formattedAmount + " VNĐ");
        if (lblSoTienNapQR != null) lblSoTienNapQR.setText("Số tiền nạp : " + formattedAmount + " VND");
        if (lblNoiDungQR != null) lblNoiDungQR.setText("NOI DUNG CHUYEN KHOAN : " + this.currentUsername + " chuyen khoan");
    }

    // SỰ KIỆN XÁC NHẬN ĐÃ CHUYỂN KHOẢN -> CỘNG TIỀN VÀO VÍ
    @FXML
    private void handleXacNhanChuyenKhoan(ActionEvent event) {
        if (amountToDeposit <= 0) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Số tiền nạp không hợp lệ!");
            return;
        }

        // Thực hiện cộng tiền vào hệ thống ví
        boolean success = WalletManager.getInstance().deposit(currentUsername, amountToDeposit);

        if (success) {
            showAlert(Alert.AlertType.INFORMATION, "Thành công",
                    "Nạp thành công " + formatter.format(amountToDeposit) + " VNĐ vào tài khoản " + currentUsername + "!");

            // Đóng cửa sổ Popup xác nhận
            closeWindow(event);
        } else {
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể thực hiện nạp tiền!");
        }
    }

    // SỰ KIỆN NÚT QUAY VỀ -> ĐÓNG CỬA SỔ POPUP
    @FXML
    private void handleQuayVe(ActionEvent event) {
        closeWindow(event);
    }

    private void closeWindow(ActionEvent event) {
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        if (stage != null) {
            stage.close();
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