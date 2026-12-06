package com.auction.server.dao;

import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.BidHistoryPoint;
import com.auction.common.dto.DashboardStatsDTO;
import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.dto.UserBidHistoryDTO;
import com.auction.common.model.auctions.Auction;
import com.auction.common.model.auctions.AuctionStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AuctionDAOTest {

    static class InMemoryAuctionDAOContract implements AuctionDAO {
        private final Map<String, Auction> storage = new HashMap<>();
        private final Set<String> activeItems = new HashSet<>();
        private final Map<Integer, Double> itemBids = new HashMap<>();
        private final Map<Integer, String> itemLeaders = new HashMap<>();
        private final List<AuctionResultNotification> pendingResultNotifications = new ArrayList<>();
        private final List<PaymentNotification> pendingPaymentNotifications = new ArrayList<>();

        @Override
        public List<AuctionSummary> findAllAuctionSummaries() {
            return List.of();
        }

        @Override
        public List<AuctionSummary> getRecentSoldAuctions() {
            return List.of();
        }

        @Override
        public String createAuction(Auction auction, String sellerId) {
            return createAuction(auction, sellerId, 0.0);
        }

        @Override
        public String createAuction(Auction auction, String sellerId, double stepPrice) {
            String id = "auc-" + (storage.size() + 1);
            storage.put(id, auction);
            return id;
        }

        @Override
        public Optional<Auction> findById(String auctionId) {
            return Optional.ofNullable(storage.get(auctionId));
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
            return Map.of();
        }

        @Override
        public void updateStatus(String auctionId, AuctionStatus status) {
        }

        @Override
        public void updateCurrentBid(String auctionId, double currentHighestBid, String leadingBidderId, AuctionStatus status) {
        }

        @Override
        public void saveBidTransaction(String auctionId, String bidderId, double amount, LocalDateTime bidTime) {
        }

        @Override
        public List<BidHistoryPoint> findBidHistoryByAuctionId(String auctionId) {
            return List.of();
        }

        @Override
        public List<UserBidHistoryDTO> findUserBidHistory(String userId) {
            return List.of();
        }

        @Override
        public void markAsPaid(String auctionId) {
        }

        @Override
        public boolean existsByItemId(String itemId) {
            return activeItems.contains(itemId);
        }

        @Override
        public List<AuctionSummary> findOpenAuctionSummaries() {
            return List.of();
        }

        @Override
        public void finishExpiredAuctions() {
        }

        @Override
        public List<AuctionResultNotification> findFinishedAuctionNotificationsPendingOrder() {
            return new ArrayList<>(pendingResultNotifications);
        }

        @Override
        public void createOrdersForFinishedAuctions() {
        }

        @Override
        public List<PaymentNotification> payWaitingOrders() {
            return new ArrayList<>(pendingPaymentNotifications);
        }

        @Override
        public boolean syncBidFromSession(int itemId, double newBid, String leadingBidderId) {
            double current = itemBids.getOrDefault(itemId, 0.0);
            if (newBid <= current) {
                return false;
            }
            itemBids.put(itemId, newBid);
            itemLeaders.put(itemId, leadingBidderId);
            return true;
        }

        @Override
        public double findCurrentBidByItemId(int itemId) {
            return itemBids.getOrDefault(itemId, 0.0);
        }

        @Override
        public long findEndTime(int itemId) {
            return 0L;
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
        public boolean updateOpenAuctionByItemId(String itemId, double startingPrice, double stepPrice, LocalDateTime startTime, LocalDateTime endTime) {
            return activeItems.contains(itemId);
        }

        @Override
        public DashboardStatsDTO getDashboardStats() {
            return null;
        }

        @Override
        public String findLeadingBidderId(int itemId) {
            return itemLeaders.get(itemId);
        }

        @Override
        public long getBidderBalance(int bidderId) {
            return 0L;
        }

        @Override
        public void startEligibleAuctions() {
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

    @Nested
    class PaymentNotificationRecordTests {

        @Test
        @DisplayName("PaymentNotification lưu và truy xuất chính xác các trường dữ liệu")
        void paymentNotification_storesAllComponentsCorrectly() {
            AuctionDAO.PaymentNotification notification =
                    new AuctionDAO.PaymentNotification(12, 45, 7, 19, 2_500_000L);

            assertEquals(12, notification.orderId());
            assertEquals(45, notification.auctionId());
            assertEquals(7, notification.sellerId());
            assertEquals(19, notification.winnerId());
            assertEquals(2_500_000L, notification.finalPrice());
        }

        @Test
        @DisplayName("PaymentNotification hỗ trợ so sánh bằng, hashCode và chuỗi mô tả")
        void paymentNotification_supportsValueEqualityAndToString() {
            AuctionDAO.PaymentNotification first =
                    new AuctionDAO.PaymentNotification(1, 2, 3, 4, 500_000L);
            AuctionDAO.PaymentNotification duplicate =
                    new AuctionDAO.PaymentNotification(1, 2, 3, 4, 500_000L);
            AuctionDAO.PaymentNotification different =
                    new AuctionDAO.PaymentNotification(1, 2, 3, 4, 600_000L);

            assertEquals(first, duplicate);
            assertEquals(first.hashCode(), duplicate.hashCode());
            assertNotEquals(first, different);
            assertTrue(first.toString().contains("orderId=1"));
            assertTrue(first.toString().contains("finalPrice=500000"));
        }
    }

    @Nested
    class AuctionResultNotificationRecordTests {

        @Test
        @DisplayName("AuctionResultNotification lưu đầy đủ thông tin kết quả phiên đấu giá")
        void auctionResultNotification_storesAllComponentsCorrectly() {
            AuctionDAO.AuctionResultNotification result =
                    new AuctionDAO.AuctionResultNotification(
                            10, 202, "MacBook Pro M3", 5, 88, "hoangvudat", 32_000_000L
                    );

            assertEquals(10, result.auctionId());
            assertEquals(202, result.itemId());
            assertEquals("MacBook Pro M3", result.itemName());
            assertEquals(5, result.sellerId());
            assertEquals(88, result.winnerId());
            assertEquals("hoangvudat", result.winnerUsername());
            assertEquals(32_000_000L, result.finalPrice());
        }

        @Test
        @DisplayName("AuctionResultNotification xử lý trường hợp không có người thắng và so sánh giá trị")
        void auctionResultNotification_handlesNullWinnerAndEquality() {
            AuctionDAO.AuctionResultNotification noWinner1 =
                    new AuctionDAO.AuctionResultNotification(15, 303, "Bàn phím cơ", 9, 0, null, 0L);
            AuctionDAO.AuctionResultNotification noWinner2 =
                    new AuctionDAO.AuctionResultNotification(15, 303, "Bàn phím cơ", 9, 0, null, 0L);

            assertNull(noWinner1.winnerUsername());
            assertEquals(0, noWinner1.winnerId());
            assertEquals(noWinner1, noWinner2);
            assertEquals(noWinner1.hashCode(), noWinner2.hashCode());
            assertTrue(noWinner1.toString().contains("Bàn phím cơ"));
        }
    }

    @Nested
    class InterfaceContractTests {

        @Test
        @DisplayName("AuctionDAO là interface và khai báo đầy đủ 35 phương thức nghiệp vụ")
        void auctionDAO_isInterfaceWithExpectedMethodSignatures() throws NoSuchMethodException {
            assertTrue(AuctionDAO.class.isInterface());

            Method[] declaredMethods = AuctionDAO.class.getDeclaredMethods();
            assertEquals(35, declaredMethods.length);

            assertNotNull(AuctionDAO.class.getMethod("createAuction", Auction.class, String.class));
            assertNotNull(AuctionDAO.class.getMethod("createAuction", Auction.class, String.class, double.class));
            assertNotNull(AuctionDAO.class.getMethod("syncBidFromSession", int.class, double.class, String.class));
            assertNotNull(AuctionDAO.class.getMethod("updateEndTime", String.class, Timestamp.class));
        }

        @Test
        @DisplayName("Hợp đồng triển khai AuctionDAO xử lý đúng Optional, đồng bộ giá và danh sách thông báo")
        void auctionDAOContract_behavesConsistentlyAcrossCoreOperations() {
            InMemoryAuctionDAOContract dao = new InMemoryAuctionDAOContract();

            assertTrue(dao.findById("non-existent").isEmpty());
            assertFalse(dao.existsByItemId("item-100"));

            dao.activeItems.add("item-100");
            assertTrue(dao.existsByItemId("item-100"));

            assertTrue(dao.syncBidFromSession(100, 1_200_000.0, "user-1"));
            assertFalse(dao.syncBidFromSession(100, 1_000_000.0, "user-2"));
            assertEquals(1_200_000.0, dao.findCurrentBidByItemId(100), 0.001);
            assertEquals("user-1", dao.findLeadingBidderId(100));

            AuctionDAO.AuctionResultNotification resNotif =
                    new AuctionDAO.AuctionResultNotification(1, 100, "Tai nghe", 2, 3, "dat", 1_200_000L);
            AuctionDAO.PaymentNotification payNotif =
                    new AuctionDAO.PaymentNotification(50, 1, 2, 3, 1_200_000L);
            dao.pendingResultNotifications.add(resNotif);
            dao.pendingPaymentNotifications.add(payNotif);

            assertEquals(List.of(resNotif), dao.findFinishedAuctionNotificationsPendingOrder());
            assertEquals(List.of(payNotif), dao.payWaitingOrders());
        }
    }
}