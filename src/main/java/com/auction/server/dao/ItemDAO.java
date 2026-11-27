package com.auction.server.dao;

import com.auction.common.model.items.Item;
import com.auction.common.model.items.ItemFactory;
import com.auction.server.database.DatabaseConnection;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ItemDAO {

    public boolean save(Item item, String category, String imagePath, int sellerId) {
        int numericId;
        try {
            numericId = Integer.parseInt(item.getId());
            if (numericId <= 0) {
                numericId = generateNumericId();
            }
        } catch (NumberFormatException e) {
            numericId = generateNumericId();
        }

        String normalizedCategory = ItemFactory.normalizeCategory(category);
        ItemFactory.enforceItemFields(item, item.getName(), item.getDescription(), normalizedCategory);

        String sql = """
                INSERT INTO items (item_id, seller_id, name, description, category, image_path)
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, numericId);
            pstmt.setInt(2, sellerId);
            pstmt.setString(3, item.getName());
            pstmt.setString(4, item.getDescription());
            pstmt.setString(5, normalizedCategory);
            setNullableString(pstmt, 6, imagePath);

            boolean saved = pstmt.executeUpdate() > 0;
            if (saved) {
                assignItemId(item, String.valueOf(numericId));
            }
            return saved;
        } catch (SQLException e) {
            System.err.println("Can't save item: " + e.getMessage());
            System.err.println("SQL State: " + e.getSQLState() + ", Error code: " + e.getErrorCode());
            return false;
        }
    }

    public List<Item> getItemsBySeller(int sellerId) {
        List<Item> list = new ArrayList<>();
        String sql = """
                SELECT item_id, name, description, category, image_path
                FROM items
                WHERE seller_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, sellerId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToItem(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("List: " + e.getMessage());
        }

        return list;
    }

    public boolean deleteItem(String itemId) {
        String sql = """
                DELETE FROM items
                WHERE item_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(itemId));
            return pstmt.executeUpdate() > 0;
        } catch (SQLException | NumberFormatException e) {
            System.err.println("Loi xoa san pham: " + e.getMessage());
            return false;
        }
    }

    public boolean updateItem(
            String itemId,
            String name,
            String description,
            String category,
            String imagePath,
            int sellerId
    ) {
        String normalizedCategory = ItemFactory.normalizeCategory(category);
        String sql = """
                UPDATE items
                SET name = ?,
                    description = ?,
                    category = ?,
                    image_path = ?
                WHERE item_id = ?
                  AND seller_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, name);
            pstmt.setString(2, description);
            pstmt.setString(3, normalizedCategory);
            setNullableString(pstmt, 4, imagePath);
            pstmt.setInt(5, Integer.parseInt(itemId));
            pstmt.setInt(6, sellerId);

            return pstmt.executeUpdate() > 0;
        } catch (SQLException | NumberFormatException e) {
            System.err.println("Loi cap nhat san pham: " + e.getMessage());
            return false;
        }
    }

    public boolean isOwnedBySeller(String itemId, int sellerId) {
        String sql = """
                SELECT COUNT(*)
                FROM items
                WHERE item_id = ?
                  AND seller_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(itemId));
            pstmt.setInt(2, sellerId);

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException | NumberFormatException e) {
            System.err.println("Loi kiem tra chu so huu san pham: " + e.getMessage());
            return false;
        }
    }

    public Item findById(String itemId) {
        String sql = """
                SELECT item_id, name, description, category, image_path
                FROM items
                WHERE item_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(itemId));

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToItem(rs);
                }
            }
        } catch (SQLException | NumberFormatException e) {
            System.err.println("Loi tim item theo id: " + e.getMessage());
        }

        return null;
    }

    private Item mapResultSetToItem(ResultSet rs) throws SQLException {
        String id = String.valueOf(rs.getInt("item_id"));
        String name = rs.getString("name");
        String description = rs.getString("description");
        String category = rs.getString("category");
        String imagePath = rs.getString("image_path");

        String normalizedCategory = ItemFactory.normalizeCategory(category);
        Item item = ItemFactory.createNewItem(normalizedCategory, name, description);
        ItemFactory.enforceItemFields(item, name, description, normalizedCategory);
        assignItemId(item, id);
        item.setImagePath(imagePath);
        item.setImageUrl(imagePath);
        return item;
    }

    private int generateNumericId() {
        return (int) (Math.abs(System.nanoTime()) % 1_000_000_000L) + 1;
    }

    private void assignItemId(Item item, String id) {
        if (item == null || id == null) return;
        try {
            Method m = item.getClass().getMethod("setId", String.class);
            m.invoke(item, id);
            return;
        } catch (Exception ignored) {
        }
        Class<?> cls = item.getClass();
        while (cls != null) {
            try {
                Field f = cls.getDeclaredField("id");
                f.setAccessible(true);
                f.set(item, id);
                return;
            } catch (Exception ignored) {
                cls = cls.getSuperclass();
            }
        }
    }

    private void setNullableString(PreparedStatement pstmt, int index, String value) throws SQLException {
        if (value == null || value.isBlank()) {
            pstmt.setNull(index, Types.VARCHAR);
        } else {
            pstmt.setString(index, value);
        }
    }
}