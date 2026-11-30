package com.auction.server.dao;

import com.auction.common.dto.Transaction;
import com.auction.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class TransactionDAOImpl implements TransactionDAO {

    public TransactionDAOImpl() {
        new UserDAO().ensureWalletTransactionSchema();
    }

    @Override
    public List<Transaction> getTransactionsByUser(String userId) {
        List<Transaction> list = new ArrayList<>();
        if (userId == null || userId.isBlank()) {
            return list;
        }

        // 1. Lịch sử Nạp / Rút tiền từ bảng wallet_transactions
        String walletSql = """
                SELECT tx_id, tx_type, amount, description,
                       DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at
                FROM wallet_transactions
                WHERE user_id = ?
                ORDER BY created_at DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(walletSql)) {
            pstmt.setString(1, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(Transaction.walletTx(
                            rs.getInt("tx_id"),
                            rs.getString("tx_type"),
                            rs.getDouble("amount"),
                            rs.getString("description"),
                            rs.getString("created_at")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi tải lịch sử nạp/rút ví: " + e.getMessage());
        }

        // 2. Lịch sử Thắng đấu giá / Bán thành công từ auction_orders
        String orderSql = """
                SELECT o.*, i.name AS product_name,
                       DATE_FORMAT(o.created_at, '%Y-%m-%d %H:%i:%s') AS fmt_created_at
                FROM auction_orders o
                JOIN items i ON o.item_id = i.item_id
                WHERE o.seller_id = ? OR o.winner_id = ?
                ORDER BY o.created_at DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(orderSql)) {
            pstmt.setString(1, userId);
            pstmt.setString(2, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    Transaction tx = mapTransaction(rs);
                    String createdAt = rs.getString("fmt_created_at");
                    if (createdAt != null) tx.setCreatedAt(createdAt);

                    boolean isWinner = userId.equals(tx.getWinnerId());
                    tx.setType(isWinner ? "AUCTION_WIN" : "AUCTION_SOLD");
                    tx.setAmount(tx.getFinalPrice());
                    tx.setDescription((isWinner ? "Thắng đấu giá: " : "Bán thành công: ") + tx.getProductName());
                    list.add(tx);
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi tải lịch sử đơn hàng đấu giá: " + e.getMessage());
        }

        // 3. Lịch sử Thua đấu giá (hoàn cọc)
        String lostSql = """
                SELECT a.auction_id, i.name AS product_name,
                       DATE_FORMAT(a.end_time, '%Y-%m-%d %H:%i:%s') AS end_time_str
                FROM auctions a
                JOIN items i ON a.item_id = i.item_id
                WHERE a.status IN ('FINISHED', 'CLOSED', 'PAID')
                  AND EXISTS (
                      SELECT 1 FROM bids b
                      WHERE b.auction_id = a.auction_id AND b.bidder_id = ?
                  )
                  AND NOT EXISTS (
                      SELECT 1 FROM auction_orders o
                      WHERE o.auction_id = a.auction_id AND o.winner_id = ?
                  )
                ORDER BY a.end_time DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(lostSql)) {
            pstmt.setString(1, userId);
            pstmt.setString(2, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    Transaction tx = new Transaction();
                    tx.setAuctionId(rs.getInt("auction_id"));
                    tx.setProductName(rs.getString("product_name"));
                    tx.setType("AUCTION_LOST");
                    tx.setAmount(0);
                    tx.setFinalPrice(0);
                    tx.setStatus("LOST");
                    tx.setDescription("Thua đấu giá (hoàn cọc): " + rs.getString("product_name"));
                    tx.setCreatedAt(rs.getString("end_time_str"));
                    list.add(tx);
                }
            }
        } catch (SQLException ignored) {
        }

        list.sort(Comparator.comparing(
                tx -> tx.getCreatedAt() != null ? tx.getCreatedAt() : "",
                Comparator.reverseOrder()
        ));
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