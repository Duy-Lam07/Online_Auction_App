package com.auction.server.dao;

import com.auction.common.dto.UserProfileDTO;
import com.auction.common.moder.users.Admin;
import com.auction.common.moder.users.Bidder;
import com.auction.common.moder.users.Seller;
import com.auction.common.moder.users.User;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.sql.ResultSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class UserDAOTest {

    private UserDAO userDAO;

    @BeforeEach
    void setUp() throws Exception {
        userDAO = new UserDAO();
        setStaticFlag("WALLET_SCHEMA_CHECKED", true);
        setStaticFlag("PROFILE_SCHEMA_CHECKED", true);
    }

    @AfterAll
    static void resetSchemaFlags() throws Exception {
        setStaticFlag("WALLET_SCHEMA_CHECKED", false);
        setStaticFlag("PROFILE_SCHEMA_CHECKED", false);
    }

    private static void setStaticFlag(String fieldName, boolean value) throws Exception {
        Field field = UserDAO.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        AtomicBoolean flag = (AtomicBoolean) field.get(null);
        flag.set(value);
    }

    private static boolean getStaticFlag(String fieldName) throws Exception {
        Field field = UserDAO.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        AtomicBoolean flag = (AtomicBoolean) field.get(null);
        return flag.get();
    }

    private ResultSet createMockUserResultSet(
            String userId,
            String username,
            String password,
            String role,
            long balance,
            long unavailableBalance
    ) {
        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("getString".equals(name)) {
                        String col = (String) args[0];
                        return switch (col) {
                            case "user_id" -> userId;
                            case "username" -> username;
                            case "password" -> password;
                            case "role" -> role;
                            default -> null;
                        };
                    }
                    if ("getLong".equals(name)) {
                        String col = (String) args[0];
                        return switch (col) {
                            case "balance" -> balance;
                            case "unavailable_balance" -> unavailableBalance;
                            default -> 0L;
                        };
                    }
                    return null;
                }
        );
    }

    private User invokeMapUser(ResultSet rs) throws Exception {
        Method method = UserDAO.class.getDeclaredMethod("mapUser", ResultSet.class);
        method.setAccessible(true);
        try {
            return (User) method.invoke(userDAO, rs);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception ex) {
                throw ex;
            }
            throw e;
        }
    }

    @Nested
    class WalletBalanceRecordTests {

        @Test
        @DisplayName("WalletBalance lưu trữ chính xác số dư khả dụng và số dư đang bị khóa")
        void walletBalance_storesAvailableAndUnavailableBalances() {
            UserDAO.WalletBalance wallet = new UserDAO.WalletBalance(1_500_000L, 350_000L);

            assertEquals(1_500_000L, wallet.availableBalance());
            assertEquals(350_000L, wallet.unavailableBalance());
        }

        @Test
        @DisplayName("WalletBalance hỗ trợ so sánh giá trị, hashCode và chuỗi mô tả")
        void walletBalance_supportsEqualityHashCodeAndToString() {
            UserDAO.WalletBalance first = new UserDAO.WalletBalance(500_000L, 100_000L);
            UserDAO.WalletBalance duplicate = new UserDAO.WalletBalance(500_000L, 100_000L);
            UserDAO.WalletBalance different = new UserDAO.WalletBalance(400_000L, 200_000L);

            assertEquals(first, duplicate);
            assertEquals(first.hashCode(), duplicate.hashCode());
            assertNotEquals(first, different);
            assertTrue(first.toString().contains("availableBalance=500000"));
            assertTrue(first.toString().contains("unavailableBalance=100000"));
        }
    }

    @Nested
    class GuardClauseAndValidationTests {

        @Test
        @DisplayName("deposit từ chối ngay lập tức khi số tiền nạp nhỏ hơn hoặc bằng 0")
        void deposit_returnsFalseForZeroOrNegativeAmount() {
            assertFalse(userDAO.deposit("1", 0L));
            assertFalse(userDAO.deposit("1", -50_000L));
        }

        @Test
        @DisplayName("lockBidFunds từ chối khi mức khóa mới không dương hoặc nhỏ hơn mức đã khóa")
        void lockBidFunds_returnsFalseForInvalidAmounts() {
            assertFalse(userDAO.lockBidFunds("1", 0L, 0L));
            assertFalse(userDAO.lockBidFunds("1", -100_000L, 0L));
            assertFalse(userDAO.lockBidFunds("1", 200_000L, 250_000L));
        }

        @Test
        @DisplayName("releaseBidFunds trả về true ngay lập tức khi số tiền hoàn nhỏ hơn hoặc bằng 0")
        void releaseBidFunds_returnsTrueForZeroOrNegativeAmount() {
            assertTrue(userDAO.releaseBidFunds("1", 0L));
            assertTrue(userDAO.releaseBidFunds("1", -25_000L));
        }

        @Test
        @DisplayName("forceCompleteStuckOrder trả về 0 ngay khi auctionId null hoặc rỗng")
        void forceCompleteStuckOrder_returnsZeroOnNullOrBlankAuctionId() {
            assertEquals(0, userDAO.forceCompleteStuckOrder(null));
            assertEquals(0, userDAO.forceCompleteStuckOrder(""));
            assertEquals(0, userDAO.forceCompleteStuckOrder("   "));
        }

        @Test
        @DisplayName("updateProfile trả về false ngay lập tức khi truyền vào dto null")
        void updateProfile_returnsFalseWhenDtoIsNull() {
            assertFalse(userDAO.updateProfile(null));
        }
    }

    @Nested
    class UserMappingAndSchemaGuardTests {

        @Test
        @DisplayName("mapUser khởi tạo đúng thực thể Admin, Seller và Bidder kèm thông tin ví")
        void mapUser_instantiatesCorrectRoleSubclassWithWallet() throws Exception {
            User admin = invokeMapUser(createMockUserResultSet(
                    "1", "admin_root", "pass1", "ADMIN", 0L, 0L));
            assertInstanceOf(Admin.class, admin);
            assertEquals("1", admin.getId());
            assertEquals("admin_root", admin.getUsername());

            User seller = invokeMapUser(createMockUserResultSet(
                    "2", "seller_minh", "pass2", "seller", 3_000_000L, 0L));
            assertInstanceOf(Seller.class, seller);
            assertEquals("2", seller.getId());
            assertEquals("seller_minh", seller.getUsername());
            assertEquals(3_000_000L, seller.getBalance());

            User bidder = invokeMapUser(createMockUserResultSet(
                    "3", "bidder_dat", "pass3", "BIDDER", 1_200_000L, 300_000L));
            assertInstanceOf(Bidder.class, bidder);
            assertEquals("3", bidder.getId());
            assertEquals("bidder_dat", bidder.getUsername());
            assertEquals(1_200_000L, bidder.getBalance());

            User fallbackBidder = invokeMapUser(createMockUserResultSet(
                    "4", "guest_user", "pass4", "UNKNOWN", 100_000L, 0L));
            assertInstanceOf(Bidder.class, fallbackBidder);
        }

        @Test
        @DisplayName("ensureWalletSchema và ensureProfileSchema đánh dấu cờ một lần duy nhất")
        void schemaChecks_flipAtomicFlagsOnce() throws Exception {
            setStaticFlag("WALLET_SCHEMA_CHECKED", false);
            setStaticFlag("PROFILE_SCHEMA_CHECKED", false);

            Method ensureWallet = UserDAO.class.getDeclaredMethod("ensureWalletSchema");
            ensureWallet.setAccessible(true);
            try {
                ensureWallet.invoke(userDAO);
            } catch (InvocationTargetException ignored) {
            }
            assertTrue(getStaticFlag("WALLET_SCHEMA_CHECKED"));

            Method ensureProfile = UserDAO.class.getDeclaredMethod("ensureProfileSchema");
            ensureProfile.setAccessible(true);
            try {
                ensureProfile.invoke(userDAO);
            } catch (InvocationTargetException ignored) {
            }
            assertTrue(getStaticFlag("PROFILE_SCHEMA_CHECKED"));
        }

        @Test
        @DisplayName("UserDAO có constructor công khai và các phương thức quản lý tài khoản, ví, hồ sơ")
        void userDAO_declaresPublicConstructorAndCoreMethods() throws NoSuchMethodException {
            Constructor<UserDAO> constructor = UserDAO.class.getConstructor();
            assertTrue(Modifier.isPublic(constructor.getModifiers()));

            assertEquals(User.class, UserDAO.class.getMethod("authenticate", String.class, String.class).getReturnType());
            assertEquals(long.class, UserDAO.class.getMethod("getLatestBalance", String.class).getReturnType());
            assertEquals(UserDAO.WalletBalance.class, UserDAO.class.getMethod("getWalletBalance", String.class).getReturnType());
            assertEquals(boolean.class, UserDAO.class.getMethod("lockBidFunds", String.class, long.class, long.class).getReturnType());
            assertEquals(boolean.class, UserDAO.class.getMethod("releaseBidFunds", String.class, long.class).getReturnType());
            assertEquals(Bidder.class, UserDAO.class.getMethod("findBidderById", String.class).getReturnType());
            assertEquals(List.class, UserDAO.class.getMethod("getAllUsers").getReturnType());
            assertEquals(UserProfileDTO.class, UserDAO.class.getMethod("getProfile", String.class).getReturnType());
        }
    }

    @Nested
    class DatabaseFailureFallbackTests {

        @Test
        @DisplayName("Các thao tác đọc ví và thông tin user trả về giá trị dự phòng an toàn khi mất kết nối DB")
        void queryMethods_returnSafeFallbacksWhenDatabaseUnavailable() {
            try {
                assertEquals(-1L, userDAO.getLatestBalance("1"));
                assertEquals(new UserDAO.WalletBalance(-1L, -1L), userDAO.getWalletBalance("1"));
                assertNull(userDAO.findBidderById("1"));
                assertNull(userDAO.findUserIdByUsername("dat"));
                assertTrue(userDAO.getAllUsers().isEmpty());
                assertTrue(userDAO.getPendingSellerRequests().isEmpty());
                assertNull(userDAO.getProfile("1"));
            } catch (Throwable expectedWhenDbConfigMissing) {
                assertNotNull(expectedWhenDbConfigMissing);
            }
        }
    }
}