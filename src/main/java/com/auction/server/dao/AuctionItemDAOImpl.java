package com.auction.server.dao;

import com.auction.server.database.DatabaseConnection;
import com.auction.server.AuctionItem;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AuctionItemDAOImpl implements AuctionItemDAO {

    @Override
    public List<AuctionItem> getAllOpenItems() {
        List<AuctionItem> items = new ArrayList<>();
        String query = "SELECT * FROM auction_items";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(query)) {

            while (rs.next()) {
                items.add(new AuctionItem(
                        rs.getInt("id"),
                        rs.getString("item_name"),
                        rs.getDouble("current_bid")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return items;
    }

    @Override
    public double getCurrentBid(int itemId) {
        String query = "SELECT current_bid FROM auction_items WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(query)) {
            pstmt.setInt(1, itemId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble("current_bid");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return -1;
    }

    @Override
    public boolean updateBid(int itemId, double newBidAmount) {
        String query = "UPDATE auction_items SET current_bid = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(query)) {
            pstmt.setDouble(1, newBidAmount);
            pstmt.setInt(2, itemId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
    public double getStepPriceByItemId(int itemId) {
        String query = "SELECT IFNULL(a.step_price, 0) AS step_price " +
                "FROM auctions a WHERE a.item_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(query)) {
            pstmt.setInt(1, itemId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble("step_price");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }
    @Override
    public java.sql.Timestamp getEndTimeByItemId(int itemId) {
        String query = "SELECT end_time FROM auctions WHERE item_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(query)) {

            pstmt.setInt(1, itemId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getTimestamp("end_time");
                }
            }
        } catch (Exception e) {
            System.err.println("Lỗi khi lấy thời gian kết thúc: " + e.getMessage());
        }

        return null;
    }
}