module com.example.demo2 {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires com.zaxxer.hikari;
    requires com.google.gson;
    requires org.slf4j;


    opens com.auction.client.controller to javafx.fxml;
    opens com.auction.client.controller.temp to javafx.fxml, javafx.base;
    opens com.auction.server.network to com.google.gson;
    opens com.auction.client to javafx.fxml;

    exports com.auction.client;
    exports com.auction.client.controller;
    exports com.auction.client.view;
    
}