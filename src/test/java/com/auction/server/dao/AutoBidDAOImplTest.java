package com.auction.server.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AutoBidDAOImplTest {

    private AutoBidDAOImpl dao;

    @BeforeEach
    void setUp() {
        dao = new AutoBidDAOImpl();
    }

    @Nested
    class ContractAndInstantiationTests {

        @Test
        @DisplayName("AutoBidDAOImpl triển khai đúng interface AutoBidDAO và có constructor công khai")
        void class_implementsAutoBidDAOAndHasPublicDefaultConstructor() throws NoSuchMethodException {
            assertInstanceOf(AutoBidDAO.class, dao);

            Constructor<AutoBidDAOImpl> constructor = AutoBidDAOImpl.class.getConstructor();
            assertTrue(Modifier.isPublic(constructor.getModifiers()));
        }

        @Test
        @DisplayName("Cài đặt đầy đủ 6 phương thức quản lý cấu hình và lịch sử auto-bid đúng chữ ký")
        void class_declaresAllSixDaoMethodsWithExpectedSignatures() throws NoSuchMethodException {
            Method saveAutoBid = AutoBidDAOImpl.class.getMethod(
                    "saveAutoBid", int.class, int.class, double.class, double.class);
            assertEquals(void.class, saveAutoBid.getReturnType());

            Method findAllActive = AutoBidDAOImpl.class.getMethod("findAllActive");
            assertEquals(List.class, findAllActive.getReturnType());

            Method findActiveByAuction = AutoBidDAOImpl.class.getMethod("findActiveByAuction", int.class);
            assertEquals(List.class, findActiveByAuction.getReturnType());

            Method deactivate = AutoBidDAOImpl.class.getMethod("deactivate", int.class, int.class);
            assertEquals(void.class, deactivate.getReturnType());

            Method deactivateAll = AutoBidDAOImpl.class.getMethod("deactivateAllByAuction", int.class);
            assertEquals(void.class, deactivateAll.getReturnType());

            Method logAutoBid = AutoBidDAOImpl.class.getMethod(
                    "logAutoBid", int.class, int.class, double.class);
            assertEquals(void.class, logAutoBid.getReturnType());
        }
    }
}