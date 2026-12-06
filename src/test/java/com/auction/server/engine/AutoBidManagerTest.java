package com.auction.server.engine;

import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.BidHistoryPoint;
import com.auction.common.dto.DashboardStatsDTO;
import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.dto.UserBidHistoryDTO;
import com.auction.common.model.auctions.Auction;
import com.auction.common.model.auctions.AuctionStatus;
import com.auction.common.model.items.Item;
import com.auction.common.model.items.ItemFactory;
import com.auction.common.model.users.Bidder;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.AutoBidDAO;
import com.auction.server.dao.AutoBidDAO.AutoBidConfig;
import com.auction.server.dao.AutoBidDAO.AutoBidResult;
import com.auction.server.dao.UserDAO;
import com.auction.server.service.AuctionService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutoBidManagerTest {

    private static class InMemoryAutoBidDAO implements AutoBidDAO {
        final Map<String, AutoBidConfig> configs = new LinkedHashMap<>();
        final List<String> logs = new ArrayList<>();

        @Override
        public void saveAutoBid(int auctionId, int bidderId, double maxBid, double stepPrice) {
            configs.put(auctionId + ":" + bidderId, new AutoBidConfig(auctionId, bidderId, maxBid, stepPrice));
        }

        @Override
        public List<AutoBidConfig> findAllActive() {
            return new ArrayList<>(configs.values());
        }

        @Override
        public List<AutoBidConfig> findActiveByAuction(int auctionId) {
            List<AutoBidConfig> list = new ArrayList<>();
            for (AutoBidConfig cfg : configs.values()) {
                if (cfg.auctionId() == auctionId) list.add(cfg);
            }
            return list;
        }

        @Override
        public void deactivate(int auctionId, int bidderId) {
            configs.remove(auctionId + ":" + bidderId);
        }

        @Override
        public void deactivateAllByAuction(int auctionId) {
            configs.values().removeIf(c -> c.auctionId() == auctionId);
        }

        @Override
        public void logAutoBid(int auctionId, int bidderId, double bidAmount) {
            logs.add(auctionId + ":" + bidderId + ":" + bidAmount);
        }
    }

    private static class InMemoryUserDAO extends UserDAO {
        final Map<String, Bidder> bidders = new HashMap<>();
        final Map<String, Long> balances = new HashMap<>();

        @Override
        public boolean isAuctionSeller(String auctionId, String userId) {
            return false;
        }

        @Override
        public Bidder findBidderById(String bidderId) {
            return bidders.get(bidderId);
        }

        @Override
        public long getLatestBalance(String bidderId) {
            return balances.getOrDefault(bidderId, 0L);
        }

        @Override
        public boolean lockBidFunds(String bidderId, long newLockedAmount, long previousLockedAmount) {
            long additional = newLockedAmount - previousLockedAmount;
            long bal = balances.getOrDefault(bidderId, 0L);
            if (additional < 0 || bal < additional) return false;
            balances.put(bidderId, bal - additional);
            return true;
        }

        @Override
        public boolean releaseBidFunds(String bidderId, long amount) {
            balances.put(bidderId, balances.getOrDefault(bidderId, 0L) + amount);
            return true;
        }
    }

    private static class InMemoryAuctionDAO implements AuctionDAO {
        final int itemId = 100;
        final int auctionId = 1;
        Auction auction;
        final InMemoryUserDAO userDAO;

        InMemoryAuctionDAO(InMemoryUserDAO userDAO) {
            this.userDAO = userDAO;
        }

        @Override
        public Optional<Auction> findById(String id) {
            return String.valueOf(auctionId).equals(id) ? Optional.ofNullable(auction) : Optional.empty();
        }

        @Override
        public String findAuctionIdByItemId(int targetItemId) {
            return targetItemId == itemId ? String.valueOf(auctionId) : null;
        }

        @Override
        public int findItemIdByAuctionId(int targetAuctionId) {
            return targetAuctionId == auctionId ? itemId : -1;
        }

        @Override
        public double findCurrentBidByItemId(int targetItemId) {
            return auction != null ? auction.getCurrentHighestBid() : -1;
        }

        @Override
        public String findLeadingBidderId(int targetItemId) {
            return (auction != null && auction.getLeadingBidder() != null)
                    ? auction.getLeadingBidder().getId()
                    : null;
        }

        @Override
        public long findEndTime(int targetItemId) {
            if (auction == null) return -1;
            return auction.getEndTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        }

        @Override
        public long getBidderBalance(int bidderId) {
            return userDAO.getLatestBalance(String.valueOf(bidderId));
        }

        @Override public void startEligibleAuctions() {}
        @Override public void saveBidTransaction(String aId, String bId, double amount, LocalDateTime t) {}
        @Override public void updateCurrentBid(String aId, double bid, String leaderId, AuctionStatus st) {}
        @Override public List<AuctionSummary> findAllAuctionSummaries() { return List.of(); }
        @Override public List<AuctionSummary> getRecentSoldAuctions() { return List.of(); }
        @Override public String createAuction(Auction a, String s) { return "1"; }
        @Override public String createAuction(Auction a, String s, double step) { return "1"; }
        @Override public Optional<Auction> findOpenByItemId(String id) { return Optional.empty(); }
        @Override public Optional<Auction> findLatestByItemId(String id) { return Optional.ofNullable(auction); }
        @Override public Map<String, ProductAuctionInfo> findLatestAuctionInfoByItemIds(List<String> ids) { return Map.of(); }
        @Override public void updateStatus(String id, AuctionStatus st) {}
        @Override public List<BidHistoryPoint> findBidHistoryByAuctionId(String id) { return List.of(); }
        @Override public List<UserBidHistoryDTO> findUserBidHistory(String id) { return List.of(); }
        @Override public void markAsPaid(String id) {}
        @Override public boolean existsByItemId(String id) { return false; }
        @Override public List<AuctionSummary> findOpenAuctionSummaries() { return List.of(); }
        @Override public void finishExpiredAuctions() {}
        @Override public List<AuctionResultNotification> findFinishedAuctionNotificationsPendingOrder() { return List.of(); }
        @Override public void createOrdersForFinishedAuctions() {}
        @Override public List<PaymentNotification> payWaitingOrders() { return List.of(); }
        @Override public boolean syncBidFromSession(int id, double bid, String leader) { return false; }
        @Override public boolean updateOpenAuctionByItemId(String id, double s, double st, LocalDateTime a, LocalDateTime b) { return false; }
        @Override public DashboardStatsDTO getDashboardStats() { return null; }
        @Override public void updateEndTime(String id, Timestamp t) {}
        @Override public String getEndTimeByItemId(int id) { return null; }
        @Override public String getStartTimeByItemId(int id) { return null; }
        @Override public boolean approvePendingAuction(String a, String i) { return false; }
        @Override public boolean rejectPendingAuction(String a, String i) { return false; }
    }

    private InMemoryAutoBidDAO autoBidDAO;
    private InMemoryUserDAO userDAO;
    private InMemoryAuctionDAO auctionDAO;
    private AutoBidManager manager;

    @BeforeAll
    static void disableBackgroundSync() {
        AuctionService.disableBackgroundSync = true;
    }

    @BeforeEach
    void setUp() {
        autoBidDAO = new InMemoryAutoBidDAO();
        userDAO = new InMemoryUserDAO();
        auctionDAO = new InMemoryAuctionDAO(userDAO);

        Item item = ItemFactory.createNewItem("ELECTRONICS", "Camera", "Full frame");
        auctionDAO.auction = new Auction(
                item,
                100_000,
                10_000,
                LocalDateTime.now().minusMinutes(10),
                LocalDateTime.now().plusHours(1),
                AuctionStatus.RUNNING,
                100_000,
                null
        );

        userDAO.bidders.put("10", new Bidder("10", "alice", "p", 5_000_000L));
        userDAO.balances.put("10", 5_000_000L);
        userDAO.bidders.put("11", new Bidder("11", "bob", "p", 5_000_000L));
        userDAO.balances.put("11", 5_000_000L);

        AuctionService auctionService = new AuctionService(auctionDAO, userDAO);
        manager = new AutoBidManager(auctionService, auctionDAO, autoBidDAO);
    }

    @Test
    @DisplayName("registerAutoBid kiểm tra bước giá, ngưỡng tối thiểu và số dư cho bước đặt kế tiếp")
    void registerAutoBid_validatesStepMaxBidAndBalance() {
        assertFalse(manager.registerAutoBid(100, 10, 200_000, 5_000, 10_000));
        assertFalse(manager.registerAutoBid(100, 10, 105_000, 10_000, 10_000));

        userDAO.balances.put("12", 50_000L);
        userDAO.bidders.put("12", new Bidder("12", "low", "p", 50_000L));
        assertFalse(manager.registerAutoBid(100, 12, 200_000, 10_000, 10_000));

        assertTrue(manager.registerAutoBid(100, 10, 300_000, 20_000, 10_000));
        AutoBidConfig cfg = manager.getAutoBidConfig(100, 10);
        assertNotNull(cfg);
        assertEquals(300_000, cfg.maxBid(), 0.001);
        assertEquals(20_000, cfg.stepPrice(), 0.001);
    }

    @Test
    @DisplayName("processAutoBid với 1 người đặt tự động nâng giá đúng một bước")
    void processAutoBid_singleBidderAdvancesByStep() {
        assertTrue(manager.registerAutoBid(100, 10, 300_000, 25_000, 10_000));

        List<AutoBidResult> results = manager.processAutoBid(100, 100_000, 10_000, -1, "NONE");

        assertEquals(1, results.size());
        assertEquals(10, results.get(0).bidderId());
        assertEquals(125_000, results.get(0).bidAmount(), 0.001);
        assertEquals(125_000, auctionDAO.auction.getCurrentHighestBid(), 0.001);
    }

    @Test
    @DisplayName("processAutoBid khi 2 người cạnh tranh: người có trần cao hơn thắng ở mức tối ưu và người thua tự tắt")
    void processAutoBid_competingBiddersResolveOptimalWinnerAndDeactivateLoser() {
        List<String> deactivatedNotifications = new ArrayList<>();
        manager.setDeactivationListener((itemId, auctionId, bidderId, reason) ->
                deactivatedNotifications.add(bidderId + ":" + reason));

        assertTrue(manager.registerAutoBid(100, 10, 200_000, 10_000, 10_000));
        assertTrue(manager.registerAutoBid(100, 11, 350_000, 10_000, 10_000));

        List<AutoBidResult> results = manager.processAutoBid(100, 100_000, 10_000, -1, "NONE");

        assertFalse(results.isEmpty());
        AutoBidResult winning = results.get(results.size() - 1);
        assertEquals(11, winning.bidderId());
        assertEquals(210_000, winning.bidAmount(), 0.001);
        assertEquals("11", auctionDAO.auction.getLeadingBidder().getId());

        assertNull(manager.getAutoBidConfig(100, 10));
        assertNotNull(manager.getAutoBidConfig(100, 11));
        assertTrue(deactivatedNotifications.stream().anyMatch(s -> s.startsWith("10:")));
    }

    @Test
    @DisplayName("Hòa maxBid ưu tiên người đăng ký trước và cancelAutoBid hủy cấu hình")
    void processAutoBid_tieBreaksByRegistrationOrderAndCancelWorks() {
        assertTrue(manager.registerAutoBid(100, 10, 250_000, 10_000, 10_000));
        assertTrue(manager.registerAutoBid(100, 11, 250_000, 10_000, 10_000));

        List<AutoBidResult> results = manager.processAutoBid(100, 100_000, 10_000, -1, "NONE");
        AutoBidResult winner = results.get(results.size() - 1);

        assertEquals(10, winner.bidderId());
        assertEquals(250_000, winner.bidAmount(), 0.001);

        manager.cancelAutoBid(100, 10);
        assertNull(manager.getAutoBidConfig(100, 10));
    }
}

