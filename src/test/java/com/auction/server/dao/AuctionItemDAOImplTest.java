package com.auction.server.dao;

import com.auction.server.AuctionItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.sql.Timestamp;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AuctionItemDAOImplTest {

    private AuctionItemDAOImpl dao;

    @BeforeEach
    void setUp() {
        dao = new AuctionItemDAOImpl();
    }

    @Nested
    class ContractAndInstantiationTests {

        @Test
        @DisplayName("AuctionItemDAOImpl triển khai đúng interface AuctionItemDAO và có constructor công khai")
        void class_implementsInterfaceAndHasPublicDefaultConstructor() throws NoSuchMethodException {
            assertInstanceOf(AuctionItemDAO.class, dao);

            Constructor<AuctionItemDAOImpl> constructor = AuctionItemDAOImpl.class.getConstructor();
            assertTrue(Modifier.isPublic(constructor.getModifiers()));
        }

        @Test
        @DisplayName("Cài đặt đầy đủ 5 phương thức truy xuất và cập nhật dữ liệu vật phẩm đấu giá")
        void class_declaresAllFiveDaoMethodsWithExpectedSignatures() throws NoSuchMethodException {
            Method getAllOpenItems = AuctionItemDAOImpl.class.getMethod("getAllOpenItems");
            assertEquals(List.class, getAllOpenItems.getReturnType());

            Method getCurrentBid = AuctionItemDAOImpl.class.getMethod("getCurrentBid", int.class);
            assertEquals(double.class, getCurrentBid.getReturnType());

            Method updateBid = AuctionItemDAOImpl.class.getMethod("updateBid", int.class, double.class);
            assertEquals(boolean.class, updateBid.getReturnType());

            Method getStepPrice = AuctionItemDAOImpl.class.getMethod("getStepPriceByItemId", int.class);
            assertEquals(double.class, getStepPrice.getReturnType());

            Method getEndTime = AuctionItemDAOImpl.class.getMethod("getEndTimeByItemId", int.class);
            assertEquals(Timestamp.class, getEndTime.getReturnType());
        }
    }
}