package com.auction.server.dao;

import com.auction.server.database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AutoBidDAOImpl implements AutoBidDAO {

    @Override
    public void saveAutoBid(int auctionId, int bidderId, double maxBid, double stepPrice) {
        String sql = """
            INSERT INTO auto_bids (auction_id, bidder_id, max_bid, step_price, is_active)
            VALUES (?, ?, ?, ?, TRUE)
            ON DUPLICATE KEY UPDATE
                max_bid = VALUES(max_bid),
                step_price = VALUES(step_price),
                is_active = TRUE,
                updated_at = NOW()
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, auctionId);
            pstmt.setInt(2, bidderId);
            pstmt.setDouble(3, maxBid);
            pstmt.setDouble(4, stepPrice);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi lưu cấu hình auto-bid.", e);
        }
    }

    @Override
    public List<AutoBidConfig> findAllActive() {
        List<AutoBidConfig> result = new ArrayList<>();
        String sql = "SELECT auction_id, bidder_id, max_bid, step_price FROM auto_bids WHERE is_active = TRUE ORDER BY updated_at ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                result.add(new AutoBidConfig(
                        rs.getInt("auction_id"),
                        rs.getInt("bidder_id"),
                        rs.getDouble("max_bid"),
                        rs.getDouble("step_price")
                ));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi đọc auto-bid active.", e);
        }

        return result;
    }

    @Override
    public List<AutoBidConfig> findActiveByAuction(int auctionId) {
        List<AutoBidConfig> result = new ArrayList<>();
        String sql = "SELECT auction_id, bidder_id, max_bid, step_price FROM auto_bids WHERE auction_id = ? AND is_active = TRUE ORDER BY updated_at ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, auctionId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    result.add(new AutoBidConfig(
                            rs.getInt("auction_id"),
                            rs.getInt("bidder_id"),
                            rs.getDouble("max_bid"),
                            rs.getDouble("step_price")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi đọc auto-bid theo auction.", e);
        }

        return result;
    }

    @Override
    public void deactivate(int auctionId, int bidderId) {
        String sql = "UPDATE auto_bids SET is_active = FALSE WHERE auction_id = ? AND bidder_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, auctionId);
            pstmt.setInt(2, bidderId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi deactivate auto-bid.", e);
        }
    }

    @Override
    public void deactivateAllByAuction(int auctionId) {
        String sql = "UPDATE auto_bids SET is_active = FALSE WHERE auction_id = ? AND is_active = TRUE";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, auctionId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi deactivate toàn bộ auto-bid của auction.", e);
        }
    }

    @Override
    public void logAutoBid(int auctionId, int bidderId, double bidAmount) {
        String sql = "INSERT INTO auto_bid_logs (auction_id, bidder_id, bid_amount) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, auctionId);
            pstmt.setInt(2, bidderId);
            pstmt.setDouble(3, bidAmount);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("Lỗi khi ghi auto_bid_log: " + e.getMessage());
        }
    }
}