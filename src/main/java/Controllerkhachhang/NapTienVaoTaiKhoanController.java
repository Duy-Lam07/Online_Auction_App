package Controllerkhachhang;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.text.DecimalFormat;

public class NapTienVaoTaiKhoanController {

    @FXML private Label lblSoTienChuyenKhoan; // Dòng số tiền ở phần Thông tin tài khoản
    @FXML private Label lblSoTienNapQR;      // Dòng số tiền nạp dưới mã QR

    private double soTienNap;
    private SoDuTaiKhoanController parentController;
    private final DecimalFormat formatter = new DecimalFormat("#,###");

    public void initData(double soTien, SoDuTaiKhoanController parentController) {
        this.soTienNap = soTien;
        this.parentController = parentController;

        String formattedText = formatter.format(soTien) + " VND";

        // Đưa đúng số tiền vừa nhập hiển thị lên giao diện QR
        if (lblSoTienChuyenKhoan != null) {
            lblSoTienChuyenKhoan.setText(formatter.format(soTien)); // Hoặc thêm " VND" tùy ý
        }
        if (lblSoTienNapQR != null) {
            lblSoTienNapQR.setText("Số tiền nạp :" + formattedText);
        }
    }

    @FXML
    public void handleXacNhanChuyenKhoan(ActionEvent event) {
        if (parentController != null) {
            // Cộng chính xác số tiền vừa nạp vào ví tổng & ví khả dụng
            parentController.congTien(soTienNap);
        }

        // Đóng popup QR lại sau khi xác nhận
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.close();
    }

    @FXML
    public void handleQuayVe(ActionEvent event) {
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.close();
    }
}