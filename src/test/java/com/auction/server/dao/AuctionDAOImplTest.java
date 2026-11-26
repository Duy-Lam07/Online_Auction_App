package com.auction.server.dao;

import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.moder.auctions.Auction;
import com.auction.common.moder.auctions.AuctionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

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

    private Auction instantiateAuction() throws Exception {
        Constructor<?>[] constructors = Auction.class.getDeclaredConstructors();
        for (Constructor<?> ctor : constructors) {
            if (ctor.getParameterCount() == 0) {
                ctor.setAccessible(true);
                return (Auction) ctor.newInstance();
            }
        }
        Constructor<?> first = constructors[0];
        first.setAccessible(true);
        Class<?>[] paramTypes = first.getParameterTypes();
        Object[] args = new Object[paramTypes.length];
        for (int i = 0; i < paramTypes.length; i++) {
            Class<?> type = paramTypes[i];
            if (type == int.class) args[i] = 0;
            else if (type == long.class) args[i] = 0L;
            else if (type == double.class) args[i] = 0.0;
            else if (type == float.class) args[i] = 0.0f;
            else if (type == boolean.class) args[i] = false;
        }
        return (Auction) first.newInstance(args);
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
        @DisplayName("Các thao tác đọc và ghi ném RuntimeException rõ ràng khi không kết nối được Database")
        void dataAccessOperations_throwRuntimeExceptionWhenDatabaseUnavailable() throws Exception {
            Auction dummyAuction = instantiateAuction();
            LocalDateTime now = LocalDateTime.now();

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
        }
    }
}