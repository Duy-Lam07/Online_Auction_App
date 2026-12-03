package com.auction.server.dao;

import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.BidHistoryPoint;
import com.auction.common.dto.DashboardStatsDTO;
import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.dto.UserBidHistoryDTO;
import com.auction.common.model.auctions.Auction;
import com.auction.common.model.auctions.AuctionStatus;
import com.auction.common.model.items.Item;
import com.auction.common.model.users.Bidder;
import com.auction.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class AuctionDAOImpl implements AuctionDAO {
    private static final AtomicBoolean STATUS_SCHEMA_CHECKED = new AtomicBoolean(false);

    private final ItemDAO itemDAO;
    private final UserDAO userDAO;

    public AuctionDAOImpl() {
        this(new ItemDAO(), new UserDAO());
    }

    public AuctionDAOImpl(ItemDAO itemDAO, UserDAO userDAO) {
        this.itemDAO = itemDAO;
        this.userDAO = userDAO;
    }

    private void ensureAuctionStatusSchema() {
        if (!STATUS_SCHEMA_CHECKED.compareAndSet(false, true)) {
            return;
        }
        String sql = "ALTER TABLE auctions MODIFY COLUMN status VARCHAR(30) NOT NULL DEFAULT 'OPEN'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Lưu ý schema auctions.status: " + e.getMessage());
        }
    }

    @Override
    public String createAuction(Auction auction, String sellerId) {
        return createAuction(auction, sellerId, 0);
    }

    @Override
    public List<AuctionSummary> findAllAuctionSummaries() {
        List<AuctionSummary> result = new ArrayList<>();
        String sql = """
                SELECT
                    a.auction_id, i.item_id, i.name, i.description, i.category, i.image_path,
                    a.starting_price, a.current_highest_bid, IFNULL(a.step_price, 0) AS step_price,
                    a.start_time, a.end_time, a.status, w.username AS winner_username
                FROM auctions a
                JOIN items i ON a.item_id = i.item_id
                LEFT JOIN users w ON a.leading_bidder_id = w.user_id
                ORDER BY a.end_time DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                AuctionSummary summary = new AuctionSummary(
                        String.valueOf(rs.getInt("auction_id")),
                        String.valueOf(rs.getInt("item_id")),
                        rs.getString("name"),
                        rs.getString("description"),
                        rs.getString("category"),
                        rs.getString("image_path"),
                        rs.getDouble("starting_price"),
                        rs.getDouble("current_highest_bid"),
                        rs.getDouble("step_price"),
                        String.valueOf(rs.getObject("start_time")),
                        String.valueOf(rs.getObject("end_time")),
                        rs.getString("status"),
                        rs.getString("winner_username")
                );
                result.add(summary);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi lấy tất cả phiên đấu giá.", e);
        }
        return result;
    }

    @Override
    public String createAuction(Auction auction, String sellerId, double stepPrice) {
        ensureAuctionStatusSchema();
        System.out.println("[DEBUG] AuctionDAOImpl.createAuction received stepPrice: " + stepPrice);
        String sql = """
                INSERT INTO auctions (item_id, seller_id, starting_price, step_price, current_highest_bid, leading_bidder_id, start_time, end_time, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setInt(1, Integer.parseInt(auction.getItem().getId()));
            pstmt.setInt(2, Integer.parseInt(sellerId));
            pstmt.setDouble(3, auction.getStartingPrice());
            pstmt.setDouble(4, stepPrice);
            pstmt.setDouble(5, auction.getCurrentHighestBid());
            pstmt.setNull(6, java.sql.Types.INTEGER);
            pstmt.setObject(7, auction.getStartTime());
            pstmt.setObject(8, auction.getEndTime());
            pstmt.setString(9, auction.getStatus().name());

            int affectedRows = pstmt.executeUpdate();
            if (affectedRows == 0) throw new RuntimeException("Tạo auction thất bại.");

            try (ResultSet keys = pstmt.getGeneratedKeys()) {
                if (keys.next()) return String.valueOf(keys.getInt(1));
            }
            throw new RuntimeException("Không lấy được auction_id sau khi tạo auction.");
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi tạo auction.", e);
        }
    }

    @Override
    public List<AuctionSummary> getRecentSoldAuctions() {
        List<AuctionSummary> result = new ArrayList<>();
        String sql = """
                SELECT i.name AS item_name, a.current_highest_bid, a.end_time
                FROM auctions a
                JOIN items i ON a.item_id = i.item_id
                WHERE a.status = 'FINISHED'
                ORDER BY a.end_time DESC
                LIMIT 6
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                AuctionSummary summary = new AuctionSummary(
                        null, null, rs.getString("item_name"), null, null, null, 0.0,
                        rs.getDouble("current_highest_bid"), 0.0, null,
                        String.valueOf(rs.getObject("end_time")), "FINISHED", null
                );
                result.add(summary);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    @Override
    public Optional<Auction> findById(String auctionId) {
        String sql = """
                SELECT auction_id, item_id, seller_id, starting_price, IFNULL(step_price, 0) AS step_price,
                       current_highest_bid, leading_bidder_id, start_time, end_time, status
                FROM auctions WHERE auction_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(auctionId));
            try (ResultSet rs = pstmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();

                String itemId = String.valueOf(rs.getInt("item_id"));
                Item item = itemDAO.findById(itemId);
                if (item == null) return Optional.empty();

                Bidder leadingBidder = null;
                int leadingBidderId = rs.getInt("leading_bidder_id");
                if (!rs.wasNull()) {
                    leadingBidder = userDAO.findBidderById(String.valueOf(leadingBidderId));
                }

                Auction auction = new Auction(
                        item, rs.getDouble("starting_price"), rs.getDouble("step_price"),
                        rs.getObject("start_time", LocalDateTime.class), rs.getObject("end_time", LocalDateTime.class),
                        AuctionStatus.valueOf(rs.getString("status")), rs.getDouble("current_highest_bid"), leadingBidder
                );
                return Optional.of(auction);
            }
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi tìm auction theo id.", e);
        }
    }

    @Override
    public Optional<Auction> findOpenByItemId(String itemId) {
        String sql = """
                SELECT auction_id, item_id, seller_id, starting_price, IFNULL(step_price, 0) AS step_price,
                       current_highest_bid, leading_bidder_id, start_time, end_time, status
                FROM auctions WHERE item_id = ? AND status IN ('OPEN', 'PENDING')
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(itemId));
            try (ResultSet rs = pstmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();

                Item item = itemDAO.findById(itemId);
                if (item == null) return Optional.empty();

                Bidder leadingBidder = null;
                int leadingBidderId = rs.getInt("leading_bidder_id");
                if (!rs.wasNull()) {
                    leadingBidder = userDAO.findBidderById(String.valueOf(leadingBidderId));
                }

                Auction auction = new Auction(
                        item, rs.getDouble("starting_price"), rs.getDouble("step_price"),
                        rs.getObject("start_time", LocalDateTime.class), rs.getObject("end_time", LocalDateTime.class),
                        AuctionStatus.valueOf(rs.getString("status")), rs.getDouble("current_highest_bid"), leadingBidder
                );
                return Optional.of(auction);
            }
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi tìm auction OPEN/PENDING theo item.", e);
        }
    }

    @Override
    public Optional<Auction> findLatestByItemId(String itemId) {
        String sql = """
                SELECT auction_id, item_id, seller_id, starting_price, IFNULL(step_price, 0) AS step_price,
                       current_highest_bid, leading_bidder_id, start_time, end_time, status
                FROM auctions WHERE item_id = ? ORDER BY auction_id DESC LIMIT 1
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(itemId));
            try (ResultSet rs = pstmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();

                Item item = itemDAO.findById(itemId);
                if (item == null) return Optional.empty();

                Bidder leadingBidder = null;
                int leadingBidderId = rs.getInt("leading_bidder_id");
                if (!rs.wasNull()) {
                    leadingBidder = userDAO.findBidderById(String.valueOf(leadingBidderId));
                }

                Auction auction = new Auction(
                        item, rs.getDouble("starting_price"), rs.getDouble("step_price"),
                        rs.getObject("start_time", LocalDateTime.class), rs.getObject("end_time", LocalDateTime.class),
                        AuctionStatus.valueOf(rs.getString("status")), rs.getDouble("current_highest_bid"), leadingBidder
                );
                return Optional.of(auction);
            }
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi tìm auction mới nhất theo item.", e);
        }
    }

    @Override
    public Map<String, ProductAuctionInfo> findLatestAuctionInfoByItemIds(List<String> itemIds) {
        if (itemIds == null || itemIds.isEmpty()) return Collections.emptyMap();

        String placeholders = String.join(",", Collections.nCopies(itemIds.size(), "?"));
        String sql = """
                SELECT a.item_id, a.current_highest_bid, a.start_time, a.end_time, a.status
                FROM auctions a
                JOIN (
                    SELECT item_id, MAX(auction_id) AS latest_auction_id
                    FROM auctions WHERE item_id IN (%s) GROUP BY item_id
                ) latest ON a.auction_id = latest.latest_auction_id
                """.formatted(placeholders);

        Map<String, ProductAuctionInfo> result = new HashMap<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < itemIds.size(); i++) {
                pstmt.setInt(i + 1, Integer.parseInt(itemIds.get(i)));
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    ProductAuctionInfo info = new ProductAuctionInfo(
                            String.valueOf(rs.getInt("item_id")),
                            rs.getDouble("current_highest_bid"),
                            rs.getObject("start_time", LocalDateTime.class),
                            rs.getObject("end_time", LocalDateTime.class),
                            rs.getString("status")
                    );
                    result.put(info.getItemId(), info);
                }
            }
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi tải thông tin auction cho danh sách sản phẩm.", e);
        }
        return result;
    }

    @Override
    public void updateStatus(String auctionId, AuctionStatus status) {
        String sql = "UPDATE auctions SET status = ? WHERE auction_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, status.name());
            pstmt.setInt(2, Integer.parseInt(auctionId));
            pstmt.executeUpdate();
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi cập nhật trạng thái auction.", e);
        }
    }

    @Override
    public void updateCurrentBid(String auctionId, double currentHighestBid, String leadingBidderId, AuctionStatus status) {
        String sql = "UPDATE auctions SET current_highest_bid = ?, leading_bidder_id = ?, status = ? WHERE auction_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setDouble(1, currentHighestBid);
            if (leadingBidderId == null || leadingBidderId.isBlank()) {
                pstmt.setNull(2, java.sql.Types.INTEGER);
            } else {
                pstmt.setInt(2, Integer.parseInt(leadingBidderId));
            }
            pstmt.setString(3, status.name());
            pstmt.setInt(4, Integer.parseInt(auctionId));
            pstmt.executeUpdate();
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi cập nhật giá hiện tại.", e);
        }
    }

    @Override
    public void saveBidTransaction(String auctionId, String bidderId, double amount, LocalDateTime bidTime) {
        String sql = "INSERT INTO bid_transactions (auction_id, bidder_id, amount, bid_time) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(auctionId));
            pstmt.setInt(2, Integer.parseInt(bidderId));
            pstmt.setDouble(3, amount);
            pstmt.setObject(4, bidTime);
            pstmt.executeUpdate();
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi lưu lịch sử bid.", e);
        }
    }

    @Override
    public void markAsPaid(String auctionId) {
        updateStatus(auctionId, AuctionStatus.PAID);
    }

    @Override
    public List<BidHistoryPoint> findBidHistoryByAuctionId(String auctionId) {
        List<BidHistoryPoint> result = new ArrayList<>();
        String sql = """
                SELECT bt.amount, bt.bid_time, u.username
                FROM bid_transactions bt
                LEFT JOIN users u ON bt.bidder_id = u.user_id
                WHERE bt.auction_id = ?
                ORDER BY bt.bid_time ASC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(auctionId));

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    Object bidTime = rs.getObject("bid_time");
                    double amount = rs.getDouble("amount");
                    String bidderUsername = rs.getString("username");
                    String timeStr = (bidTime == null) ? "" : String.valueOf(bidTime);

                    result.add(new BidHistoryPoint(amount, timeStr, bidderUsername));
                }
            }
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi lấy lịch sử đấu giá.", e);
        }
        return result;
    }

    @Override
    public List<UserBidHistoryDTO> findUserBidHistory(String userId) {
        List<UserBidHistoryDTO> result = new ArrayList<>();
        if (userId == null || userId.isBlank()) {
            return result;
        }

        int bidderIdInt;
        try {
            bidderIdInt = Integer.parseInt(userId.trim());
        } catch (NumberFormatException e) {
            return result;
        }

        String sql = """
                SELECT
                    a.auction_id,
                    i.name AS item_name,
                    COALESCE(MAX(bt.amount), a.current_highest_bid) AS user_bid_amount,
                    a.current_highest_bid AS final_price,
                    a.leading_bidder_id,
                    a.end_time,
                    a.status,
                    COALESCE(s.username, 'Hệ thống') AS seller_username
                FROM auctions a
                JOIN items i ON a.item_id = i.item_id
                LEFT JOIN users s ON a.seller_id = s.user_id
                LEFT JOIN bid_transactions bt ON bt.auction_id = a.auction_id AND bt.bidder_id = ?
                WHERE bt.bidder_id IS NOT NULL OR a.leading_bidder_id = ?
                GROUP BY a.auction_id, i.name, a.current_highest_bid, a.leading_bidder_id, a.end_time, a.status, s.username
                ORDER BY a.end_time DESC
                """;

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, bidderIdInt);
            pstmt.setInt(2, bidderIdInt);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    int leadingId = rs.getInt("leading_bidder_id");
                    boolean isLeading = !rs.wasNull() && leadingId == bidderIdInt;

                    String status = rs.getString("status");
                    java.sql.Timestamp endTs = rs.getTimestamp("end_time");
                    boolean isExpired = endTs != null && !endTs.toLocalDateTime().isAfter(LocalDateTime.now());

                    String resultText;
                    if ("CANCELED".equalsIgnoreCase(status) || "REJECTED".equalsIgnoreCase(status)) {
                        resultText = "Đã hủy";
                    } else if ("FINISHED".equalsIgnoreCase(status) || "PAID".equalsIgnoreCase(status) || isExpired) {
                        resultText = isLeading ? "Đã thắng" : "Đã thua";
                    } else {
                        resultText = isLeading ? "Đang dẫn đầu" : "Bị vượt giá";
                    }

                    String endTimeStr = endTs != null ? endTs.toLocalDateTime().format(fmt) : "";

                    result.add(new UserBidHistoryDTO(
                            rs.getString("item_name"),
                            rs.getDouble("user_bid_amount"),
                            rs.getDouble("final_price"),
                            resultText,
                            endTimeStr,
                            rs.getString("seller_username")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy lịch sử tham gia đấu giá của user: " + e.getMessage());
        }
        return result;
    }

    @Override
    public boolean existsByItemId(String itemId) {
        String sql = "SELECT COUNT(*) FROM auctions WHERE item_id = ? AND status IN ('OPEN', 'RUNNING')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, Integer.parseInt(itemId));
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi kiểm tra auction của item.", e);
        }
    }

    @Override
    public void finishExpiredAuctions() {
        String sql = """
                UPDATE auctions
                SET status = 'FINISHED'
                WHERE end_time <= NOW()
                  AND status IN ('OPEN', 'RUNNING')
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            int rowsAffected = pstmt.executeUpdate();
            if (rowsAffected > 0) {
                System.out.println("[WORKER] Đã đóng " + rowsAffected + " phiên đấu giá hết hạn.");
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi quét đóng phiên đấu giá hết hạn: " + e.getMessage());
        }
    }

    @Override
    public List<AuctionResultNotification> findFinishedAuctionNotificationsPendingOrder() {
        List<AuctionResultNotification> notifications = new ArrayList<>();
        String sql = """
                SELECT a.auction_id, a.item_id, i.name AS item_name, a.seller_id,
                       a.leading_bidder_id AS winner_id, a.current_highest_bid, u.username AS winner_username
                FROM auctions a
                JOIN items i ON a.item_id = i.item_id
                JOIN users u ON a.leading_bidder_id = u.user_id
                WHERE a.status = 'FINISHED' AND a.leading_bidder_id IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM auction_orders o WHERE o.auction_id = a.auction_id)
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                notifications.add(new AuctionResultNotification(
                        rs.getInt("auction_id"), rs.getInt("item_id"), rs.getString("item_name"),
                        rs.getInt("seller_id"), rs.getInt("winner_id"), rs.getString("winner_username"),
                        Math.round(rs.getDouble("current_highest_bid"))
                ));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi lấy thông báo kết quả đấu giá.", e);
        }
        return notifications;
    }

    @Override
    public List<AuctionSummary> findOpenAuctionSummaries() {
        List<AuctionSummary> result = new ArrayList<>();
        String sql = """
                SELECT
                    a.auction_id, i.item_id, i.name, i.description, i.category, i.image_path,
                    a.starting_price, a.current_highest_bid, IFNULL(a.step_price, 0) AS step_price,
                    a.start_time, a.end_time, a.status, w.username AS winner_username,
                    (SELECT COUNT(*) FROM bid_transactions bt WHERE bt.auction_id = a.auction_id) AS bid_count
                FROM auctions a
                JOIN items i ON a.item_id = i.item_id
                LEFT JOIN users w ON a.leading_bidder_id = w.user_id
                WHERE a.status IN ('OPEN', 'RUNNING') AND a.end_time > NOW()
                ORDER BY (bid_count > 5) DESC, a.end_time ASC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                int bidCount = rs.getInt("bid_count");
                AuctionSummary summary = new AuctionSummary(
                        String.valueOf(rs.getInt("auction_id")), String.valueOf(rs.getInt("item_id")),
                        rs.getString("name"), rs.getString("description"), rs.getString("category"),
                        rs.getString("image_path"), rs.getDouble("starting_price"), rs.getDouble("current_highest_bid"),
                        rs.getDouble("step_price"), String.valueOf(rs.getObject("start_time")),
                        String.valueOf(rs.getObject("end_time")), rs.getString("status"), rs.getString("winner_username")
                );
                summary.setBidCount(bidCount);
                result.add(summary);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi lấy danh sách phiên đấu giá đang mở.", e);
        }
        return result;
    }

    @Override
    public void createOrdersForFinishedAuctions() {
        String sql = """
                INSERT INTO auction_orders (auction_id, item_id, seller_id, winner_id, final_price, status)
                SELECT a.auction_id, a.item_id, a.seller_id, a.leading_bidder_id, a.current_highest_bid, 'WAITING_PAYMENT'
                FROM auctions a
                WHERE a.status = 'FINISHED' AND a.leading_bidder_id IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM auction_orders o WHERE o.auction_id = a.auction_id)
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi tạo lịch sử đấu giá.", e);
        }
    }

    @Override
    public List<PaymentNotification> payWaitingOrders() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return payWaitingOrders(conn);
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi thanh toán đơn đấu giá.", e);
        }
    }

    private List<PaymentNotification> payWaitingOrders(Connection conn) throws SQLException {
        List<PaymentNotification> paidNotifications = new ArrayList<>();
        boolean oldAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);

        String selectSql = """
                SELECT o.order_id, o.auction_id, o.seller_id, o.winner_id, o.final_price
                FROM auction_orders o
                JOIN auctions a ON o.auction_id = a.auction_id
                WHERE o.status = 'WAITING_PAYMENT'
                  AND a.end_time <= NOW()
                FOR UPDATE
                """;
        String deductWinnerSql = "UPDATE users SET unavailable_balance = GREATEST(unavailable_balance - ?, 0) WHERE user_id = ? AND unavailable_balance >= ?";
        String creditSellerSql = "UPDATE users SET balance = balance + ? WHERE user_id = ?";
        String updateOrderSql = "UPDATE auction_orders SET status = 'COMPLETED' WHERE order_id = ? AND status = 'WAITING_PAYMENT'";
        String updateAuctionSql = "UPDATE auctions SET status = 'PAID' WHERE auction_id = ? AND status = 'FINISHED'";

        try (PreparedStatement selectStmt = conn.prepareStatement(selectSql);
             PreparedStatement deductWinnerStmt = conn.prepareStatement(deductWinnerSql);
             PreparedStatement creditSellerStmt = conn.prepareStatement(creditSellerSql);
             PreparedStatement updateOrderStmt = conn.prepareStatement(updateOrderSql);
             PreparedStatement updateAuctionStmt = conn.prepareStatement(updateAuctionSql);
             ResultSet rs = selectStmt.executeQuery()) {

            while (rs.next()) {
                int orderId = rs.getInt("order_id");
                int auctionId = rs.getInt("auction_id");
                int sellerId = rs.getInt("seller_id");
                int winnerId = rs.getInt("winner_id");
                long finalPrice = Math.round(rs.getDouble("final_price"));

                deductWinnerStmt.setLong(1, finalPrice);
                deductWinnerStmt.setInt(2, winnerId);
                deductWinnerStmt.setLong(3, finalPrice);

                if (deductWinnerStmt.executeUpdate() == 0) continue;

                creditSellerStmt.setLong(1, finalPrice);
                creditSellerStmt.setInt(2, sellerId);
                creditSellerStmt.executeUpdate();

                updateOrderStmt.setInt(1, orderId);
                updateOrderStmt.executeUpdate();

                updateAuctionStmt.setInt(1, auctionId);
                updateAuctionStmt.executeUpdate();

                paidNotifications.add(new PaymentNotification(orderId, auctionId, sellerId, winnerId, finalPrice));
            }
            conn.commit();
            return paidNotifications;
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(oldAutoCommit);
        }
    }

    @Override
    public boolean syncBidFromSession(int itemId, double newBid, String leadingBidderId) {
        String sql = "UPDATE auctions SET current_highest_bid = ?, leading_bidder_id = ? WHERE item_id = ? AND status IN ('OPEN', 'RUNNING')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setDouble(1, newBid);
            if (leadingBidderId == null || leadingBidderId.isBlank()) {
                pstmt.setNull(2, java.sql.Types.INTEGER);
            } else {
                pstmt.setInt(2, Integer.parseInt(leadingBidderId));
            }
            pstmt.setInt(3, itemId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException | NumberFormatException e) {
            System.err.println("Lỗi đồng bộ bid từ session: " + e.getMessage());
            return false;
        }
    }

    @Override
    public double findCurrentBidByItemId(int itemId) {
        String sql = """
                SELECT current_highest_bid FROM auctions WHERE item_id = ? AND status IN ('OPEN', 'RUNNING')
                ORDER BY CASE status WHEN 'RUNNING' THEN 0 WHEN 'OPEN' THEN 1 ELSE 2 END, auction_id DESC LIMIT 1
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, itemId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) return rs.getDouble("current_highest_bid");
            }
        } catch (SQLException e) {
            System.err.println("Lỗi đọc current_bid: " + e.getMessage());
        }
        return -1;
    }

    @Override
    public long findEndTime(int itemId) {
        String sql = """
                SELECT end_time
                FROM auctions
                WHERE item_id = ?
                  AND status IN ('OPEN', 'RUNNING')
                ORDER BY
                    CASE status
                        WHEN 'RUNNING' THEN 0
                        WHEN 'OPEN' THEN 1
                        ELSE 2
                    END,
                    auction_id DESC
                LIMIT 1
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, itemId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    java.sql.Timestamp ts = rs.getTimestamp("end_time");
                    if (ts != null) {
                        return ts.getTime();
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi đọc end_time: " + e.getMessage());
        }
        return -1;
    }

    @Override
    public int findItemIdByAuctionId(int auctionId) {
        String sql = "SELECT item_id FROM auctions WHERE auction_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, auctionId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("item_id");
                }
            }
            return -1;
        } catch (SQLException e) {
            return -1;
        }
    }

    @Override
    public String findAuctionIdByItemId(int itemId) {
        String sql = """
                SELECT auction_id
                FROM auctions
                WHERE item_id = ?
                  AND status IN ('OPEN', 'RUNNING')
                ORDER BY
                    CASE status
                        WHEN 'RUNNING' THEN 0
                        WHEN 'OPEN' THEN 1
                        ELSE 2
                    END,
                    auction_id DESC
                LIMIT 1
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, itemId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return String.valueOf(rs.getInt("auction_id"));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi tìm auction_id: " + e.getMessage());
        }
        return null;
    }

    @Override
    public boolean updateOpenAuctionByItemId(
            String itemId,
            double startingPrice,
            double stepPrice,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        String sql = """
                UPDATE auctions
                SET starting_price = ?,
                    step_price = ?,
                    current_highest_bid = ?,
                    start_time = ?,
                    end_time = ?
                WHERE item_id = ?
                  AND status IN ('OPEN', 'PENDING')
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setDouble(1, startingPrice);
            pstmt.setDouble(2, stepPrice);
            pstmt.setDouble(3, startingPrice);
            pstmt.setObject(4, startTime);
            pstmt.setObject(5, endTime);
            pstmt.setInt(6, Integer.parseInt(itemId));

            return pstmt.executeUpdate() > 0;
        } catch (SQLException | NumberFormatException e) {
            throw new RuntimeException("Lỗi khi cập nhật auction OPEN/PENDING theo item.", e);
        }
    }

    @Override
    public DashboardStatsDTO getDashboardStats() {
        String sql = "SELECT " +
                "  COUNT(*) AS total, " +
                "  SUM(CASE WHEN status = 'RUNNING' THEN 1 ELSE 0 END) AS active, " +
                "  SUM(CASE WHEN status = 'OPEN' THEN 1 ELSE 0 END) AS pending, " +
                "  SUM(CASE WHEN status = 'FINISHED' OR status = 'PAID' THEN 1 ELSE 0 END) AS completed, " +
                "  SUM(CASE WHEN status = 'FINISHED' OR status = 'PAID' THEN current_highest_bid ELSE 0 END) AS revenue " +
                "FROM auctions";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            if (rs.next()) {
                return new DashboardStatsDTO(
                        rs.getInt("total"),
                        rs.getInt("active"),
                        rs.getInt("pending"),
                        rs.getInt("completed"),
                        rs.getLong("revenue")
                );
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return new DashboardStatsDTO(0, 0, 0, 0, 0);
    }

    @Override
    public String findLeadingBidderId(int itemId) {
        String sql = "SELECT leading_bidder_id FROM auctions WHERE item_id = ? AND status IN ('OPEN', 'RUNNING') ORDER BY auction_id DESC LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, itemId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    int bidderId = rs.getInt("leading_bidder_id");
                    return rs.wasNull() ? null : String.valueOf(bidderId);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public long getBidderBalance(int bidderId) {
        String sql = "SELECT balance FROM users WHERE user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, bidderId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) return rs.getLong("balance");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    @Override
    public void startEligibleAuctions() {
        String sql = "UPDATE auctions SET status = 'RUNNING' WHERE status = 'OPEN' AND start_time <= NOW()";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void updateEndTime(String auctionId, java.sql.Timestamp newEndTime) {
        String sql = "UPDATE auctions SET end_time = ? WHERE auction_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setTimestamp(1, newEndTime);
            pstmt.setInt(2, Integer.parseInt(auctionId));
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    @Override
    public String getEndTimeByItemId(int itemId) {
        String sql = "SELECT end_time FROM auctions WHERE item_id = ? ORDER BY auction_id DESC LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, itemId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) return rs.getString("end_time");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public String getStartTimeByItemId(int itemId) {
        String sql = "SELECT start_time FROM auctions WHERE item_id = ? ORDER BY auction_id DESC LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    java.sql.Timestamp startTime = rs.getTimestamp("start_time");
                    if (startTime != null) {
                        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                        return startTime.toLocalDateTime().format(formatter);
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public boolean approvePendingAuction(String auctionId, String itemId) {
        ensureAuctionStatusSchema();
        String sql = """
                UPDATE auctions
                SET status = CASE WHEN start_time <= NOW() THEN 'RUNNING' ELSE 'OPEN' END
                WHERE status = 'PENDING'
                  AND ((? IS NOT NULL AND auction_id = ?) OR (? IS NOT NULL AND item_id = ?))
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            Integer aId = parseNullableInt(auctionId);
            Integer iId = parseNullableInt(itemId);
            if (aId == null && iId == null) return false;

            if (aId != null) {
                pstmt.setInt(1, aId);
                pstmt.setInt(2, aId);
            } else {
                pstmt.setNull(1, java.sql.Types.INTEGER);
                pstmt.setNull(2, java.sql.Types.INTEGER);
            }

            if (iId != null) {
                pstmt.setInt(3, iId);
                pstmt.setInt(4, iId);
            } else {
                pstmt.setNull(3, java.sql.Types.INTEGER);
                pstmt.setNull(4, java.sql.Types.INTEGER);
            }

            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi duyệt phiên đấu giá.", e);
        }
    }

    @Override
    public boolean rejectPendingAuction(String auctionId, String itemId) {
        ensureAuctionStatusSchema();
        String sql = """
                UPDATE auctions
                SET status = 'REJECTED'
                WHERE status = 'PENDING'
                  AND ((? IS NOT NULL AND auction_id = ?) OR (? IS NOT NULL AND item_id = ?))
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            Integer aId = parseNullableInt(auctionId);
            Integer iId = parseNullableInt(itemId);
            if (aId == null && iId == null) return false;

            if (aId != null) {
                pstmt.setInt(1, aId);
                pstmt.setInt(2, aId);
            } else {
                pstmt.setNull(1, java.sql.Types.INTEGER);
                pstmt.setNull(2, java.sql.Types.INTEGER);
            }

            if (iId != null) {
                pstmt.setInt(3, iId);
                pstmt.setInt(4, iId);
            } else {
                pstmt.setNull(3, java.sql.Types.INTEGER);
                pstmt.setNull(4, java.sql.Types.INTEGER);
            }

            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi khi từ chối phiên đấu giá.", e);
        }
    }

    private Integer parseNullableInt(String val) {
        if (val == null || val.isBlank() || "null".equalsIgnoreCase(val.trim())) {
            return null;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}