package com.auction.common.model.auctions;

import com.auction.common.model.items.Item;
import com.auction.common.model.items.ItemFactory;
import com.auction.common.model.users.Bidder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class AuctionTest {

    private Item item;
    private Bidder alice;
    private Bidder bob;
    private LocalDateTime baseStart;
    private LocalDateTime baseEnd;

    @BeforeEach
    void setUp() {
        item = ItemFactory.createNewItem("ELECTRONICS", "Laptop Pro", "M3 Max");
        alice = new Bidder("1", "alice", "pass", 10_000_000L);
        bob = new Bidder("2", "bob", "pass", 10_000_000L);
        baseStart = LocalDateTime.of(2026, 12, 1, 10, 0);
        baseEnd = LocalDateTime.of(2026, 12, 1, 12, 0);
    }

    @Test
    @DisplayName("Constructor kiểm tra tham số đầu vào hợp lệ")
    void constructor_validatesInputs() {
        assertThrows(IllegalArgumentException.class, () -> new Auction(null, 100_000, baseStart, baseEnd));
        assertThrows(IllegalArgumentException.class, () -> new Auction(item, -1, baseStart, baseEnd));
        assertThrows(IllegalArgumentException.class, () -> new Auction(item, 100_000, -10, baseStart, baseEnd));
        assertThrows(IllegalArgumentException.class, () -> new Auction(item, 100_000, baseEnd, baseStart));

        Auction auction = new Auction(item, 100_000, 10_000, baseStart, baseEnd);
        assertEquals(AuctionStatus.OPEN, auction.getStatus());
        assertEquals(100_000, auction.getCurrentHighestBid(), 0.001);
        assertEquals(110_000, auction.getMinimumNextBid(), 0.001);
        assertFalse(auction.hasWinner());
    }

    @Test
    @DisplayName("placeBid chuyển OPEN sang RUNNING, kiểm tra bước giá và lưu lịch sử")
    void placeBid_validatesMinimumStepAndRecordsHistory() {
        Auction auction = new Auction(item, 100_000, 20_000, baseStart, baseEnd);

        assertThrows(IllegalArgumentException.class,
                () -> auction.placeBid(alice, 119_999, baseStart.plusMinutes(5)));
        assertThrows(IllegalStateException.class,
                () -> auction.placeBid(alice, 120_000, baseStart.minusMinutes(1)));

        auction.placeBid(alice, 120_000, baseStart.plusMinutes(10));
        assertEquals(AuctionStatus.RUNNING, auction.getStatus());
        assertEquals(120_000, auction.getCurrentHighestBid(), 0.001);
        assertSame(alice, auction.getLeadingBidder());
        assertTrue(auction.hasWinner());

        auction.placeBid(bob, 150_000, baseStart.plusMinutes(20));
        assertEquals(150_000, auction.getCurrentHighestBid(), 0.001);
        assertSame(bob, auction.getLeadingBidder());
        assertEquals(2, auction.getBidHistory().size());
    }

    @Test
    @DisplayName("placeBid sau endTime tự đóng phiên sang FINISHED và ném IllegalStateException")
    void placeBid_afterEndTimeTransitionsToFinished() {
        Auction auction = new Auction(item, 100_000, 10_000, baseStart, baseEnd);

        assertThrows(IllegalStateException.class,
                () -> auction.placeBid(alice, 150_000, baseEnd));
        assertEquals(AuctionStatus.FINISHED, auction.getStatus());
    }

    @Test
    @DisplayName("Vòng đời startAuction -> finishIfExpired -> markAsPaid hoạt động đúng quy tắc")
    void lifecycle_startFinishAndMarkPaid() {
        Auction auction = new Auction(item, 100_000, 10_000, baseStart, baseEnd);

        assertThrows(IllegalStateException.class, () -> auction.startAuction(baseStart.minusSeconds(1)));
        auction.startAuction(baseStart);
        assertEquals(AuctionStatus.RUNNING, auction.getStatus());

        assertThrows(IllegalStateException.class, () -> auction.closeAuction(baseStart.plusMinutes(30)));
        assertThrows(IllegalStateException.class, auction::markAsPaid);

        auction.placeBid(alice, 120_000, baseStart.plusMinutes(30));
        assertFalse(auction.finishIfExpired(baseEnd.minusMinutes(1)));
        assertTrue(auction.finishIfExpired(baseEnd));
        assertEquals(AuctionStatus.FINISHED, auction.getStatus());

        auction.markAsPaid();
        assertEquals(AuctionStatus.PAID, auction.getStatus());
    }

    @Test
    @DisplayName("cancelAuction, forceClose và extendEndTime tuân thủ ràng buộc trạng thái")
    void cancelForceCloseAndExtend_enforceStateConstraints() {
        Auction auction = new Auction(item, 100_000, 10_000, baseStart, baseEnd);

        auction.extendEndTime(baseEnd.plusMinutes(5));
        assertEquals(baseEnd.plusMinutes(5), auction.getEndTime());
        assertThrows(IllegalArgumentException.class, () -> auction.extendEndTime(baseEnd));

        auction.cancelAuction();
        assertEquals(AuctionStatus.CANCELED, auction.getStatus());
        assertThrows(IllegalStateException.class, () -> auction.placeBid(alice, 120_000, baseStart.plusMinutes(1)));
        assertThrows(IllegalStateException.class, () -> auction.closeAuction(baseEnd.plusHours(1), true));
    }
}

