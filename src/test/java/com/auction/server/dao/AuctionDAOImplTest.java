package com.auction.server.dao;

import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.moder.auctions.Auction;
import com.auction.common.moder.auctions.AuctionStatus;
import com.auction.common.moder.items.Item;
import com.auction.common.moder.items.ItemFactory;
import com.auction.server.database.DatabaseConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AuctionDAOImplTest {

    private AuctionDAOImpl auctionDAOImpl;

    @BeforeEach
    void setUp() {
        auctionDAOImpl = new AuctionDAOImpl();
    }

    private Object getPrivateField(Object target, String fieldName) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(target);
    }

    private Auction instantiateAuction() {
        Item dummyItem = ItemFactory.createNewItem("ELECTRONICS", "Test Item", "Test Description");
        LocalDateTime now = LocalDateTime.now();
        return new Auction(dummyItem, 100_000, 10_000, now.minusMinutes(5), now.plusHours(1));
    }

    private boolean isDatabaseSchemaReady() {
        try (Connection conn = DatabaseConnection.getConnection();
             ResultSet rs = conn.getMetaData().getTables(null, null, "auctions", null)) {
            return rs.next();
        } catch (Exception e) {
            return false;
        }
    }

    @Nested
    class ConstructorAndDependencyTests {

        @Test
        @DisplayName("AuctionDAOImpl triển khai đúng interface AuctionDAO")
        void class_implementsAuctionDAOInterface() {
            assertInstanceOf(AuctionDAO.class, auctionDAOImpl);
        }

        @Test
        @DisplayName("Constructor mặc định tự khởi tạo ItemDAO và UserDAO nội bộ")
        void defaultConstructor_initializesInternalDaos() throws Exception {
            AuctionDAOImpl dao = new AuctionDAOImpl();

            Object itemDaoField = getPrivateField(dao, "itemDAO");
            Object userDaoField = getPrivateField(dao, "userDAO");

            assertNotNull(itemDaoField);
            assertNotNull(userDaoField);
            assertInstanceOf(ItemDAO.class, itemDaoField);
            assertInstanceOf(UserDAO.class, userDaoField);
        }

        @Test
        @DisplayName("Constructor có tham số tiêm đúng thể hiện ItemDAO và UserDAO được truyền vào")
        void parameterizedConstructor_injectsProvidedDaos() throws Exception {
            ItemDAO customItemDAO = new ItemDAO();
            UserDAO customUserDAO = new UserDAO();

            AuctionDAOImpl dao = new AuctionDAOImpl(customItemDAO, customUserDAO);

            assertSame(customItemDAO, getPrivateField(dao, "itemDAO"));
            assertSame(customUserDAO, getPrivateField(dao, "userDAO"));
        }
    }

    @Nested
    class InputGuardAndShortCircuitTests {

        @Test
        @DisplayName("findLatestAuctionInfoByItemIds trả về Map rỗng ngay lập tức khi danh sách null")
        void findLatestAuctionInfoByItemIds_returnsEmptyMapWhenNull() {
            Map<String, ProductAuctionInfo> result = auctionDAOImpl.findLatestAuctionInfoByItemIds(null);

            assertNotNull(result);
            assertTrue(result.isEmpty());
            assertThrows(UnsupportedOperationException.class, () -> result.put("1", null));
        }

        @Test
        @DisplayName("findLatestAuctionInfoByItemIds trả về Map rỗng ngay lập tức khi danh sách trống")
        void findLatestAuctionInfoByItemIds_returnsEmptyMapWhenEmpty() {
            Map<String, ProductAuctionInfo> result =
                    auctionDAOImpl.findLatestAuctionInfoByItemIds(Collections.emptyList());

            assertNotNull(result);
            assertTrue(result.isEmpty());
            assertThrows(UnsupportedOperationException.class, () -> result.put("1", null));
        }
    }

    @Nested
    class DatabaseFailurePropagationTests {

        @Test
        @DisplayName("Các thao tác DAO hoạt động đúng khi có bảng DB và ném RuntimeException khi lỗi DB")
        void dataAccessOperations_throwRuntimeExceptionWhenDatabaseUnavailable() {
            Auction dummyAuction = instantiateAuction();
            LocalDateTime now = LocalDateTime.now();

            if (!isDatabaseSchemaReady()) {
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.findAllAuctionSummaries());
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.findOpenAuctionSummaries());
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.createAuction(dummyAuction, "1"));
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.createAuction(dummyAuction, "1", 10_000));
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.findById("1"));
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.findOpenByItemId("1"));
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.findLatestByItemId("1"));
                assertThrows(RuntimeException.class,
                        () -> auctionDAOImpl.findLatestAuctionInfoByItemIds(List.of("1", "2")));
                assertThrows(RuntimeException.class,
                        () -> auctionDAOImpl.updateStatus("1", AuctionStatus.RUNNING));
                assertThrows(RuntimeException.class,
                        () -> auctionDAOImpl.updateCurrentBid("1", 500_000, "2", AuctionStatus.RUNNING));
                assertThrows(RuntimeException.class,
                        () -> auctionDAOImpl.saveBidTransaction("1", "2", 500_000, now));
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.markAsPaid("1"));
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.findBidHistoryByAuctionId("1"));
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.existsByItemId("1"));
                assertThrows(RuntimeException.class,
                        () -> auctionDAOImpl.findFinishedAuctionNotificationsPendingOrder());
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.createOrdersForFinishedAuctions());
                assertThrows(RuntimeException.class, () -> auctionDAOImpl.payWaitingOrders());
                assertThrows(RuntimeException.class,
                        () -> auctionDAOImpl.updateOpenAuctionByItemId("1", 100_000, 10_000, now, now.plusHours(1)));
            } else {
                assertNotNull(auctionDAOImpl.findAllAuctionSummaries());
                assertNotNull(auctionDAOImpl.findOpenAuctionSummaries());
                assertEquals(Optional.empty(), auctionDAOImpl.findById("-999999"));
                assertFalse(auctionDAOImpl.existsByItemId("-999999"));
            }
        }
    }
}