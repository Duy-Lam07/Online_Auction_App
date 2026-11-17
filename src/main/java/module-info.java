module com.example.demo2 {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;

    opens Controllertrangdaugia to javafx.fxml;
    opens com.auction.client.controller to javafx.fxml;
    opens com.auction.client.controller.temp to javafx.fxml;

    exports Controllertrangdaugia;
    exports com.auction.client.controller;
}