package com.auction.server.dao;

import com.auction.common.dto.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.sql.ResultSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class TransactionDAOImplTest {

    private TransactionDAOImpl dao;

    @BeforeEach
    void setUp() throws Exception {
        Field flagField = UserDAO.class.getDeclaredField("WALLET_TX_SCHEMA_CHECKED");
        flagField.setAccessible(true);
        ((AtomicBoolean) flagField.get(null)).set(true);
        dao = new TransactionDAOImpl();
    }

    private ResultSet createMockResultSet(
            int orderId,
            int auctionId,
            String productName,
            String sellerId,
            String winnerId,
            double finalPrice,
            String status,
            String createdAt
    ) {
        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> {
                    String methodName = method.getName();
                    if ("getInt".equals(methodName)) {
                        String col = (String) args[0];
                        if ("order_id".equals(col)) return orderId;
                        if ("auction_id".equals(col)) return auctionId;
                        return 0;
                    }
                    if ("getString".equals(methodName)) {
                        String col = (String) args[0];
                        return switch (col) {
                            case "product_name" -> productName;
                            case "seller_id" -> sellerId;
                            case "winner_id" -> winnerId;
                            case "status" -> status;
                            case "created_at" -> createdAt;
                            default -> null;
                        };
                    }
                    if ("getDouble".equals(methodName)) {
                        String col = (String) args[0];
                        return "final_price".equals(col) ? finalPrice : 0.0;
                    }
                    return null;
                }
        );
    }

    private Transaction invokeMapTransaction(ResultSet rs) throws Exception {
        Method method = TransactionDAOImpl.class.getDeclaredMethod("mapTransaction", ResultSet.class);
        method.setAccessible(true);
        return (Transaction) method.invoke(dao, rs);
    }

    @Nested
    class ContractAndInstantiationTests {

        @Test
        @DisplayName("TransactionDAOImpl triển khai đúng interface TransactionDAO và có constructor công khai")
        void class_implementsTransactionDAOAndHasPublicConstructor() throws NoSuchMethodException {
            assertInstanceOf(TransactionDAO.class, dao);

            Constructor<TransactionDAOImpl> constructor = TransactionDAOImpl.class.getConstructor();
            assertTrue(Modifier.isPublic(constructor.getModifiers()));

            Method byUser = TransactionDAOImpl.class.getMethod("getTransactionsByUser", String.class);
            assertEquals(List.class, byUser.getReturnType());

            Method allTx = TransactionDAOImpl.class.getMethod("getAllTransactions");
            assertEquals(List.class, allTx.getReturnType());
        }
    }

    @Nested
    class InputValidationAndShortCircuitTests {

        @Test
        @DisplayName("getTransactionsByUser trả về danh sách rỗng ngay lập tức khi userId null hoặc rỗng")
        void getTransactionsByUser_returnsEmptyListImmediatelyOnBlankUserId() {
            List<Transaction> nullResult = dao.getTransactionsByUser(null);
            assertNotNull(nullResult);
            assertTrue(nullResult.isEmpty());

            List<Transaction> blankResult = dao.getTransactionsByUser("   ");
            assertNotNull(blankResult);
            assertTrue(blankResult.isEmpty());
        }
    }

    @Nested
    class ResultSetMappingTests {

        @Test
        @DisplayName("mapTransaction ánh xạ đúng tất cả cột từ ResultSet sang DTO Transaction")
        void mapTransaction_mapsAllColumnsCorrectly() throws Exception {
            ResultSet rs = createMockResultSet(
                    15,
                    42,
                    "Laptop Dell XPS",
                    "10",
                    "20",
                    25_000_000.0,
                    "COMPLETED",
                    "2026-11-20 14:30:00"
            );

            Transaction tx = invokeMapTransaction(rs);
            assertEquals(15, tx.getOrderId());
            assertEquals(42, tx.getAuctionId());
            assertEquals("Laptop Dell XPS", tx.getProductName());
            assertEquals("10", tx.getSellerId());
            assertEquals("20", tx.getWinnerId());
            assertEquals(25_000_000.0, tx.getFinalPrice(), 0.001);
            assertEquals(25_000_000.0, tx.getAmount(), 0.001);
            assertEquals("COMPLETED", tx.getStatus());
            assertEquals("2026-11-20 14:30:00", tx.getCreatedAt());
        }

        @Test
        @DisplayName("Transaction.walletTx tạo đúng bản ghi giao dịch ví nạp/rút")
        void walletTx_createsCompletedWalletTransaction() {
            Transaction tx = Transaction.walletTx(7, "DEPOSIT", 1_500_000.0, "Nạp tiền vào ví", "2026-11-21 09:15:00");

            assertEquals(7, tx.getOrderId());
            assertEquals("DEPOSIT", tx.getType());
            assertEquals(1_500_000.0, tx.getAmount(), 0.001);
            assertEquals(1_500_000.0, tx.getFinalPrice(), 0.001);
            assertEquals("Nạp tiền vào ví", tx.getDescription());
            assertEquals("COMPLETED", tx.getStatus());
            assertEquals("2026-11-21 09:15:00", tx.getCreatedAt());
        }
    }
}
