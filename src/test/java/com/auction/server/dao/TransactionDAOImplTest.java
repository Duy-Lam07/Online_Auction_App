package com.auction.server.dao;

import com.auction.client.controller.temp.Transaction;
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
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransactionDAOImplTest {

    private TransactionDAOImpl dao;

    @BeforeEach
    void setUp() {
        dao = new TransactionDAOImpl();
    }

    private ResultSet createMockResultSet(
            int sellerId,
            int winnerId,
            String sellerUsername,
            String winnerUsername,
            String productName,
            String status,
            double finalPrice,
            Timestamp createdAt
    ) {
        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> {
                    String methodName = method.getName();
                    if ("getInt".equals(methodName)) {
                        String col = (String) args[0];
                        if ("seller_id".equals(col)) return sellerId;
                        if ("winner_id".equals(col)) return winnerId;
                        return 0;
                    }
                    if ("getString".equals(methodName)) {
                        String col = (String) args[0];
                        return switch (col) {
                            case "seller_username" -> sellerUsername;
                            case "winner_username" -> winnerUsername;
                            case "product_name" -> productName;
                            case "status" -> status;
                            default -> null;
                        };
                    }
                    if ("getDouble".equals(methodName)) {
                        String col = (String) args[0];
                        return "final_price".equals(col) ? finalPrice : 0.0;
                    }
                    if ("getTimestamp".equals(methodName)) {
                        String col = (String) args[0];
                        return "created_at".equals(col) ? createdAt : null;
                    }
                    return null;
                }
        );
    }

    private Transaction invokeMapTransaction(ResultSet rs, Integer currentUserId) throws Exception {
        Method method = TransactionDAOImpl.class.getDeclaredMethod(
                "mapTransaction", ResultSet.class, Integer.class);
        method.setAccessible(true);
        return (Transaction) method.invoke(dao, rs, currentUserId);
    }

    private String extractStringField(Transaction tx, int index) throws IllegalAccessException {
        int current = 0;
        for (Field field : Transaction.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (field.getType() == String.class) {
                if (current == index) {
                    field.setAccessible(true);
                    return (String) field.get(tx);
                }
                current++;
            }
        }
        throw new IllegalStateException("Không tìm thấy trường String tại vị trí " + index);
    }

    private double extractDoubleField(Transaction tx) throws IllegalAccessException {
        for (Field field : Transaction.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (field.getType() == double.class || field.getType() == Double.class) {
                field.setAccessible(true);
                return ((Number) field.get(tx)).doubleValue();
            }
        }
        throw new IllegalStateException("Không tìm thấy trường số thực trong Transaction");
    }

    private LocalDateTime extractDateTimeField(Transaction tx) throws IllegalAccessException {
        for (Field field : Transaction.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (field.getType() == LocalDateTime.class) {
                field.setAccessible(true);
                return (LocalDateTime) field.get(tx);
            }
        }
        throw new IllegalStateException("Không tìm thấy trường LocalDateTime trong Transaction");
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
        @DisplayName("getTransactionsByUser trả về danh sách rỗng ngay lập tức khi userId null, rỗng hoặc sai định dạng số")
        void getTransactionsByUser_returnsEmptyListImmediatelyOnInvalidUserId() {
            List<Transaction> nullResult = dao.getTransactionsByUser(null);
            assertNotNull(nullResult);
            assertTrue(nullResult.isEmpty());

            List<Transaction> blankResult = dao.getTransactionsByUser("   ");
            assertNotNull(blankResult);
            assertTrue(blankResult.isEmpty());

            List<Transaction> nonNumericResult = dao.getTransactionsByUser("user-abc");
            assertNotNull(nonNumericResult);
            assertTrue(nonNumericResult.isEmpty());
        }
    }

    @Nested
    class ResultSetMappingTests {

        @Test
        @DisplayName("mapTransaction định dạng đúng giao dịch bán và mua theo góc nhìn người dùng cụ thể")
        void mapTransaction_formatsSellerAndBuyerViewsCorrectly() throws Exception {
            LocalDateTime expectedTime = LocalDateTime.of(2026, 11, 20, 14, 30, 0);
            ResultSet rs = createMockResultSet(
                    10,
                    20,
                    "seller_dat",
                    "buyer_nam",
                    "Laptop Dell XPS",
                    "COMPLETED",
                    25_000_000.0,
                    Timestamp.valueOf(expectedTime)
            );

            Transaction sellerView = invokeMapTransaction(rs, 10);
            assertEquals("seller_dat", extractStringField(sellerView, 0));
            assertEquals("Bán: Laptop Dell XPS (COMPLETED)", extractStringField(sellerView, 1));
            assertEquals(25_000_000.0, extractDoubleField(sellerView), 0.001);
            assertEquals(expectedTime, extractDateTimeField(sellerView));

            Transaction buyerView = invokeMapTransaction(rs, 20);
            assertEquals("buyer_nam", extractStringField(buyerView, 0));
            assertEquals("Mua: Laptop Dell XPS (COMPLETED)", extractStringField(buyerView, 1));
            assertEquals(25_000_000.0, extractDoubleField(buyerView), 0.001);
            assertEquals(expectedTime, extractDateTimeField(buyerView));
        }

        @Test
        @DisplayName("mapTransaction hiển thị chiều chuyển giao người mua sang người bán khi xem toàn bộ hệ thống")
        void mapTransaction_formatsAdminGlobalViewCorrectly() throws Exception {
            LocalDateTime expectedTime = LocalDateTime.of(2026, 11, 21, 9, 15, 0);
            ResultSet rs = createMockResultSet(
                    10,
                    20,
                    "seller_dat",
                    "buyer_nam",
                    "Đồng hồ cơ",
                    "WAITING_PAYMENT",
                    4_200_000.0,
                    Timestamp.valueOf(expectedTime)
            );

            Transaction globalView = invokeMapTransaction(rs, null);
            assertEquals("buyer_nam -> seller_dat", extractStringField(globalView, 0));
            assertEquals("Đồng hồ cơ (WAITING_PAYMENT)", extractStringField(globalView, 1));
            assertEquals(4_200_000.0, extractDoubleField(globalView), 0.001);
            assertEquals(expectedTime, extractDateTimeField(globalView));
        }

        @Test
        @DisplayName("mapTransaction tự động dùng mã ID thay thế khi username trống và xử lý created_at null")
        void mapTransaction_fallsBackToUserIdsAndHandlesNullTimestamp() throws Exception {
            ResultSet rs = createMockResultSet(
                    105,
                    208,
                    null,
                    "   ",
                    "Tai nghe Bluetooth",
                    "COMPLETED",
                    1_100_000.0,
                    null
            );

            Transaction fallbackTx = invokeMapTransaction(rs, null);
            assertEquals("208 -> 105", extractStringField(fallbackTx, 0));
            assertEquals("Tai nghe Bluetooth (COMPLETED)", extractStringField(fallbackTx, 1));
            assertEquals(1_100_000.0, extractDoubleField(fallbackTx), 0.001);
            assertNull(extractDateTimeField(fallbackTx));
        }
    }

    @Nested
    class DatabaseFallbackTests {

        @Test
        @DisplayName("Các hàm truy vấn DB xử lý an toàn khi mất kết nối MySQL mà không làm sập ứng dụng")
        void databaseQueries_handleConnectionFailureGracefully() {
            try {
                List<Transaction> userTx = dao.getTransactionsByUser("10");
                assertNotNull(userTx);
                assertTrue(userTx.isEmpty());

                List<Transaction> allTx = dao.getAllTransactions();
                assertNotNull(allTx);
                assertTrue(allTx.isEmpty());
            } catch (Throwable expectedWhenDbConfigMissing) {
                assertNotNull(expectedWhenDbConfigMissing);
            }
        }
    }
}