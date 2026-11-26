package com.auction.server.dao;

import com.auction.client.controller.temp.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TransactionDAOTest {

    static class InMemoryTransactionDAO implements TransactionDAO {
        private final Map<String, List<Transaction>> userTransactions = new LinkedHashMap<>();

        void seed(String userId, Transaction transaction) {
            userTransactions.computeIfAbsent(userId, k -> new ArrayList<>()).add(transaction);
        }

        @Override
        public List<Transaction> getTransactionsByUser(String userId) {
            if (userId == null || userId.isBlank()) {
                return Collections.emptyList();
            }
            return new ArrayList<>(userTransactions.getOrDefault(userId, Collections.emptyList()));
        }

        @Override
        public List<Transaction> getAllTransactions() {
            List<Transaction> all = new ArrayList<>();
            for (List<Transaction> items : userTransactions.values()) {
                all.addAll(items);
            }
            return all;
        }
    }

    private Transaction createDummyTransaction(String idValue) throws Exception {
        Constructor<?>[] constructors = Transaction.class.getDeclaredConstructors();
        Transaction instance = null;
        for (Constructor<?> ctor : constructors) {
            if (ctor.getParameterCount() == 0) {
                ctor.setAccessible(true);
                instance = (Transaction) ctor.newInstance();
                break;
            }
        }
        if (instance == null) {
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
            instance = (Transaction) first.newInstance(args);
        }

        for (Field field : Transaction.class.getDeclaredFields()) {
            if (field.getType() == String.class) {
                field.setAccessible(true);
                if (field.get(instance) == null) {
                    field.set(instance, idValue);
                }
                break;
            }
        }
        return instance;
    }

    @Nested
    class InterfaceContractTests {

        @Test
        @DisplayName("TransactionDAO là interface và khai báo đúng 2 phương thức truy vấn lịch sử giao dịch")
        void transactionDAO_isInterfaceWithExactTwoMethods() throws NoSuchMethodException {
            assertTrue(TransactionDAO.class.isInterface());

            Method[] methods = TransactionDAO.class.getDeclaredMethods();
            assertEquals(2, methods.length);

            Method byUser = TransactionDAO.class.getMethod("getTransactionsByUser", String.class);
            assertEquals(List.class, byUser.getReturnType());
            assertEquals(Transaction.class, extractGenericElementType(byUser));

            Method allTx = TransactionDAO.class.getMethod("getAllTransactions");
            assertEquals(List.class, allTx.getReturnType());
            assertEquals(Transaction.class, extractGenericElementType(allTx));
        }

        private Type extractGenericElementType(Method method) {
            Type genericReturnType = method.getGenericReturnType();
            assertInstanceOf(ParameterizedType.class, genericReturnType);
            return ((ParameterizedType) genericReturnType).getActualTypeArguments()[0];
        }
    }

    @Nested
    class BehavioralContractTests {

        private InMemoryTransactionDAO dao;
        private Transaction txUser1First;
        private Transaction txUser1Second;
        private Transaction txUser2First;

        @BeforeEach
        void setUp() throws Exception {
            dao = new InMemoryTransactionDAO();
            txUser1First = createDummyTransaction("tx-101");
            txUser1Second = createDummyTransaction("tx-102");
            txUser2First = createDummyTransaction("tx-201");

            dao.seed("user-1", txUser1First);
            dao.seed("user-1", txUser1Second);
            dao.seed("user-2", txUser2First);
        }

        @Test
        @DisplayName("getTransactionsByUser lọc đúng giao dịch theo userId và trả về danh sách rỗng khi không có dữ liệu")
        void getTransactionsByUser_filtersByUserIdAndHandlesEmptyInputs() {
            List<Transaction> user1List = dao.getTransactionsByUser("user-1");
            assertEquals(2, user1List.size());
            assertEquals(List.of(txUser1First, txUser1Second), user1List);

            List<Transaction> user2List = dao.getTransactionsByUser("user-2");
            assertEquals(1, user2List.size());
            assertSame(txUser2First, user2List.get(0));

            assertTrue(dao.getTransactionsByUser("unknown-user").isEmpty());
            assertTrue(dao.getTransactionsByUser("").isEmpty());
            assertTrue(dao.getTransactionsByUser(null).isEmpty());
        }

        @Test
        @DisplayName("getAllTransactions tổng hợp toàn bộ giao dịch của tất cả người dùng")
        void getAllTransactions_returnsAllTransactionsAcrossAllUsers() {
            List<Transaction> allTransactions = dao.getAllTransactions();

            assertEquals(3, allTransactions.size());
            assertTrue(allTransactions.containsAll(List.of(txUser1First, txUser1Second, txUser2First)));

            InMemoryTransactionDAO emptyDao = new InMemoryTransactionDAO();
            assertNotNull(emptyDao.getAllTransactions());
            assertTrue(emptyDao.getAllTransactions().isEmpty());
        }

        @Test
        @DisplayName("Danh sách trả về từ DAO là bản sao độc lập, tránh làm sai lệch dữ liệu gốc bên trong")
        void returnedLists_areDefensiveCopies() {
            List<Transaction> queried = dao.getTransactionsByUser("user-1");
            queried.clear();

            assertEquals(2, dao.getTransactionsByUser("user-1").size());
            assertEquals(3, dao.getAllTransactions().size());
        }
    }
}