package Controllertrangdaugia;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

public class LichSuDauGiaController {

    @FXML private TextField searchField;
    @FXML private Button btnRefresh;
    @FXML private Label lblTongPhiên;
    @FXML private Label lblDaThang;
    @FXML private Label lblDaThua;
    @FXML private Label lblTongTien;

    @FXML private TableView<?> tableLichSu;
    @FXML private TableColumn<?, ?> colSanPham;
    @FXML private TableColumn<?, ?> colGiaBanDat;
    @FXML private TableColumn<?, ?> colGiaCuoi;
    @FXML private TableColumn<?, ?> colKetQua;
    @FXML private TableColumn<?, ?> colThoiGianKetThuc;
    @FXML private TableColumn<?, ?> colNguoiBan;

    @FXML
    public void initialize() {
        System.out.println("Giao diện lịch sử đấu giá đã tải thành công!");
    }

    @FXML
    public void handleRefresh(ActionEvent event) {
        System.out.println("Làm mới danh sách lịch sử đấu giá...");
    }
}