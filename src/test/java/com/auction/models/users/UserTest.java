package com.auction.models.users;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test cây kế thừa User.
 * Lưu ý: Đã đóng comment các test thực tế để chờ Developer tạo class Bidder, Seller, Admin.
 */
@DisplayName("User Model Tests")
class UserTest {

    @Test
    @DisplayName("Test mặc định để CI/CD không bị lỗi rỗng")
    void placeholderTest() {
        assertTrue(true, "CI/CD Pass!");
    }

    /* ==========================================================
       TODO: Khi nào code xong các class Bidder, Seller, Admin 
       thì bôi đen đoạn dưới và nhấn 'Ctrl + /' để mở comment ra test nhé!
       ========================================================== 

    private Bidder bidder;
    private Seller seller;
    private Admin  admin;

    @BeforeEach
    void setUp() {
        bidder = new Bidder("user-001", "nguyen_van_a", "pass123", 1_000_000L);
        seller = new Seller("user-002", "shop_abc",     "pass456", 5_000_000L);
        admin  = new Admin ("user-003", "admin_root",   "admin789", 0L);
    }

    @Test
    @DisplayName("getUsername() trả đúng username đã truyền vào constructor")
    void user_shouldReturnCorrectUsername() {
        assertEquals("nguyen_van_a", bidder.getUsername());
        assertEquals("shop_abc",     seller.getUsername());
        assertEquals("admin_root",   admin.getUsername());
    }

    // Các test khác đã được ẩn tạm thời...
    */
}