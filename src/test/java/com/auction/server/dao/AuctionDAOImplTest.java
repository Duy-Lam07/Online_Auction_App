package com.auction.server.dao;

import com.auction.common.dto.ProductAuctionInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Collections;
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

        @Test
        @DisplayName("parseNullableInt chuyển đổi chuỗi số hợp lệ và trả về null với chuỗi rỗng/null")
        void parseNullableInt_handlesValidAndInvalidStrings() throws Exception {
            var method = AuctionDAOImpl.class.getDeclaredMethod("parseNullableInt", String.class);
            method.setAccessible(true);

            assertEquals(42, method.invoke(auctionDAOImpl, " 42 "));
            assertNull(method.invoke(auctionDAOImpl, (Object) null));
            assertNull(method.invoke(auctionDAOImpl, ""));
            assertNull(method.invoke(auctionDAOImpl, "null"));
            assertNull(method.invoke(auctionDAOImpl, "abc"));
        }
    }
}