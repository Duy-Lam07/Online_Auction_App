package com.auction.server.dao;

import com.auction.common.dto.UserProfileDTO;
import com.auction.common.model.users.Admin;
import com.auction.common.model.users.Bidder;
import com.auction.common.model.users.Seller;
import com.auction.common.model.users.User;
import com.auction.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class UserDAO {
    private static final AtomicBoolean WALLET_SCHEMA_CHECKED = new AtomicBoolean(false);
    private static final AtomicBoolean WALLET_TX_SCHEMA_CHECKED = new AtomicBoolean(false);
    private static final AtomicBoolean PROFILE_SCHEMA_CHECKED = new AtomicBoolean(false);

    private void ensureWalletSchema() {
        if (!WALLET_SCHEMA_CHECKED.compareAndSet(false, true)) {
            return;
        }

        String sql = "ALTER TABLE users ADD COLUMN unavailable_balance BIGINT NOT NULL DEFAULT 0";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.executeUpdate();
        } catch (SQLException e) {
            if (e.getErrorCode() != 1060) {
                System.err.println("Lỗi tạo cột unavailable_balance: " + e.getMessage());
            }
        }
    }

    public void ensureWalletTransactionSchema() {
        if (!WALLET_TX_SCHEMA_CHECKED.compareAndSet(false, true)) {
            return;
        }

        String sql = """
                CREATE TABLE IF NOT EXISTS wallet_transactions (
                    tx_id INT AUTO_INCREMENT PRIMARY KEY,
                    user_id INT NOT NULL,
                    tx_type VARCHAR(32) NOT NULL,
                    amount BIGINT NOT NULL,
                    description VARCHAR(255),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Lỗi tạo bảng wallet_transactions: " + e.getMessage());
        }
    }

    private void recordWalletTransaction(Connection conn, String userId, String type, long amount, String description) {
        String sql = "INSERT INTO wallet_transactions (user_id, tx_type, amount, description) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Integer.parseInt(userId));
            ps.setString(2, type);
            ps.setLong(3, amount);
            ps.setString(4, description);
            ps.executeUpdate();
        } catch (Exception e) {
            System.err.println("Lỗi ghi lịch sử ví: " + e.getMessage());
        }
    }

    public User authenticate(String username, String password) {
        ensureWalletSchema();
        String sql = """
                SELECT user_id, username, password, role,
                       COALESCE(balance, 0) AS balance,
                       COALESCE(unavailable_balance, 0) AS unavailable_balance
                FROM users
                WHERE username = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }

                String storedPassword = rs.getString("password");
                if (storedPassword == null || !password.equals(storedPassword)) {
                    return null;
                }

                User user = mapUser(rs);
                user.markClean();
                return user;
            }
        } catch (SQLException e) {
            System.err.println("Lỗi kết nối database khi xác thực user: " + e.getMessage());
            throw new IllegalStateException("Không thể kết nối database", e);
        } catch (IllegalArgumentException e) {
            System.err.println("Lỗi xác thực user: " + e.getMessage());
            return null;
        }
    }

    public void createBidder(String username, String password) throws SQLException {
        createUser(username, password, "BIDDER", null);
    }

    public void createUser(String username, String password, String role, String email) throws SQLException {
        ensureWalletSchema();
        ensureProfileSchema();

        String safeRole = "SELLER".equalsIgnoreCase(role) ? "SELLER" : "BIDDER";
        String safeEmail = (email != null && !email.isBlank()) ? email.trim() : null;

        String sql = """
                INSERT INTO users (username, password, role, email, balance, unavailable_balance)
                VALUES (?, ?, ?, ?, 0, 0)
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            pstmt.setString(2, password);
            pstmt.setString(3, safeRole);
            pstmt.setString(4, safeEmail);
            pstmt.executeUpdate();
        }
    }

    public boolean updateUser(User user) {
        ensureWalletSchema();
        // Không ghi đè balance và unavailable_balance từ RAM xuống DB để bảo toàn giao dịch ví trực tiếp dưới DB
        String sql = "UPDATE users SET username = ?, password = ?, role = ? WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, user.getUsername());
            pstmt.setString(2, user.getPassword());
            pstmt.setString(3, user.getRoleDescription().name());
            pstmt.setString(4, user.getId());

            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Lỗi cập nhật user: " + e.getMessage());
            return false;
        }
    }

    public long getLatestBalance(String userId) {
        ensureWalletSchema();
        String sql = "SELECT COALESCE(balance, 0) AS balance FROM users WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, userId);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("balance");
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi đọc số dư user: " + e.getMessage());
        }

        return -1;
    }

    public WalletBalance getWalletBalance(String userId) {
        ensureWalletSchema();
        String sql = """
                SELECT COALESCE(balance, 0) AS balance,
                       COALESCE(unavailable_balance, 0) AS unavailable_balance
                FROM users
                WHERE user_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, userId);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new WalletBalance(rs.getLong("balance"), rs.getLong("unavailable_balance"));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi đọc ví điện tử user: " + e.getMessage());
        }

        return new WalletBalance(-1, -1);
    }

    public boolean deposit(String userId, long amount) {
        ensureWalletSchema();
        ensureWalletTransactionSchema();
        if (amount <= 0) {
            return false;
        }

        String sql = "UPDATE users SET balance = COALESCE(balance, 0) + ? WHERE user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, amount);
            pstmt.setString(2, userId);
            boolean updated = pstmt.executeUpdate() > 0;
            if (updated) {
                recordWalletTransaction(conn, userId, "DEPOSIT", amount, "Nạp tiền vào ví");
            }
            return updated;
        } catch (SQLException e) {
            System.err.println("Lỗi nạp tiền: " + e.getMessage());
            return false;
        }
    }

    public boolean withdraw(String userId, long amount) {
        ensureWalletSchema();
        ensureWalletTransactionSchema();
        if (amount <= 0) {
            return false;
        }

        String lockSql = "SELECT COALESCE(balance, 0) AS balance FROM users WHERE user_id = ? FOR UPDATE";
        String updateSql = "UPDATE users SET balance = balance - ? WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement lockStmt = conn.prepareStatement(lockSql)) {
                    lockStmt.setString(1, userId);
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next() || rs.getLong("balance") < amount) {
                            conn.rollback();
                            return false;
                        }
                    }
                }

                try (PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {
                    updateStmt.setLong(1, amount);
                    updateStmt.setString(2, userId);
                    if (updateStmt.executeUpdate() <= 0) {
                        conn.rollback();
                        return false;
                    }
                }

                recordWalletTransaction(conn, userId, "WITHDRAW", amount, "Rút tiền khỏi ví");
                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(oldAutoCommit);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi rút tiền: " + e.getMessage());
            return false;
        }
    }

    public boolean lockBidFunds(String userId, long newLockedAmount, long previousLockedAmount) {
        ensureWalletSchema();
        long additionalLock = newLockedAmount - previousLockedAmount;
        if (newLockedAmount <= 0 || additionalLock < 0) {
            return false;
        }

        String lockSql = "SELECT balance, unavailable_balance FROM users WHERE user_id = ? FOR UPDATE";

        String updateSql = """
                UPDATE users
                SET balance = balance - ?,
                    unavailable_balance = unavailable_balance + ?
                WHERE user_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement lockStmt = conn.prepareStatement(lockSql)) {
                    lockStmt.setString(1, userId);
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        long currentBalance = rs.getLong("balance");
                        long currentUnavailable = rs.getLong("unavailable_balance");

                        if (currentBalance + currentUnavailable < newLockedAmount) {
                            conn.rollback();
                            return false;
                        }
                        if (currentBalance < additionalLock) {
                            conn.rollback();
                            return false;
                        }
                    }
                }

                try (PreparedStatement pstmt = conn.prepareStatement(updateSql)) {
                    pstmt.setLong(1, additionalLock);
                    pstmt.setLong(2, additionalLock);
                    pstmt.setString(3, userId);
                    boolean updated = pstmt.executeUpdate() > 0;

                    if (updated) {
                        conn.commit();
                        return true;
                    } else {
                        conn.rollback();
                        return false;
                    }
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(oldAutoCommit);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khóa tiền bid: " + e.getMessage());
            return false;
        }
    }

    public boolean releaseBidFunds(String userId, long amount) {
        ensureWalletSchema();
        if (amount <= 0) {
            return true;
        }

        String sql = """
                UPDATE users
                SET balance = balance + ?,
                    unavailable_balance = GREATEST(unavailable_balance - ?, 0)
                WHERE user_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, amount);
            pstmt.setLong(2, amount);
            pstmt.setString(3, userId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Lỗi hoàn tiền bid: " + e.getMessage());
            return false;
        }
    }

    public int forceCompleteStuckOrder(String auctionId) {
        if (auctionId == null || auctionId.isBlank()) return 0;

        String selectSql = """
                SELECT o.order_id, o.winner_id, o.seller_id, o.final_price
                FROM auction_orders o
                WHERE o.auction_id = ?
                  AND o.status = 'WAITING_PAYMENT'
                FOR UPDATE
                """;

        try {
            return executeForceComplete(selectSql, Integer.parseInt(auctionId.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public int forceCompleteStuckOrderByItemId(int itemId) {
        if (itemId <= 0) return 0;

        String selectSql = """
                SELECT o.order_id, o.winner_id, o.seller_id, o.final_price
                FROM auction_orders o
                WHERE o.item_id = ?
                  AND o.status = 'WAITING_PAYMENT'
                FOR UPDATE
                """;

        return executeForceComplete(selectSql, itemId);
    }

    private int executeForceComplete(String selectSql, int paramId) {
        String deductSql = """
                UPDATE users
                SET unavailable_balance = GREATEST(unavailable_balance - ?, 0)
                WHERE user_id = ?
                """;

        String creditSql = "UPDATE users SET balance = balance + ? WHERE user_id = ?";
        String completeOrderSql = "UPDATE auction_orders SET status = 'COMPLETED' WHERE order_id = ?";
        String completeAuctionSql = """
                UPDATE auctions a
                JOIN auction_orders o ON a.auction_id = o.auction_id
                SET a.status = 'PAID'
                WHERE o.order_id = ? AND a.status = 'FINISHED'
                """;

        int fixed = 0;
        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (
                    PreparedStatement selectStmt  = conn.prepareStatement(selectSql);
                    PreparedStatement deductStmt  = conn.prepareStatement(deductSql);
                    PreparedStatement creditStmt  = conn.prepareStatement(creditSql);
                    PreparedStatement orderStmt   = conn.prepareStatement(completeOrderSql);
                    PreparedStatement auctionStmt = conn.prepareStatement(completeAuctionSql)
            ) {
                selectStmt.setInt(1, paramId);
                try (ResultSet rs = selectStmt.executeQuery()) {
                    while (rs.next()) {
                        int orderId     = rs.getInt("order_id");
                        int winnerId    = rs.getInt("winner_id");
                        int sellerId    = rs.getInt("seller_id");
                        long finalPrice = Math.round(rs.getDouble("final_price"));

                        deductStmt.setLong(1, finalPrice);
                        deductStmt.setInt(2, winnerId);
                        deductStmt.executeUpdate();

                        creditStmt.setLong(1, finalPrice);
                        creditStmt.setInt(2, sellerId);
                        creditStmt.executeUpdate();

                        orderStmt.setInt(1, orderId);
                        orderStmt.executeUpdate();

                        auctionStmt.setInt(1, orderId);
                        auctionStmt.executeUpdate();

                        fixed++;
                        System.err.println("[WARN] forceCompleteStuckOrder: orderId=" + orderId
                                + " winner=" + winnerId + " seller=" + sellerId
                                + " price=" + finalPrice + " đã được force complete.");
                    }
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                System.err.println("forceCompleteStuckOrder rollback: " + e.getMessage());
            } finally {
                conn.setAutoCommit(oldAutoCommit);
            }
        } catch (SQLException e) {
            System.err.println("forceCompleteStuckOrder connection error: " + e.getMessage());
        }

        return fixed;
    }

    public boolean isAuctionSeller(String auctionId, String userId) {
        if (auctionId == null || auctionId.isBlank() || userId == null || userId.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM auctions WHERE auction_id = ? AND seller_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, Integer.parseInt(auctionId));
            pstmt.setInt(2, Integer.parseInt(userId));
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException | NumberFormatException e) {
            return false;
        }
    }

    public Bidder findBidderById(String userId) {
        ensureWalletSchema();
        // Cho phép cả BIDDER và SELLER tham gia đặt giá sản phẩm của người khác
        String sql = """
                SELECT user_id, username, password,
                       COALESCE(balance, 0) AS balance,
                       COALESCE(unavailable_balance, 0) AS unavailable_balance
                FROM users
                WHERE user_id = ? AND role IN ('BIDDER', 'SELLER')
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, userId);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new Bidder(
                            rs.getString("user_id"),
                            rs.getString("username"),
                            rs.getString("password"),
                            rs.getLong("balance"),
                            rs.getLong("unavailable_balance")
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi tìm bidder theo id: " + e.getMessage());
        }

        return null;
    }

    public String findUserIdByUsername(String username) {
        String sql = "SELECT user_id FROM users WHERE username = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("user_id");
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi tìm user theo username: " + e.getMessage());
        }

        return null;
    }

    public List<User> getAllUsers() {
        ensureWalletSchema();
        List<User> list = new ArrayList<>();
        String sql = """
                SELECT user_id, username, password, role,
                       COALESCE(balance, 0) AS balance,
                       COALESCE(unavailable_balance, 0) AS unavailable_balance
                FROM users
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                User user = mapUser(rs);
                user.markClean();
                list.add(user);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lấy danh sách user: " + e.getMessage());
        }

        return list;
    }

    public List<User> getPendingSellerRequests() {
        ensureWalletSchema();
        List<User> list = new ArrayList<>();
        String sql = """
                SELECT user_id, username, password, role,
                       COALESCE(balance, 0) AS balance,
                       COALESCE(unavailable_balance, 0) AS unavailable_balance
                FROM users
                WHERE request = 'SELLER'
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                User user = mapUser(rs);
                user.markClean();
                list.add(user);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lấy yêu cầu seller: " + e.getMessage());
        }

        return list;
    }

    public void approveSeller(String userId) {
        String sql = "UPDATE users SET role = 'SELLER', request = NULL WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, userId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Lỗi duyệt seller: " + e.getMessage());
        }
    }

    public void createSellerRequest(String userId) {
        String sql = "UPDATE users SET request = 'SELLER' WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, userId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Lỗi tạo yêu cầu seller: " + e.getMessage());
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        String id = rs.getString("user_id");
        String username = rs.getString("username");
        String password = rs.getString("password");
        String role = rs.getString("role");
        long balance = rs.getLong("balance");
        long unavailableBalance = rs.getLong("unavailable_balance");

        User user;
        if ("ADMIN".equalsIgnoreCase(role)) {
            user = new Admin(id, username, password, balance, unavailableBalance);
        } else if ("SELLER".equalsIgnoreCase(role)) {
            user = new Seller(id, username, password, balance, unavailableBalance);
        } else {
            user = new Bidder(id, username, password, balance, unavailableBalance);
        }

        user.loadWallet(balance, unavailableBalance);
        return user;
    }

    public record WalletBalance(long availableBalance, long unavailableBalance) {}

    private void ensureProfileSchema() {
        if (!PROFILE_SCHEMA_CHECKED.compareAndSet(false, true)) return;
        String[] alters = {
                "ALTER TABLE users ADD COLUMN display_name VARCHAR(100) NULL",
                "ALTER TABLE users ADD COLUMN gender VARCHAR(10) NULL",
                "ALTER TABLE users ADD COLUMN full_name VARCHAR(100) NULL",
                "ALTER TABLE users ADD COLUMN phone VARCHAR(20) NULL",
                "ALTER TABLE users ADD COLUMN email VARCHAR(100) NULL",
                "ALTER TABLE users ADD COLUMN address VARCHAR(255) NULL"
        };
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (String sql : alters) {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.executeUpdate();
                } catch (SQLException e) {
                    if (e.getErrorCode() != 1060) {
                        System.err.println("Profile schema warn: " + e.getMessage());
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi kiểm tra profile schema: " + e.getMessage());
        }
    }

    public UserProfileDTO getProfile(String userId) {
        ensureProfileSchema();
        String sql = """
            SELECT user_id, username, display_name, gender, full_name, phone, email, address
            FROM users WHERE user_id = ?
            """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String displayName = rs.getString("display_name");
                    String uname = rs.getString("username");
                    if (displayName == null || displayName.isBlank()) displayName = uname;
                    return new UserProfileDTO(
                            rs.getString("user_id"), uname, displayName,
                            rs.getString("gender"), rs.getString("full_name"),
                            rs.getString("phone"), rs.getString("email"), rs.getString("address")
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi đọc profile: " + e.getMessage());
        }
        return null;
    }

    public boolean updateProfile(UserProfileDTO dto) {
        ensureProfileSchema();
        if (dto == null || dto.getUserId() == null || dto.getUserId().isBlank()) {
            return false;
        }
        String sql = """
            UPDATE users
            SET display_name = COALESCE(?, display_name),
                gender = COALESCE(?, gender),
                full_name = COALESCE(?, full_name),
                phone = COALESCE(?, phone),
                email = COALESCE(?, email),
                address = COALESCE(?, address)
            WHERE user_id = ?
            """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dto.getDisplayName());
            ps.setString(2, dto.getGender());
            ps.setString(3, dto.getFullName());
            ps.setString(4, dto.getPhone());
            ps.setString(5, dto.getEmail());
            ps.setString(6, dto.getAddress());
            ps.setString(7, dto.getUserId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Lỗi cập nhật profile: " + e.getMessage());
            return false;
        }
    }
}