package com.auction.server.dao;

import com.auction.server.AuctionItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AuctionItemDAOTest {

    static class InMemoryAuctionItemDAO implements AuctionItemDAO {
        private final Map<Integer, AuctionItem> items = new HashMap<>();
        private final Map<Integer, Double> stepPrices = new HashMap<>();
        private final Map<Integer, Timestamp> endTimes = new HashMap<>();

        void seedItem(AuctionItem item, double stepPrice, Timestamp endTime) {
            items.put(item.getID(), item);
            stepPrices.put(item.getID(), stepPrice);
            endTimes.put(item.getID(), endTime);
        }

        @Override
        public List<AuctionItem> getAllOpenItems() {
            return new ArrayList<>(items.values());
        }

        @Override
        public double getCurrentBid(int itemId) {
            AuctionItem item = items.get(itemId);
            return item != null ? item.getCurBid() : -1.0;
        }

        @Override
        public boolean updateBid(int itemId, double newBid) {
            AuctionItem existing = items.get(itemId);
            if (existing == null) {
                return false;
            }
            double minRequired = existing.getCurBid() + stepPrices.getOrDefault(itemId, 0.0);
            if (newBid < minRequired) {
                return false;
            }
            items.put(itemId, new AuctionItem(existing.getID(), existing.getName(), newBid));
            return true;
        }

        @Override
        public double getStepPriceByItemId(int itemId) {
            return stepPrices.getOrDefault(itemId, 0.0);
        }

        @Override
        public Timestamp getEndTimeByItemId(int itemId) {
            return endTimes.get(itemId);
        }
    }

    @Nested
    class InterfaceContractTests {

        @Test
        @DisplayName("AuctionItemDAO là interface và khai báo đúng 5 phương thức truy xuất vật phẩm đấu giá")
        void auctionItemDAO_isInterfaceWithExactFiveMethods() throws NoSuchMethodException {
            assertTrue(AuctionItemDAO.class.isInterface());

            Method[] methods = AuctionItemDAO.class.getDeclaredMethods();
            assertEquals(5, methods.length);

            Method getAllOpenItems = AuctionItemDAO.class.getMethod("getAllOpenItems");
            assertEquals(List.class, getAllOpenItems.getReturnType());

            Method getCurrentBid = AuctionItemDAO.class.getMethod("getCurrentBid", int.class);
            assertEquals(double.class, getCurrentBid.getReturnType());

            Method updateBid = AuctionItemDAO.class.getMethod("updateBid", int.class, double.class);
            assertEquals(boolean.class, updateBid.getReturnType());

            Method getStepPrice = AuctionItemDAO.class.getMethod("getStepPriceByItemId", int.class);
            assertEquals(double.class, getStepPrice.getReturnType());

            Method getEndTime = AuctionItemDAO.class.getMethod("getEndTimeByItemId", int.class);
            assertEquals(Timestamp.class, getEndTime.getReturnType());
        }
    }

    @Nested
    class BehavioralContractTests {

        private InMemoryAuctionItemDAO dao;
        private Timestamp futureEndTime;

        @BeforeEach
        void setUp() {
            dao = new InMemoryAuctionItemDAO();
            futureEndTime = Timestamp.from(Instant.now().plus(2, ChronoUnit.HOURS));
            dao.seedItem(new AuctionItem(1, "Bàn phím cơ Custom", 1_000_000.0), 50_000.0, futureEndTime);
            dao.seedItem(new AuctionItem(2, "Tai nghe Sony XM5", 4_500_000.0), 100_000.0, futureEndTime);
        }

        @Test
        @DisplayName("getAllOpenItems trả về đầy đủ danh sách các vật phẩm đang mở đấu giá")
        void getAllOpenItems_returnsAllSeededOpenItems() {
            List<AuctionItem> openItems = dao.getAllOpenItems();

            assertEquals(2, openItems.size());
            assertTrue(openItems.stream().anyMatch(i -> i.getID() == 1 && "Bàn phím cơ Custom".equals(i.getName())));
            assertTrue(openItems.stream().anyMatch(i -> i.getID() == 2 && "Tai nghe Sony XM5".equals(i.getName())));
        }

        @Test
        @DisplayName("getCurrentBid, getStepPriceByItemId và getEndTimeByItemId trả về đúng dữ liệu và xử lý ID không tồn tại")
        void queryMethods_returnExpectedValuesAndHandleMissingIds() {
            assertEquals(1_000_000.0, dao.getCurrentBid(1), 0.001);
            assertEquals(-1.0, dao.getCurrentBid(999), 0.001);

            assertEquals(50_000.0, dao.getStepPriceByItemId(1), 0.001);
            assertEquals(0.0, dao.getStepPriceByItemId(999), 0.001);

            assertEquals(futureEndTime, dao.getEndTimeByItemId(1));
            assertNull(dao.getEndTimeByItemId(999));
        }

        @Test
        @DisplayName("updateBid chỉ chấp nhận mức giá mới đạt tối thiểu giá hiện tại cộng bước giá")
        void updateBid_enforcesMinimumIncrementAndUpdatesCurrentBid() {
            assertFalse(dao.updateBid(999, 2_000_000.0));
            assertFalse(dao.updateBid(1, 1_049_999.0));
            assertEquals(1_000_000.0, dao.getCurrentBid(1), 0.001);

            assertTrue(dao.updateBid(1, 1_050_000.0));
            assertEquals(1_050_000.0, dao.getCurrentBid(1), 0.001);
        }
    }
}