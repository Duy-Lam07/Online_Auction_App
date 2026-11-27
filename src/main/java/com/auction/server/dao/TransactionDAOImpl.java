package com.auction.server.dao;

import com.auction.server.database.DatabaseConnection;
import com.auction.common.dto.Transaction;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TransactionDAOImpl implements TransactionDAO {

    @Override
    public List<Transaction> getTransactionsByUser(String userId) {
        List<Transaction> list = new ArrayList<>();
        String sql = """
                SELECT o.*, i.name AS product_name
                FROM auction_orders o
                JOIN items i ON o.item_id = i.item_id
                WHERE o.seller_id = ? OR o.winner_id = ?
                ORDER BY o.created_at DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, userId);
            pstmt.setString(2, userId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapTransaction(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Loi tai lich su giao dich: " + e.getMessage());
        }

        return list;
    }

    @Override
    public List<Transaction> getAllTransactions() {
        List<Transaction> list = new ArrayList<>();
        String sql = """
                SELECT o.*, i.name AS product_name
                FROM auction_orders o
                JOIN items i ON o.item_id = i.item_id

                ORDER BY o.created_at DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                list.add(mapTransaction(rs));
            }
        } catch (SQLException e) {
            System.err.println("Loi tai tat ca giao dich: " + e.getMessage());
        }

        return list;
    }

    private Transaction mapTransaction(ResultSet rs) throws SQLException {
        return new Transaction(
                rs.getInt("order_id"),
                rs.getInt("auction_id"),
                rs.getString("product_name"),
                rs.getString("seller_id"),
                rs.getString("winner_id"),
                rs.getDouble("final_price"),
                rs.getString("status"),
                rs.getString("created_at")
        );
    }
}