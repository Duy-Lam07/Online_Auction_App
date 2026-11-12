module com.example.demo2 {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql; // 👈 Thêm dòng này để cấp quyền đọc java.sql

    // Mở quyền các package chứa Controller để FXMLLoader đọc được
    opens Controllerkhachhang to javafx.fxml;
    opens Controllertrangdaugia to javafx.fxml;
    opens ControllerLogin to javafx.fxml;

    // Export package chứa class Main để JavaFX có thể gọi hàm khởi chạy
    exports Controllertrangdaugia;
}