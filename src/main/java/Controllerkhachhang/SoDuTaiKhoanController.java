package Controllerkhachhang;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.text.DecimalFormat;

public class SoDuTaiKhoanController {

    @FXML private TextField txtSoTienNap;
    @FXML private Label lblSoDuKhaDung;
    @FXML private Label lblTongSoDu;

    private double soDuHienTai = 1000000.0; // Số dư mặc định ban đầu
    private final DecimalFormat formatter = new DecimalFormat("#,###");

    @FXML
    public void initialize() {
        capNhatHienThiSoDu();
    }

    public void capNhatHienThiSoDu() {
        String formatted = formatter.format(soDuHienTai) + " VND";
        if (lblSoDuKhaDung != null) lblSoDuKhaDung.setText(formatted);
        if (lblTongSoDu != null) lblTongSoDu.setText(formatted);
    }

    // Hàm cộng dồn số dư khi nạp thành công
    public void congTien(double soTienThem) {
        soDuHienTai += soTienThem;
        capNhatHienThiSoDu();
    }

    @FXML
    public void handleOpenNapTienPopup(ActionEvent event) {
        String inputStr = txtSoTienNap != null ? txtSoTienNap.getText().trim() : "";

        if (inputStr.isEmpty()) {
            showAlert("Vui lòng nhập số tiền cần nạp!");
            return;
        }

        try {
            // Loại bỏ dấu phẩy (,) hoặc dấu chấm (.) nếu người dùng nhập định dạng tiền tệ
            String cleanStr = inputStr.replace(",", "").replace(".", "");
            double soTienNap = Double.parseDouble(cleanStr);

            if (soTienNap <= 0) {
                showAlert("Số tiền nạp phải lớn hơn 0!");
                return;
            }

            URL url = getClass().getResource("/Manhinhchinhdaugiasanpham/naptienvaotaikhoan.fxml");
            if (url == null) {
                System.err.println("Không tìm thấy file naptienvaotaikhoan.fxml");
                return;
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            // Truyền chính xác số tiền vừa nhập sang popup QR
            NapTienVaoTaiKhoanController popupController = loader.getController();
            popupController.initData(soTienNap, this);

            Stage popupStage = new Stage();
            popupStage.setTitle("Xác nhận nạp tiền qua QR");
            popupStage.setScene(new Scene(root));
            popupStage.initModality(Modality.APPLICATION_MODAL);
            popupStage.setResizable(false);
            popupStage.centerOnScreen();
            popupStage.show();

        } catch (NumberFormatException e) {
            showAlert("Số tiền nhập vào không hợp lệ! Vui lòng chỉ nhập số.");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void showAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Thông báo");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}