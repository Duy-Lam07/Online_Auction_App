package com.auction.server.runtime;

import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.BidHistoryPoint;
import com.auction.common.dto.DashboardStatsDTO;
import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.dto.UserBidHistoryDTO;
import com.auction.common.model.auctions.Auction;
import com.auction.common.model.auctions.AuctionStatus;
import com.auction.common.model.items.ItemFactory;
import com.auction.common.model.users.Bidder;
import com.auction.server.AuctionItem;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.AuctionItemDAO;
import com.auction.server.dao.AutoBidDAO;
import com.auction.server.dao.UserDAO;
import com.auction.server.engine.AuctionSession;
import com.auction.server.engine.AutoBidManager;
import com.auction.server.engine.ClientHandler;
import com.auction.server.service.AuctionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AuctionCommandHandlerTest {

    private static class FakeSocket extends Socket {
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        @Override
        public OutputStream getOutputStream() {
            return buffer;
        }

        List<String> lines() {
            String raw = buffer.toString(StandardCharsets.UTF_8).trim();
            if (raw.isEmpty()) return List.of();
            return Arrays.asList(raw.split("\\R"));
        }
    }

    private static class StubUserDAO extends UserDAO {
        final Map<String, String> idsByUsername = new HashMap<>();
        final Map<String, Bidder> bidders = new HashMap<>();
        final Map<String, Long> balances = new HashMap<>();

        @Override public String findUserIdByUsername(String username) { return idsByUsername.get(username); }
        @Override public Bidder findBidderById(String userId) { return bidders.get(userId); }
        @Override public long getLatestBalance(String userId) { return balances.getOrDefault(userId, -1L); }
        @Override public WalletBalance getWalletBalance(String userId) {
            return new WalletBalance(balances.getOrDefault(userId, 0L), 0L);
        }
        @Override public boolean isAuctionSeller(String auctionId, String userId) { return false; }
        @Override public boolean lockBidFunds(String bidderId, long newLocked, long prevLocked) {
            long diff = newLocked - prevLocked;
            long bal = balances.getOrDefault(bidderId, 0L);
            if (diff < 0 || bal < diff) return false;
            balances.put(bidderId, bal - diff);
            return true;
        }
        @Override public boolean releaseBidFunds(String bidderId, long amount) {
            balances.put(bidderId, balances.getOrDefault(bidderId, 0L) + amount);
            return true;
        }
    }

    private static class StubAuctionDAO implements AuctionDAO {
        Auction auction;
        final StubUserDAO userDAO;

        StubAuctionDAO(StubUserDAO userDAO) { this.userDAO = userDAO; }

        @Override public Optional<Auction> findById(String id) { return Optional.ofNullable(auction); }
        @Override public Optional<Auction> findLatestByItemId(String itemId) { return Optional.ofNullable(auction); }
        @Override public String findAuctionIdByItemId(int itemId) { return "1"; }
        @Override public int findItemIdByAuctionId(int auctionId) { return 100; }
        @Override public double findCurrentBidByItemId(int itemId) { return auction.getCurrentHighestBid(); }
        @Override public String findLeadingBidderId(int itemId) {
            return auction.getLeadingBidder() != null ? auction.getLeadingBidder().getId() : null;
        }
        @Override public long findEndTime(int itemId) {
            return auction.getEndTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        }
        @Override public String getStartTimeByItemId(int itemId) {
            return auction.getStartTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        @Override public long getBidderBalance(int bidderId) { return userDAO.getLatestBalance(String.valueOf(bidderId)); }
        @Override public void startEligibleAuctions() {}
        @Override public void saveBidTransaction(String a, String b, double amt, LocalDateTime t) {}
        @Override public void updateCurrentBid(String a, double b, String l, AuctionStatus s) {}
        @Override public List<AuctionSummary> findAllAuctionSummaries() { return List.of(); }
        @Override public List<AuctionSummary> getRecentSoldAuctions() { return List.of(); }
        @Override public String createAuction(Auction a, String s) { return "1"; }
        @Override public String createAuction(Auction a, String s, double step) { return "1"; }
        @Override public Optional<Auction> findOpenByItemId(String id) { return Optional.empty(); }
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
        @Override public boolean approvePendingAuction(String a, String i) { return false; }
        @Override public boolean rejectPendingAuction(String a, String i) { return false; }
    }

    private static class StubAuctionItemDAO implements AuctionItemDAO {
        @Override public List<AuctionItem> getAllOpenItems() { return List.of(); }
        @Override public double getCurrentBid(int itemId) { return 100_000; }
        @Override public boolean updateBid(int itemId, double newBid) { return true; }
        @Override public double getStepPriceByItemId(int itemId) { return 10_000; }
        @Override public Timestamp getEndTimeByItemId(int itemId) { return null; }
    }

    private static class StubAutoBidDAO implements AutoBidDAO {
        final Map<String, AutoBidConfig> configs = new HashMap<>();
        @Override public void saveAutoBid(int a, int b, double max, double step) {
            configs.put(a + ":" + b, new AutoBidConfig(a, b, max, step));
        }
        @Override public List<AutoBidConfig> findAllActive() { return new ArrayList<>(configs.values()); }
        @Override public List<AutoBidConfig> findActiveByAuction(int a) { return new ArrayList<>(configs.values()); }
        @Override public void deactivate(int a, int b) { configs.remove(a + ":" + b); }
        @Override public void deactivateAllByAuction(int a) { configs.clear(); }
        @Override public void logAutoBid(int a, int b, double amt) {}
    }

    private FakeSocket socket;
    private ClientHandler handler;
    private AuctionCommandHandler commandHandler;
    private AtomicReference<AuctionSession> joinedSessionRef;

    @BeforeAll
    static void disableSync() {
        AuctionService.disableBackgroundSync = true;
    }

    @BeforeEach
    void setUp() throws Exception {
        socket = new FakeSocket();
        handler = new ClientHandler(socket, -1);
        joinedSessionRef = new AtomicReference<>();

        StubUserDAO userDAO = new StubUserDAO();
        userDAO.idsByUsername.put("alice", "10");
        userDAO.bidders.put("10", new Bidder("10", "alice", "p", 1_000_000L));
        userDAO.balances.put("10", 1_000_000L);

        StubAuctionDAO auctionDAO = new StubAuctionDAO(userDAO);
        auctionDAO.auction = new Auction(
                ItemFactory.createNewItem("ART", "Tranh", "Mô tả"),
                100_000,
                10_000,
                LocalDateTime.now().minusMinutes(5),
                LocalDateTime.now().plusHours(1),
                AuctionStatus.RUNNING,
                100_000,
                null
        );

        AuctionService auctionService = new AuctionService(auctionDAO, userDAO);
        var ctor = AutoBidManager.class.getDeclaredConstructor(AuctionService.class, AuctionDAO.class, AutoBidDAO.class);
        ctor.setAccessible(true);
        AutoBidManager autoBidManager = ctor.newInstance(auctionService, auctionDAO, new StubAutoBidDAO());

        AuctionSessionRegistry registry = new AuctionSessionRegistry(auctionDAO, new StubAuctionItemDAO());
        ServerNotifier notifier = new ServerNotifier(userDAO);

        commandHandler = new AuctionCommandHandler(
                userDAO,
                auctionDAO,
                new StubAuctionItemDAO(),
                auctionService,
                autoBidManager,
                registry,
                notifier
        );
    }

    @AfterEach
    void tearDown() {
        handler.close();
    }

    @Test
    @DisplayName("Từ chối lệnh rỗng, thiếu dữ liệu và lệnh không hỗ trợ")
    void handle_rejectsInvalidOrUnsupportedCommands() {
        commandHandler.handle("   ", handler, joinedSessionRef);
        commandHandler.handle("BID:100", handler, joinedSessionRef);
        commandHandler.handle("UNKNOWN_CMD:1", handler, joinedSessionRef);

        handler.close();
        List<String> lines = socket.lines();
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).startsWith("ERROR:"));
        assertTrue(lines.get(1).startsWith("ERROR:"));
        assertTrue(lines.get(2).startsWith("ERROR:"));
    }

    @Test
    @DisplayName("JOIN -> BID -> AUTOBID -> CANCEL_AUTOBID -> LEAVE hoạt động đúng giao thức")
    void handle_executesJoinBidAutoBidCancelAndLeave() {
        commandHandler.handle("JOIN:100", handler, joinedSessionRef);
        assertNotNull(joinedSessionRef.get());

        commandHandler.handle("BID:100:120000:alice", handler, joinedSessionRef);
        commandHandler.handle("AUTOBID:100:250000:10000:alice", handler, joinedSessionRef);
        commandHandler.handle("CANCEL_AUTOBID:100:alice", handler, joinedSessionRef);
        commandHandler.leave(handler, joinedSessionRef);
        assertNull(joinedSessionRef.get());

        handler.close();
        List<String> lines = socket.lines();
        assertTrue(lines.stream().anyMatch(l -> l.startsWith("SYNC_TIME:100:")));
        assertTrue(lines.stream().anyMatch(l -> l.equals("BID_OK:120000.0:alice")));
        assertTrue(lines.stream().anyMatch(l -> l.startsWith("AUTOBID_OK:250000.0:10000.0")));
        assertTrue(lines.stream().anyMatch(l -> l.equals("AUTOBID_CANCELLED:100")));
    }
}

