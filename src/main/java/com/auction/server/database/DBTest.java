package com.auction.server.database;

import java.sql.Connection;

public class DBTest {
    public static void main(String[] args) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            System.out.println("Connected: " + conn.isValid(5));
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            DatabaseConnection.shutdown();
        }
    }
}