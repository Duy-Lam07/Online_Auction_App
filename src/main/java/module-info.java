module com.example.demo2 {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires com.zaxxer.hikari;
    requires com.google.gson;
    requires org.slf4j;
    requires transitive javafx.base;

    opens com.auction.client.controller to javafx.fxml, com.google.gson, javafx.base;
    opens com.auction.client.controller.temp to javafx.fxml, javafx.base;
    opens com.auction.client.microservice to com.google.gson;
    opens com.auction.client to javafx.fxml;

    opens com.auction.common.dto to com.google.gson, javafx.base;
    opens com.auction.common.model.users to com.google.gson;
    opens com.auction.common.model.auctions to com.google.gson;
    opens com.auction.common.model.items to com.google.gson;

    opens com.auction.server.network to com.google.gson;
    opens com.auction.server.runtime to com.google.gson;
    opens com.auction.server.dao to com.google.gson;

    exports com.auction.client;
    exports com.auction.client.controller;
    exports com.auction.client.view;
}