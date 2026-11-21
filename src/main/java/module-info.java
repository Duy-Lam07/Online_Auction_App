module com.example.demo2 {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires com.zaxxer.hikari;

    opens com.auction.client.controller to javafx.fxml;
    opens com.auction.client.controller.temp to javafx.fxml, javafx.base;

    exports com.auction.client;
    exports com.auction.client.controller;
    exports com.auction.client.view;
}