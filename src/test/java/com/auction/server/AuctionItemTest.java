package com.auction.server;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuctionItemTest {

    @Test
    @DisplayName("Constructor khởi tạo đầy đủ ID, tên vật phẩm và giá hiện tại")
    void constructor_initializesAllFieldsCorrectly() {
        AuctionItem item = new AuctionItem(101, "Laptop Gaming", 15_500_000.0);

        assertEquals(101, item.getID());
        assertEquals("Laptop Gaming", item.getName());
        assertEquals(15_500_000.0, item.getCurBid(), 0.001);
    }

    @Test
    @DisplayName("Xử lý đúng các giá trị biên như giá bằng 0, tên rỗng hoặc null")
    void constructor_handlesBoundaryAndNullValues() {
        AuctionItem zeroBidItem = new AuctionItem(0, "", 0.0);
        assertEquals(0, zeroBidItem.getID());
        assertEquals("", zeroBidItem.getName());
        assertEquals(0.0, zeroBidItem.getCurBid(), 0.001);

        AuctionItem nullNameItem = new AuctionItem(-1, null, 250_000.5);
        assertEquals(-1, nullNameItem.getID());
        assertNull(nullNameItem.getName());
        assertEquals(250_000.5, nullNameItem.getCurBid(), 0.001);
    }

    @Test
    @DisplayName("Các đối tượng AuctionItem độc lập trạng thái với nhau")
    void multipleInstances_maintainIndependentState() {
        AuctionItem item1 = new AuctionItem(1, "Đồng hồ cơ", 5_000_000.0);
        AuctionItem item2 = new AuctionItem(2, "Máy ảnh", 8_200_000.0);

        assertNotEquals(item1.getID(), item2.getID());
        assertEquals("Đồng hồ cơ", item1.getName());
        assertEquals("Máy ảnh", item2.getName());
        assertEquals(5_000_000.0, item1.getCurBid(), 0.001);
        assertEquals(8_200_000.0, item2.getCurBid(), 0.001);
    }
}