package com.auction.server.dao;
import com.auction.client.controller.temp.Transaction;
import com.auction.server.database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
public class TransactionDAOImpl implements TransactionDAO {
    private static final String BASE_SELECT = """
            SELECT o.order_id,
                   o.seller_id,
                   o.winner_id,
                   o.final_price,
                   o.status,
                   o.created_at,
                   i.name AS product_name,
                   s.username AS seller_username,
                   w.username AS winner_username
            FROM auction_orders o
            JOIN items i ON o.item_id = i.item_id
            LEFT JOIN users s ON o.seller_id = s.user_id
            LEFT JOIN users w ON o.winner_id = w.user_id
            """;
    @Override
    public List<Transaction> getTransactionsByUser(String userId) {
        List<Transaction> list = new ArrayList<>();
        if (userId == null || userId.isBlank()) {
            return list;
        }
        int parsedUserId;
        try {
            parsedUserId = Integer.parseInt(userId.trim());
        } catch (NumberFormatException e) {
            System.err.println("userId khong hop le: " + userId);
            return list;
        }
        String sql = BASE_SELECT + """
                WHERE o.seller_id = ? OR o.winner_id = ?
                ORDER BY o.created_at DESC
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, parsedUserId);
            pstmt.setInt(2, parsedUserId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapTransaction(rs, parsedUserId));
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
        String sql = BASE_SELECT + """
                ORDER BY o.created_at DESC
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(mapTransaction(rs, null));
            }
        } catch (SQLException e) {
            System.err.println("Loi tai tat ca giao dich: " + e.getMessage());
        }
        return list;
    }
    private Transaction mapTransaction(ResultSet rs, Integer currentUserId) throws SQLException {
        int sellerId = rs.getInt("seller_id");
        int winnerId = rs.getInt("winner_id");
        String sellerUsername = rs.getString("seller_username");
        String winnerUsername = rs.getString("winner_username");
        String productName = rs.getString("product_name");
        String status = rs.getString("status");
        double finalPrice = rs.getDouble("final_price");
        Timestamp createdAt = rs.getTimestamp("created_at");
        LocalDateTime dateTime = (createdAt != null) ? createdAt.toLocalDateTime() : null;
        String sellerDisplay = (sellerUsername != null && !sellerUsername.isBlank())
                ? sellerUsername : String.valueOf(sellerId);
        String winnerDisplay = (winnerUsername != null && !winnerUsername.isBlank())
                ? winnerUsername : String.valueOf(winnerId);
        String username;
        String type;
        if (currentUserId != null) {
            boolean isSeller = (sellerId == currentUserId);
            username = isSeller ? sellerDisplay : winnerDisplay;
            String roleAction = isSeller ? "Bán" : "Mua";
            type = roleAction + ": " + productName + " (" + status + ")";
        } else {
            username = winnerDisplay + " -> " + sellerDisplay;
            type = productName + " (" + status + ")";
        }
        return new Transaction(username, type, finalPrice, dateTime);
    }
}