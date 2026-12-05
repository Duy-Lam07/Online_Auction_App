package com.auction.common.model;

import com.auction.common.model.items.Art;
import com.auction.common.model.items.Electronics;
import com.auction.common.model.items.Item;
import com.auction.common.model.items.ItemFactory;
import com.auction.common.model.items.Vehicle;
import com.auction.common.model.users.Admin;
import com.auction.common.model.users.Bidder;
import com.auction.common.model.users.Role;
import com.auction.common.model.users.Seller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModelFactoriesTest {

    @Test
    @DisplayName("ItemFactory chuẩn hóa danh mục và tạo đúng lớp con Electronics, Art, Vehicle")
    void itemFactory_createsExpectedSubclassesAndNormalizesFields() {
        assertEquals("ELECTRONICS", ItemFactory.normalizeCategory("electronic"));
        assertEquals("ART", ItemFactory.normalizeCategory(" arts "));
        assertEquals("VEHICLE", ItemFactory.normalizeCategory("Vehicle"));
        assertEquals("OTHER", ItemFactory.normalizeCategory("  "));

        Item electronics = ItemFactory.createNewItem("electronic", "Tai nghe", "Chống ồn", "Sony", 12);
        assertInstanceOf(Electronics.class, electronics);
        assertEquals("Tai nghe", electronics.getName());
        assertEquals("Chống ồn", electronics.getDescription());
        assertEquals("ELECTRONICS", electronics.getCategory());
        assertEquals("Sony", ((Electronics) electronics).getBrand());
        assertEquals(12, ((Electronics) electronics).getWarrantyMonths());

        Item art = ItemFactory.createNewItem("ART", "Tranh lụa", "Sáng tác 1990", "Nguyễn A", 1990);
        assertInstanceOf(Art.class, art);
        assertEquals("Tranh lụa", art.getName());
        assertEquals("ART", art.getCategory());
        assertEquals("Nguyễn A", ((Art) art).getArtist());

        Item vehicle = ItemFactory.createNewItem("VEHICLE", "Xe máy cổ", "Nguyên bản", 1985, 12000.0);
        assertInstanceOf(Vehicle.class, vehicle);
        assertEquals("Xe máy cổ", vehicle.getName());
        assertEquals("VEHICLE", vehicle.getCategory());
        assertEquals(1985, ((Vehicle) vehicle).getModelYear());
    }

    @Test
    @DisplayName("User các vai trò Bidder/Seller/Admin xử lý đúng Role, ví và cờ dirty")
    void users_manageRolesWalletAndDirtyFlag() {
        Bidder bidder = new Bidder("10", "dat", "123", 500_000L, -100L);
        assertEquals(Role.BIDDER, bidder.getRoleDescription());
        assertEquals("BIDDER", bidder.getRole());
        assertEquals(0L, bidder.getUnvailableBalance());
        assertFalse(bidder.isDirty());

        bidder.loadWallet(700_000L, 150_000L);
        assertEquals(700_000L, bidder.getBalance());
        assertEquals(150_000L, bidder.getUnvailableBalance());
        assertFalse(bidder.isDirty());

        bidder.setBalance(800_000L);
        assertTrue(bidder.isDirty());
        bidder.markClean();
        assertFalse(bidder.isDirty());

        Seller seller = new Seller("11", "seller1", "123", 0L);
        Admin admin = new Admin("1", "admin", "admin123", 0L);
        assertEquals(Role.SELLER, seller.getRoleDescription());
        assertEquals(Role.ADMIN, admin.getRoleDescription());
    }
}

