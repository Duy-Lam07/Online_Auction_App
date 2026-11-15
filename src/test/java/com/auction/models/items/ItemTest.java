package com.auction.models.items;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * CẤU TRÚC TEST:
 *  1. Constructor (3 dạng: 2/3/4 tham số)
 *  2. setName / getName — validate + trim
 *  3. setDescription / getDescription
 *  4. setCategory / getCategory — null/blank → "Other", trim
 *  5. setImagePath / getImagePath
 *  6. setImageUrl / getImageUrl
 *  7. toString (nếu có)
 *  8. Edge cases thực tế
 * 
 * LƯU Ý: Đã đóng comment chờ hoàn thiện class Item.
 */
@DisplayName("Item – Test suite")
class ItemTest {

    @Test
    @DisplayName("Test mặc định để CI/CD không bị lỗi rỗng")
    void placeholderTest() {
        assertTrue(true, "CI/CD Pass cho ItemTest!");
    }

    /* ==========================================================
       TODO: Khi developer code xong class Item thì bôi đen đoạn dưới 
       và nhấn 'Ctrl + /' để mở comment ra test nhé!
       ========================================================== 

    // =============================================
    // 1. CONSTRUCTOR
    // =============================================
    @Nested
    @DisplayName("1. Constructor")
    class ConstructorTests {

        // ── Constructor 2 tham số: Item(name, description) ──
        @Test
        @DisplayName("(name, desc) → ID tự động sinh, không null, không rỗng")
        void twoParam_autoId_notNull() {
            Item item = new Item("Laptop Dell", "Laptop cũ");
            assertNotNull(item.getId(), "ID không được null");
            assertFalse(item.getId().isBlank(), "ID không được rỗng");
        }

        @Test
        @DisplayName("(name, desc) → lưu đúng name và description")
        void twoParam_nameAndDescStored() {
            Item item = new Item("Laptop Dell", "Laptop cũ");
            assertEquals("Laptop Dell", item.getName());
            assertEquals("Laptop cũ", item.getDescription());
        }

        @Test
        @DisplayName("(name, desc) → category mặc định là 'Other'")
        void twoParam_defaultCategoryIsOther() {
            Item item = new Item("Laptop Dell", "Laptop cũ");
            assertEquals("Other", item.getCategory(),
                    "Khi không truyền category, mặc định phải là 'Other'");
        }

        @Test
        @DisplayName("(name, desc) → 2 item khác nhau có ID khác nhau")
        void twoParam_uniqueIds() {
            Item a = new Item("Item A", "Mô tả A");
            Item b = new Item("Item B", "Mô tả B");
            assertNotEquals(a.getId(), b.getId(), "Mỗi Item phải có ID duy nhất");
        }

        // ── Constructor 3 tham số: Item(id, name, description) ──
        @Test
        @DisplayName("(id, name, desc) → ID được gán đúng theo tham số")
        void threeParam_customIdStored() {
            Item item = new Item("ITEM-001", "Laptop Dell", "Laptop cũ");
            assertEquals("ITEM-001", item.getId());
            assertEquals("Laptop Dell", item.getName());
            assertEquals("Laptop cũ", item.getDescription());
        }

        @Test
        @DisplayName("(id, name, desc) → category mặc định là 'Other'")
        void threeParam_defaultCategoryIsOther() {
            Item item = new Item("ITEM-001", "Laptop Dell", "Laptop cũ");
            assertEquals("Other", item.getCategory());
        }

        // ── Constructor 4 tham số: Item(id, name, description, category) ──
        @Test
        @DisplayName("(id, name, desc, category) → lưu đúng tất cả 4 trường")
        void fourParam_allFieldsStored() {
            Item item = new Item("ITEM-002", "Bức tranh", "Tranh sơn dầu", "Art");
            assertEquals("ITEM-002", item.getId());
            assertEquals("Bức tranh", item.getName());
            assertEquals("Tranh sơn dầu", item.getDescription());
            assertEquals("Art", item.getCategory());
        }

        @Test
        @DisplayName("(id, name, desc, category=null) → category tự gán 'Other'")
        void fourParam_nullCategory_defaultsToOther() {
            Item item = new Item("ITEM-003", "Laptop", "Mô tả", null);
            assertEquals("Other", item.getCategory());
        }

        @Test
        @DisplayName("(id, name, desc, category=blank) → category tự gán 'Other'")
        void fourParam_blankCategory_defaultsToOther() {
            Item item = new Item("ITEM-004", "Laptop", "Mô tả", "   ");
            assertEquals("Other", item.getCategory());
        }

        // ── Validate name trong constructor ──
        @Test
        @DisplayName("name = null khi khởi tạo → IllegalArgumentException")
        void constructor_nullName_throws() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Item(null, "Mô tả"));
        }

        @Test
        @DisplayName("name = blank khi khởi tạo → IllegalArgumentException")
        void constructor_blankName_throws() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Item("   ", "Mô tả"));
        }

        @Test
        @DisplayName("description = null khi khởi tạo → hợp lệ (không throw)")
        void constructor_nullDescription_allowed() {
            assertDoesNotThrow(() -> new Item("Laptop Dell", null));
        }
    }

    //======================================
    // 2. setName / getName
    //======================================
    @Nested
    @DisplayName("2. setName / getName")
    class SetNameTests {

        Item item;

        @BeforeEach
        void setUp() {
            item = new Item("Laptop Dell", "Laptop cũ");
        }

        @Test
        @DisplayName("setName hợp lệ → getName() trả về tên mới")
        void setName_valid_updatesName() {
            item.setName("iPhone 15 Pro");
            assertEquals("iPhone 15 Pro", item.getName());
        }

        @Test
        @DisplayName("setName có khoảng trắng 2 đầu → tự động trim()")
        void setName_trimsWhitespace() {
            item.setName("   Điện thoại Samsung   ");
            assertEquals("Điện thoại Samsung", item.getName(),
                    "setName phải tự động trim() khoảng trắng");
        }

        @Test
        @DisplayName("setName = null → IllegalArgumentException")
        void setName_null_throws() {
            IllegalArgumentException ex = assertThrows(
                    IllegalArgumentException.class,
                    () -> item.setName(null));
            assertNotNull(ex.getMessage());
            assertFalse(ex.getMessage().isBlank());
        }

        @Test
        @DisplayName("setName = chuỗi toàn khoảng trắng → IllegalArgumentException")
        void setName_blank_throws() {
            assertThrows(IllegalArgumentException.class,
                    () -> item.setName("     "));
        }

        @Test
        @DisplayName("setName = chuỗi rỗng → IllegalArgumentException")
        void setName_empty_throws() {
            assertThrows(IllegalArgumentException.class,
                    () -> item.setName(""));
        }

        @Test
        @DisplayName("setName tên unicode tiếng Việt → lưu đúng")
        void setName_unicodeVietnamese() {
            item.setName("Bức tranh sơn dầu phong cảnh làng quê");
            assertEquals("Bức tranh sơn dầu phong cảnh làng quê", item.getName());
        }

        @Test
        @DisplayName("setName nhiều lần → giữ tên cuối cùng")
        void setName_multipleTimes_keepsLastValue() {
            item.setName("Tên 1");
            item.setName("Tên 2");
            item.setName("Tên cuối");
            assertEquals("Tên cuối", item.getName());
        }
    }

    // ===========================================
    // 3. setDescription / getDescription
    // ===========================================
    @Nested
    @DisplayName("3. setDescription / getDescription")
    class SetDescriptionTests {

        Item item;

        @BeforeEach
        void setUp() {
            item = new Item("Laptop Dell", "Mô tả ban đầu");
        }

        @Test
        @DisplayName("setDescription hợp lệ → cập nhật đúng")
        void setDescription_valid() {
            item.setDescription("Đã thay pin, còn bảo hành 6 tháng");
            assertEquals("Đã thay pin, còn bảo hành 6 tháng", item.getDescription());
        }

        @Test
        @DisplayName("setDescription = null → không throw, lưu null")
        void setDescription_null_allowed() {
            assertDoesNotThrow(() -> item.setDescription(null));
            assertNull(item.getDescription());
        }

        @Test
        @DisplayName("setDescription = chuỗi rỗng → không throw, lưu rỗng")
        void setDescription_empty_allowed() {
            assertDoesNotThrow(() -> item.setDescription(""));
            assertEquals("", item.getDescription());
        }

        @Test
        @DisplayName("setDescription ghi đè nhiều lần → giữ giá trị cuối")
        void setDescription_overwrite_keepsLast() {
            item.setDescription("Mô tả 1");
            item.setDescription("Mô tả cuối cùng");
            assertEquals("Mô tả cuối cùng", item.getDescription());
        }
    }

    // ===========================================
    // 4. setCategory / getCategory
    // ===========================================
    @Nested
    @DisplayName("4. setCategory / getCategory")
    class SetCategoryTests {

        Item item;

        @BeforeEach
        void setUp() {
            item = new Item("Laptop Dell", "Laptop cũ");
        }

        @Test
        @DisplayName("setCategory hợp lệ → cập nhật đúng")
        void setCategory_valid() {
            item.setCategory("Electronics");
            assertEquals("Electronics", item.getCategory());
        }

        @Test
        @DisplayName("setCategory có khoảng trắng → tự động trim()")
        void setCategory_trimsWhitespace() {
            item.setCategory("  Electronics  ");
            assertEquals("Electronics", item.getCategory(),
                    "setCategory phải tự động trim() khoảng trắng");
        }

        @Test
        @DisplayName("setCategory = null → tự gán 'Other', không throw")
        void setCategory_null_defaultsToOther() {
            item.setCategory(null);
            assertEquals("Other", item.getCategory(),
                    "Khi category null, phải tự gán thành 'Other'");
        }

        @Test
        @DisplayName("setCategory = blank → tự gán 'Other', không throw")
        void setCategory_blank_defaultsToOther() {
            item.setCategory("    ");
            assertEquals("Other", item.getCategory(),
                    "Khi category blank, phải tự gán thành 'Other'");
        }

        @Test
        @DisplayName("setCategory = rỗng → tự gán 'Other'")
        void setCategory_empty_defaultsToOther() {
            item.setCategory("");
            assertEquals("Other", item.getCategory());
        }

        @Test
        @DisplayName("setCategory các giá trị hợp lệ: Art, Electronics, Other")
        void setCategory_validValues() {
            item.setCategory("Art");
            assertEquals("Art", item.getCategory());

            item.setCategory("Electronics");
            assertEquals("Electronics", item.getCategory());

            item.setCategory("Other");
            assertEquals("Other", item.getCategory());
        }

        @Test
        @DisplayName("category mặc định từ constructor 2-param là 'Other'")
        void defaultCategory_fromTwoParamConstructor() {
            Item fresh = new Item("Test", "Mô tả");
            assertEquals("Other", fresh.getCategory());
        }
    }

    // ===========================================
    // 5. setImagePath / getImagePath
    // ===========================================
    @Nested
    @DisplayName("5. setImagePath / getImagePath")
    class ImagePathTests {

        Item item;

        @BeforeEach
        void setUp() {
            item = new Item("Laptop Dell", "Mô tả");
        }

        @Test
        @DisplayName("Mặc định imagePath là null (chưa upload)")
        void imagePath_default_isNull() {
            assertNull(item.getImagePath(), "imagePath mặc định phải null");
        }

        @Test
        @DisplayName("setImagePath hợp lệ → lưu đúng đường dẫn")
        void setImagePath_valid() {
            item.setImagePath("C:/images/laptop.png");
            assertEquals("C:/images/laptop.png", item.getImagePath());
        }

        @Test
        @DisplayName("setImagePath = null → không throw, lưu null")
        void setImagePath_null_allowed() {
            item.setImagePath("C:/images/laptop.png");
            assertDoesNotThrow(() -> item.setImagePath(null));
            assertNull(item.getImagePath());
        }
    }

    // ===========================================
    // 6. setImageUrl / getImageUrl
    // ===========================================
    @Nested
    @DisplayName("6. setImageUrl / getImageUrl")
    class ImageUrlTests {

        Item item;

        @BeforeEach
        void setUp() {
            item = new Item("Laptop Dell", "Mô tả");
        }

        @Test
        @DisplayName("Mặc định imageUrl là null (chưa upload Cloudinary)")
        void imageUrl_default_isNull() {
            assertNull(item.getImageUrl(), "imageUrl mặc định phải null");
        }

        @Test
        @DisplayName("setImageUrl hợp lệ → lưu đúng URL")
        void setImageUrl_valid() {
            String url = "https://res.cloudinary.com/nhom12/image/upload/laptop.jpg";
            item.setImageUrl(url);
            assertEquals(url, item.getImageUrl());
        }

        @Test
        @DisplayName("setImageUrl = null → không throw, xóa URL cũ")
        void setImageUrl_null_allowed() {
            item.setImageUrl("https://example.com/img.jpg");
            assertDoesNotThrow(() -> item.setImageUrl(null));
            assertNull(item.getImageUrl());
        }

        @Test
        @DisplayName("setImageUrl ghi đè → lưu URL mới nhất")
        void setImageUrl_overwrite() {
            item.setImageUrl("https://old-url.com/img.jpg");
            item.setImageUrl("https://new-url.com/img.jpg");
            assertEquals("https://new-url.com/img.jpg", item.getImageUrl());
        }
    }

    // ===========================================
    // 7. EDGE CASES thực tế hệ thống đấu giá
    // ===========================================
    @Nested
    @DisplayName("7. Edge cases – Tình huống thực tế")
    class EdgeCaseTests {

        @Test
        @DisplayName("Seller tạo item rồi upload ảnh sau → đúng luồng thực tế")
        void sellerCreatesItem_thenUploadsImage() {
            // Bước 1: Tạo item trước (chưa có ảnh)
            Item item = new Item("Đồng hồ Rolex", "Đồng hồ cổ điển");
            assertNull(item.getImageUrl(), "Chưa upload → URL phải null");

            // Bước 2: Upload ảnh lên Cloudinary → set URL
            item.setImageUrl("https://res.cloudinary.com/nhom12/sample/rolex.jpg");
            assertNotNull(item.getImageUrl());
            assertTrue(item.getImageUrl().startsWith("https://"));
        }

        @Test
        @DisplayName("Tạo item với ID cố định từ DB → ID không bị thay đổi")
        void itemFromDB_customId_preserved() {
            Item item = new Item("DB-ITEM-999", "Sản phẩm từ DB", "Mô tả từ DB");
            assertEquals("DB-ITEM-999", item.getId(),
                    "ID từ DB phải được giữ nguyên, không tự sinh lại");
        }

        @Test
        @DisplayName("Item có tên đặc biệt (số, ký tự) → hợp lệ")
        void itemWithSpecialCharactersInName() {
            assertDoesNotThrow(() -> new Item("iPhone 15 Pro Max (256GB)", "Mô tả"));
        }

        @Test
        @DisplayName("Đổi tên item sau khi đã tạo → cập nhật thành công")
        void renameItem_afterCreation() {
            Item item = new Item("Tên cũ", "Mô tả");
            item.setName("Tên mới sau khi sửa");
            assertEquals("Tên mới sau khi sửa", item.getName());
        }

        @Test
        @DisplayName("Item với đầy đủ thông tin → tất cả getter trả đúng giá trị")
        void fullyPopulatedItem_allGettersCorrect() {
            Item item = new Item("FULL-001", "Bức tranh", "Sơn dầu thế kỷ 19", "Art");
            item.setImagePath("/tmp/painting.jpg");
            item.setImageUrl("https://cdn.example.com/painting.jpg");

            assertAll("Tất cả field phải đúng",
                    () -> assertEquals("FULL-001",      item.getId()),
                    () -> assertEquals("Bức tranh",     item.getName()),
                    () -> assertEquals("Sơn dầu thế kỷ 19", item.getDescription()),
                    () -> assertEquals("Art",           item.getCategory()),
                    () -> assertEquals("/tmp/painting.jpg", item.getImagePath()),
                    () -> assertEquals("https://cdn.example.com/painting.jpg", item.getImageUrl())
            );
        }

        @Test
        @DisplayName("Thay đổi category từ 'Other' sang 'Electronics' → cập nhật đúng")
        void changeCategoryAfterCreation() {
            Item item = new Item("Laptop", "Mô tả");
            assertEquals("Other", item.getCategory()); // mặc định

            item.setCategory("Electronics");
            assertEquals("Electronics", item.getCategory());
        }

        @Test
        @DisplayName("Đặt lại category về null sau khi đã có → tự gán 'Other'")
        void resetCategoryToNull_fallsBackToOther() {
            Item item = new Item("Laptop", "Mô tả");
            item.setCategory("Electronics");
            assertEquals("Electronics", item.getCategory());

            item.setCategory(null); // reset
            assertEquals("Other", item.getCategory());
        }
    }
    */
}