package com.auction.server.service;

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
import com.auction.server.dao.UserDAO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AuctionServiceTest {

    static class StubAuctionDAO implements AuctionDAO {
        final Map<String, Auction> auctions = new HashMap<>();
        final Set<String> existingItemIds = new HashSet<>();
        final List<String> savedBidLogs = new ArrayList<>();
        final Map<String, AuctionStatus> updatedStatuses = new HashMap<>();
        final Set<String> paidAuctionIds = new HashSet<>();

        int startEligibleCalls = 0;
        int finishExpiredCalls = 0;
        int createOrdersCalls = 0;
        int payWaitingOrdersCalls = 0;
        double lastRequestedStepPrice = -1;
        boolean throwOnSaveBid = false;
        boolean throwOnRecentSold = false;
        List<AuctionSummary> openSummaries = new ArrayList<>();
        List<AuctionSummary> allSummaries = new ArrayList<>();
        List<AuctionSummary> recentSoldSummaries = new ArrayList<>();
        DashboardStatsDTO dashboardStats;

        @Override
        public List<AuctionSummary> findAllAuctionSummaries() {
            return allSummaries;
        }

        @Override
        public List<AuctionSummary> getRecentSoldAuctions() {
            if (throwOnRecentSold) {
                throw new RuntimeException("DB error");
            }
            return recentSoldSummaries;
        }

        @Override
        public String createAuction(Auction auction, String sellerId) {
            return createAuction(auction, sellerId, 0);
        }

        @Override
        public String createAuction(Auction auction, String sellerId, double stepPrice) {
            lastRequestedStepPrice = stepPrice;
            String id = "auc-" + (auctions.size() + 1);
            auctions.put(id, auction);
            return id;
        }

        @Override
        public Optional<Auction> findById(String auctionId) {
            return Optional.ofNullable(auctions.get(auctionId));
        }

        @Override
        public Optional<Auction> findOpenByItemId(String itemId) {
            return Optional.empty();
        }

        @Override
        public Optional<Auction> findLatestByItemId(String itemId) {
            return Optional.empty();
        }

        @Override
        public Map<String, ProductAuctionInfo> findLatestAuctionInfoByItemIds(List<String> itemIds) {
            return new HashMap<>();
        }

        @Override
        public void updateStatus(String auctionId, AuctionStatus status) {
            updatedStatuses.put(auctionId, status);
        }

        @Override
        public void updateCurrentBid(String auctionId, double currentHighestBid,
                                     String leadingBidderId, AuctionStatus status) {
        }

        @Override
        public void saveBidTransaction(String auctionId, String bidderId, double amount, LocalDateTime bidTime) {
            if (throwOnSaveBid) {
                throw new RuntimeException("Lỗi ghi giao dịch vào DB");
            }
            savedBidLogs.add(auctionId + ":" + bidderId + ":" + amount);
        }

        @Override
        public List<BidHistoryPoint> findBidHistoryByAuctionId(String auctionId) {
            return new ArrayList<>();
        }

        @Override
        public List<UserBidHistoryDTO> findUserBidHistory(String userId) {
            return new ArrayList<>();
        }

        @Override
        public void markAsPaid(String auctionId) {
            paidAuctionIds.add(auctionId);
        }

        @Override
        public boolean existsByItemId(String itemId) {
            return existingItemIds.contains(itemId);
        }

        @Override
        public List<AuctionSummary> findOpenAuctionSummaries() {
            return openSummaries;
        }

        @Override
        public void finishExpiredAuctions() {
            finishExpiredCalls++;
        }

        @Override
        public List<AuctionResultNotification> findFinishedAuctionNotificationsPendingOrder() {
            return new ArrayList<>();
        }

        @Override
        public void createOrdersForFinishedAuctions() {
            createOrdersCalls++;
        }

        @Override
        public List<PaymentNotification> payWaitingOrders() {
            payWaitingOrdersCalls++;
            return new ArrayList<>();
        }

        @Override
        public boolean syncBidFromSession(int itemId, double newBid, String leadingBidderId) {
            return false;
        }

        @Override
        public double findCurrentBidByItemId(int itemId) {
            return 0;
        }

        @Override
        public long findEndTime(int itemId) {
            return 0;
        }

        @Override
        public String findAuctionIdByItemId(int itemId) {
            return null;
        }

        @Override
        public int findItemIdByAuctionId(int auctionId) {
            return 0;
        }

        @Override
        public boolean updateOpenAuctionByItemId(String itemId, double startingPrice, double stepPrice,
                                                 LocalDateTime startTime, LocalDateTime endTime) {
            return false;
        }

        @Override
        public DashboardStatsDTO getDashboardStats() {
            return dashboardStats;
        }

        @Override
        public String findLeadingBidderId(int itemId) {
            return null;
        }

        @Override
        public long getBidderBalance(int bidderId) {
            return 0;
        }

        @Override
        public void startEligibleAuctions() {
            startEligibleCalls++;
        }

        @Override
        public void updateEndTime(String auctionId, Timestamp newEndTime) {
        }

        @Override
        public String getEndTimeByItemId(int itemId) {
            return null;
        }

        @Override
        public String getStartTimeByItemId(int itemId) {
            return null;
        }

        @Override
        public boolean approvePendingAuction(String auctionId, String itemId) {
            return false;
        }

        @Override
        public boolean rejectPendingAuction(String auctionId, String itemId) {
            return false;
        }
    }

    static class StubUserDAO extends UserDAO {
        final Map<String, Bidder> bidders = new HashMap<>();
        final Map<String, Long> balances = new HashMap<>();
        final List<String> lockedCalls = new ArrayList<>();
        final List<String> releasedCalls = new ArrayList<>();
        boolean failLockFunds = false;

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
            return balances.getOrDefault(bidderId, -1L);
        }

        @Override
        public boolean lockBidFunds(String bidderId, long newLockedAmount, long previousLockedAmount) {
            if (failLockFunds) {
                return false;
            }
            lockedCalls.add(bidderId + ":" + newLockedAmount + ":" + previousLockedAmount);
            return true;
        }

        @Override
        public boolean releaseBidFunds(String bidderId, long amount) {
            releasedCalls.add(bidderId + ":" + amount);
            return true;
        }
    }

    private StubAuctionDAO auctionDAO;
    private StubUserDAO userDAO;
    private AuctionService auctionService;

    @BeforeAll
    static void disableScheduler() {
        AuctionService.disableBackgroundSync = true;
    }

    @BeforeEach
    void setUp() {
        AuctionService.disableBackgroundSync = true;
        auctionDAO = new StubAuctionDAO();
        userDAO = new StubUserDAO();
        auctionService = new AuctionService(auctionDAO, userDAO);
    }

    private AuctionStatus getInitialNonRunningStatus() {
        for (AuctionStatus status : AuctionStatus.values()) {
            if (status != AuctionStatus.RUNNING) {
                return status;
            }
        }
        return AuctionStatus.RUNNING;
    }

    private <T> T instantiate(Class<T> clazz) throws Exception {
        Constructor<?>[] constructors = clazz.getDeclaredConstructors();
        T instance = null;
        for (Constructor<?> ctor : constructors) {
            if (ctor.getParameterCount() == 0) {
                ctor.setAccessible(true);
                instance = clazz.cast(ctor.newInstance());
                break;
            }
        }
        if (instance == null) {
            Constructor<?> first = constructors[0];
            first.setAccessible(true);
            Class<?>[] paramTypes = first.getParameterTypes();
            Object[] args = buildConstructorArgs(paramTypes, false);
            try {
                instance = clazz.cast(first.newInstance(args));
            } catch (InvocationTargetException e) {
                Object[] emailArgs = buildConstructorArgs(paramTypes, true);
                instance = clazz.cast(first.newInstance(emailArgs));
            }
        }
        initializeEmptyCollections(instance);
        return instance;
    }

    private Object[] buildConstructorArgs(Class<?>[] paramTypes, boolean useEmailStrings) {
        Object[] args = new Object[paramTypes.length];
        for (int i = 0; i < paramTypes.length; i++) {
            Class<?> type = paramTypes[i];
            if (type == int.class || type == Integer.class) args[i] = 1;
            else if (type == long.class || type == Long.class) args[i] = 0L;
            else if (type == double.class || type == Double.class) args[i] = 0.0;
            else if (type == float.class || type == Float.class) args[i] = 0.0f;
            else if (type == boolean.class || type == Boolean.class) args[i] = true;
            else if (type == String.class) {
                args[i] = useEmailStrings ? ("user" + i + "@test.com") : ("val-" + i);
            }
        }
        return args;
    }

    private void initializeEmptyCollections(Object target) throws IllegalAccessException {
        Class<?> current = target.getClass();
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                field.setAccessible(true);
                if (field.get(target) == null) {
                    if (List.class.isAssignableFrom(field.getType())) {
                        field.set(target, new ArrayList<>());
                    } else if (Set.class.isAssignableFrom(field.getType())) {
                        field.set(target, new HashSet<>());
                    }
                }
            }
            current = current.getSuperclass();
        }
    }

    private void setFieldIfExists(Object target, String fieldName, Object value) {
        Class<?> current = target.getClass();
        while (current != null) {
            try {
                Field field = current.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private Item buildItem(String id) {
        Item item = ItemFactory.createNewItem("ELECTRONICS", "Item " + id, "Description");
        setFieldIfExists(item, "id", id);
        return item;
    }

    private Bidder buildBidder(String id, String username) throws Exception {
        Bidder bidder = instantiate(Bidder.class);
        setFieldIfExists(bidder, "id", id);
        setFieldIfExists(bidder, "username", username);
        return bidder;
    }

    private Auction buildAuction(String id, Item item, AuctionStatus status,
                                 double currentBid, double stepPrice,
                                 LocalDateTime endTime, Bidder leadingBidder) {
        LocalDateTime startTime = LocalDateTime.now().minusMinutes(10);
        LocalDateTime safeEndTime = endTime.isAfter(startTime) ? endTime : startTime.plusMinutes(5);
        Auction auction = new Auction(item, currentBid, stepPrice, startTime, safeEndTime,
                status, currentBid, leadingBidder);
        setFieldIfExists(auction, "id", id);
        setFieldIfExists(auction, "sellerId", "seller-owner");
        setFieldIfExists(auction, "endTime", endTime);
        return auction;
    }

    @Nested
    class CreateAuctionTests {

        @Test
        @DisplayName("createAuction kiểm tra tham số đầu vào và chống tạo trùng item")
        void createAuction_validatesInputsAndDuplicateItem() {
            Item item = buildItem("item-1");
            Auction auction = buildAuction("auc-1", item, getInitialNonRunningStatus(), 100_000, 10_000,
                    LocalDateTime.now().plusHours(1), null);

            assertThrows(IllegalArgumentException.class,
                    () -> auctionService.createAuction(null, "seller-1", 10_000));
            assertThrows(IllegalArgumentException.class,
                    () -> auctionService.createAuction(auction, "", 10_000));
            assertThrows(IllegalArgumentException.class,
                    () -> auctionService.createAuction(auction, null, 10_000));
            assertThrows(IllegalArgumentException.class,
                    () -> auctionService.createAuction(auction, "seller-1", -5_000));

            auctionDAO.existingItemIds.add("item-1");
            assertThrows(IllegalStateException.class,
                    () -> auctionService.createAuction(auction, "seller-1", 10_000));
        }

        @Test
        @DisplayName("createAuction tạo phiên thành công với bước giá mặc định và tùy chỉnh")
        void createAuction_succeedsWithDefaultAndCustomStepPrice() {
            Item item1 = buildItem("item-10");
            Auction a1 = buildAuction("a1", item1, getInitialNonRunningStatus(), 200_000, 0,
                    LocalDateTime.now().plusHours(2), null);

            String id1 = auctionService.createAuction(a1, "seller-1");
            assertEquals("auc-1", id1);
            assertEquals(0.0, auctionDAO.lastRequestedStepPrice, 0.001);

            Item item2 = buildItem("item-20");
            Auction a2 = buildAuction("a2", item2, getInitialNonRunningStatus(), 200_000, 25_000,
                    LocalDateTime.now().plusHours(2), null);

            String id2 = auctionService.createAuction(a2, "seller-1", 25_000);
            assertEquals("auc-2", id2);
            assertEquals(25_000.0, auctionDAO.lastRequestedStepPrice, 0.001);
        }
    }

    @Nested
    class PlaceBidTests {

        @Test
        @DisplayName("placeBid từ chối khi phiên chưa chạy, đã hết giờ hoặc không tồn tại")
        void placeBid_rejectsInvalidOrInactiveAuction() {
            assertThrows(IllegalArgumentException.class,
                    () -> auctionService.placeBid("", "b-1", 500_000));
            assertThrows(IllegalArgumentException.class,
                    () -> auctionService.placeBid("unknown", "b-1", 500_000));

            Auction notRunningAuction = buildAuction("auc-pending", buildItem("i-1"),
                    getInitialNonRunningStatus(), 100_000, 10_000, LocalDateTime.now().plusHours(1), null);
            auctionDAO.auctions.put("auc-pending", notRunningAuction);

            assertThrows(IllegalStateException.class,
                    () -> auctionService.placeBid("auc-pending", "b-1", 200_000));

            Auction expiredAuction = buildAuction("auc-expired", buildItem("i-2"),
                    AuctionStatus.RUNNING, 100_000, 10_000, LocalDateTime.now().minusMinutes(1), null);
            auctionDAO.auctions.put("auc-expired", expiredAuction);

            assertThrows(IllegalStateException.class,
                    () -> auctionService.placeBid("auc-expired", "b-1", 200_000));
        }

        @Test
        @DisplayName("placeBid kiểm tra số dư tài khoản và race condition khi khóa tiền")
        void placeBid_validatesBalanceAndLockFailure() throws Exception {
            Auction running = buildAuction("auc-1", buildItem("i-1"),
                    AuctionStatus.RUNNING, 100_000, 10_000, LocalDateTime.now().plusHours(1), null);
            auctionDAO.auctions.put("auc-1", running);
            userDAO.bidders.put("b-1", buildBidder("b-1", "dat"));

            assertThrows(IllegalArgumentException.class,
                    () -> auctionService.placeBid("auc-1", "b-1", 200_000));

            userDAO.balances.put("b-1", 150_000L);
            IllegalArgumentException lowBalEx = assertThrows(IllegalArgumentException.class,
                    () -> auctionService.placeBid("auc-1", "b-1", 200_000));
            assertEquals("Số dư không đủ để đặt giá.", lowBalEx.getMessage());

            userDAO.balances.put("b-1", 500_000L);
            userDAO.failLockFunds = true;
            assertThrows(IllegalArgumentException.class,
                    () -> auctionService.placeBid("auc-1", "b-1", 200_000));
        }

        @Test
        @DisplayName("placeBid hoàn trả tiền đã khóa nếu ghi giao dịch DB gặp lỗi")
        void placeBid_releasesLockedFundsWhenDatabaseWriteFails() throws Exception {
            Auction running = buildAuction("auc-1", buildItem("i-1"),
                    AuctionStatus.RUNNING, 100_000, 10_000, LocalDateTime.now().plusHours(1), null);
            auctionDAO.auctions.put("auc-1", running);
            userDAO.bidders.put("b-1", buildBidder("b-1", "dat"));
            userDAO.balances.put("b-1", 1_000_000L);
            auctionDAO.throwOnSaveBid = true;

            assertThrows(RuntimeException.class,
                    () -> auctionService.placeBid("auc-1", "b-1", 250_000));

            assertEquals(List.of("b-1:250000:0"), userDAO.lockedCalls);
            assertEquals(List.of("b-1:250000"), userDAO.releasedCalls);
        }

        @Test
        @DisplayName("placeBid đặt giá thành công và giải phóng tiền cho người dẫn đầu cũ")
        void placeBid_succeedsAndReleasesPreviousLeaderFunds() throws Exception {
            Bidder oldLeader = buildBidder("b-old", "alice");
            Bidder newBidder = buildBidder("b-new", "bob");
            Auction running = buildAuction("auc-1", buildItem("i-1"),
                    AuctionStatus.RUNNING, 200_000, 20_000, LocalDateTime.now().plusHours(1), oldLeader);
            auctionDAO.auctions.put("auc-1", running);
            userDAO.bidders.put("b-new", newBidder);
            userDAO.balances.put("b-new", 1_000_000L);

            AuctionService.BidResult result = auctionService.placeBid("auc-1", "b-new", 300_000);

            assertEquals("auc-1", result.getAuctionId());
            assertEquals(300_000.0, result.getCurrentHighestBid(), 0.001);
            assertEquals("b-new", result.getLeadingBidderId());
            assertEquals("bob", result.getLeadingBidderUsername());
            assertEquals(AuctionStatus.RUNNING, result.getStatus());
            assertNotNull(result.getBidTime());

            assertEquals(List.of("b-new:300000:0"), userDAO.lockedCalls);
            assertEquals(List.of("b-old:200000"), userDAO.releasedCalls);
            assertEquals(1, auctionDAO.savedBidLogs.size());
        }

        @Test
        @DisplayName("placeBid chỉ khóa phần chênh lệch khi người dẫn đầu tự nâng giá")
        void placeBid_locksOnlyDifferenceWhenLeaderIncreasesOwnBid() throws Exception {
            Bidder leader = buildBidder("b-1", "dat");
            Auction running = buildAuction("auc-1", buildItem("i-1"),
                    AuctionStatus.RUNNING, 200_000, 20_000, LocalDateTime.now().plusHours(1), leader);
            auctionDAO.auctions.put("auc-1", running);
            userDAO.bidders.put("b-1", leader);
            userDAO.balances.put("b-1", 500_000L);

            auctionService.placeBid("auc-1", "b-1", 350_000);

            assertEquals(List.of("b-1:350000:200000"), userDAO.lockedCalls);
            assertTrue(userDAO.releasedCalls.isEmpty());
        }
    }

    @Nested
    class LifecycleAndQueryTests {

        @Test
        @DisplayName("startAuction, closeAuction, cancelAuction và markAsPaid cập nhật đúng trạng thái")
        void lifecycleMethods_updateStatusAndHandleOrdersOrRefunds() throws Exception {
            Bidder leader = buildBidder("b-1", "dat");
            Auction pending = buildAuction("auc-start", buildItem("i-1"),
                    getInitialNonRunningStatus(), 100_000, 10_000, LocalDateTime.now().plusHours(1), null);
            Auction runningClose = buildAuction("auc-close", buildItem("i-2"),
                    AuctionStatus.RUNNING, 500_000, 10_000, LocalDateTime.now().plusHours(1), leader);
            Auction runningCancel = buildAuction("auc-cancel", buildItem("i-3"),
                    AuctionStatus.RUNNING, 400_000, 10_000, LocalDateTime.now().plusHours(1), leader);
            Auction finishedUnpaid = buildAuction("auc-paid", buildItem("i-4"),
                    AuctionStatus.RUNNING, 500_000, 10_000, LocalDateTime.now().minusMinutes(5), leader);
            finishedUnpaid.closeAuction(LocalDateTime.now(), true);

            auctionDAO.auctions.put("auc-start", pending);
            auctionDAO.auctions.put("auc-close", runningClose);
            auctionDAO.auctions.put("auc-cancel", runningCancel);
            auctionDAO.auctions.put("auc-paid", finishedUnpaid);

            auctionService.startAuction("auc-start");
            assertEquals(AuctionStatus.RUNNING, auctionDAO.updatedStatuses.get("auc-start"));

            auctionService.closeAuction("auc-close");
            assertNotEquals(AuctionStatus.RUNNING, runningClose.getStatus());
            assertEquals(runningClose.getStatus(), auctionDAO.updatedStatuses.get("auc-close"));
            assertEquals(1, auctionDAO.createOrdersCalls);
            assertEquals(1, auctionDAO.payWaitingOrdersCalls);

            auctionService.cancelAuction("auc-cancel");
            assertNotEquals(AuctionStatus.RUNNING, runningCancel.getStatus());
            assertEquals(runningCancel.getStatus(), auctionDAO.updatedStatuses.get("auc-cancel"));
            assertEquals(List.of("b-1:400000"), userDAO.releasedCalls);

            auctionService.markAsPaid("auc-paid");
            assertTrue(auctionDAO.paidAuctionIds.contains("auc-paid"));
        }

        @Test
        @DisplayName("Các hàm truy vấn đồng bộ trạng thái và xử lý ngoại lệ an toàn ở getRecentSoldAuctions")
        void queryMethods_syncStatusesAndHandleErrorsGracefully() {
            Auction a = buildAuction("auc-99", buildItem("i-99"),
                    AuctionStatus.RUNNING, 100_000, 10_000, LocalDateTime.now().plusHours(1), null);
            auctionDAO.auctions.put("auc-99", a);

            assertSame(a, auctionService.getAuctionById("auc-99"));
            assertSame(a, auctionService.getFreshAuction("auc-99"));
            assertThrows(IllegalArgumentException.class, () -> auctionService.getFreshAuction("missing"));

            auctionService.getOpenAuctionSummaries();
            auctionService.getAllAuctionSummaries();
            auctionService.getDashboardStats();
            assertEquals(4, auctionDAO.startEligibleCalls);
            assertEquals(4, auctionDAO.finishExpiredCalls);

            auctionDAO.throwOnRecentSold = true;
            assertTrue(auctionService.getRecentSoldAuctions().isEmpty());
        }
    }
}