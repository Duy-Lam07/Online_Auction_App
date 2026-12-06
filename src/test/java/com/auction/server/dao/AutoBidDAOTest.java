package com.auction.server.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AutoBidDAOTest {

    static class InMemoryAutoBidDAO implements AutoBidDAO {
        private final Map<String, AutoBidConfig> activeConfigs = new LinkedHashMap<>();
        private final List<String> auditLogs = new ArrayList<>();

        private String key(int auctionId, int bidderId) {
            return auctionId + ":" + bidderId;
        }

        @Override
        public void saveAutoBid(int auctionId, int bidderId, double maxBid, double stepPrice) {
            activeConfigs.put(key(auctionId, bidderId), new AutoBidConfig(auctionId, bidderId, maxBid, stepPrice));
        }

        @Override
        public List<AutoBidConfig> findAllActive() {
            return new ArrayList<>(activeConfigs.values());
        }

        @Override
        public List<AutoBidConfig> findActiveByAuction(int auctionId) {
            List<AutoBidConfig> result = new ArrayList<>();
            for (AutoBidConfig config : activeConfigs.values()) {
                if (config.auctionId() == auctionId) {
                    result.add(config);
                }
            }
            return result;
        }

        @Override
        public void deactivate(int auctionId, int bidderId) {
            activeConfigs.remove(key(auctionId, bidderId));
        }

        @Override
        public void deactivateAllByAuction(int auctionId) {
            activeConfigs.values().removeIf(config -> config.auctionId() == auctionId);
        }

        @Override
        public void logAutoBid(int auctionId, int bidderId, double bidAmount) {
            auditLogs.add(auctionId + ":" + bidderId + ":" + bidAmount);
        }
    }

    @Nested
    class AutoBidConfigRecordTests {

        @Test
        @DisplayName("AutoBidConfig lưu trữ và truy xuất chính xác thông tin cấu hình đặt giá tự động")
        void autoBidConfig_storesAllComponentsCorrectly() {
            AutoBidDAO.AutoBidConfig config =
                    new AutoBidDAO.AutoBidConfig(101, 25, 5_000_000.0, 100_000.0);

            assertEquals(101, config.auctionId());
            assertEquals(25, config.bidderId());
            assertEquals(5_000_000.0, config.maxBid(), 0.001);
            assertEquals(100_000.0, config.stepPrice(), 0.001);
        }

        @Test
        @DisplayName("AutoBidConfig hỗ trợ so sánh bằng theo giá trị, hashCode và toString")
        void autoBidConfig_supportsValueEqualityAndToString() {
            AutoBidDAO.AutoBidConfig first =
                    new AutoBidDAO.AutoBidConfig(101, 25, 5_000_000.0, 100_000.0);
            AutoBidDAO.AutoBidConfig duplicate =
                    new AutoBidDAO.AutoBidConfig(101, 25, 5_000_000.0, 100_000.0);
            AutoBidDAO.AutoBidConfig updatedMax =
                    new AutoBidDAO.AutoBidConfig(101, 25, 6_000_000.0, 100_000.0);

            assertEquals(first, duplicate);
            assertEquals(first.hashCode(), duplicate.hashCode());
            assertNotEquals(first, updatedMax);
            assertTrue(first.toString().contains("auctionId=101"));
            assertTrue(first.toString().contains("bidderId=25"));
        }
    }

    @Nested
    class AutoBidResultRecordTests {

        @Test
        @DisplayName("AutoBidResult lưu đầy đủ kết quả một lượt kích hoạt đặt giá tự động thành công")
        void autoBidResult_storesSuccessfulBidResultCorrectly() {
            AutoBidDAO.AutoBidResult result =
                    new AutoBidDAO.AutoBidResult(25, "hoangvudat", 1_600_000.0, true);

            assertEquals(25, result.bidderId());
            assertEquals("hoangvudat", result.bidderName());
            assertEquals(1_600_000.0, result.bidAmount(), 0.001);
            assertTrue(result.success());
        }

        @Test
        @DisplayName("AutoBidResult xử lý trạng thái thất bại, tên null và so sánh giá trị")
        void autoBidResult_handlesFailureStateAndValueEquality() {
            AutoBidDAO.AutoBidResult failed1 =
                    new AutoBidDAO.AutoBidResult(30, null, 0.0, false);
            AutoBidDAO.AutoBidResult failed2 =
                    new AutoBidDAO.AutoBidResult(30, null, 0.0, false);

            assertFalse(failed1.success());
            assertNull(failed1.bidderName());
            assertEquals(0.0, failed1.bidAmount(), 0.001);
            assertEquals(failed1, failed2);
            assertEquals(failed1.hashCode(), failed2.hashCode());
            assertTrue(failed1.toString().contains("success=false"));
        }
    }

    @Nested
    class InterfaceAndBehavioralContractTests {

        private InMemoryAutoBidDAO dao;

        @BeforeEach
        void setUp() {
            dao = new InMemoryAutoBidDAO();
        }

        @Test
        @DisplayName("AutoBidDAO là interface và khai báo đúng 6 phương thức quản lý cấu hình và log auto-bid")
        void autoBidDAO_isInterfaceWithExactSixMethods() throws NoSuchMethodException {
            assertTrue(AutoBidDAO.class.isInterface());

            Method[] declaredMethods = AutoBidDAO.class.getDeclaredMethods();
            assertEquals(6, declaredMethods.length);

            assertNotNull(AutoBidDAO.class.getMethod("saveAutoBid", int.class, int.class, double.class, double.class));
            assertNotNull(AutoBidDAO.class.getMethod("findAllActive"));
            assertNotNull(AutoBidDAO.class.getMethod("findActiveByAuction", int.class));
            assertNotNull(AutoBidDAO.class.getMethod("deactivate", int.class, int.class));
            assertNotNull(AutoBidDAO.class.getMethod("deactivateAllByAuction", int.class));
            assertNotNull(AutoBidDAO.class.getMethod("logAutoBid", int.class, int.class, double.class));
        }

        @Test
        @DisplayName("Hợp đồng AutoBidDAO lưu, cập nhật, lọc theo phiên, hủy kích hoạt và ghi log đúng quy tắc")
        void autoBidDAOContract_managesLifecycleAndAuditLogsCorrectly() {
            dao.saveAutoBid(1, 10, 2_000_000.0, 50_000.0);
            dao.saveAutoBid(1, 11, 2_500_000.0, 50_000.0);
            dao.saveAutoBid(2, 10, 3_000_000.0, 100_000.0);

            assertEquals(3, dao.findAllActive().size());
            assertEquals(2, dao.findActiveByAuction(1).size());
            assertEquals(1, dao.findActiveByAuction(2).size());

            dao.saveAutoBid(1, 10, 2_800_000.0, 50_000.0);
            assertEquals(2, dao.findActiveByAuction(1).size());
            assertTrue(dao.findActiveByAuction(1).stream()
                    .anyMatch(c -> c.bidderId() == 10 && c.maxBid() == 2_800_000.0));

            dao.logAutoBid(1, 10, 2_550_000.0);
            assertEquals(List.of("1:10:2550000.0"), dao.auditLogs);

            dao.deactivate(1, 11);
            assertEquals(1, dao.findActiveByAuction(1).size());
            assertEquals(10, dao.findActiveByAuction(1).get(0).bidderId());

            dao.deactivateAllByAuction(1);
            assertTrue(dao.findActiveByAuction(1).isEmpty());
            assertEquals(1, dao.findAllActive().size());
        }
    }
}