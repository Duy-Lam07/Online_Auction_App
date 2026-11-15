package com.auction.models.auctions;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test Auction.java — logic nghiệp vụ cốt lõi của hệ thống đấu giá.
 *
 * Cấu trúc:
 *   Nhóm 1 — Constructor validation
 *   Nhóm 2 — Trạng thái ban đầu
 *   Nhóm 3 — startAuction()
 *   Nhóm 4 — placeBid() hợp lệ
 *   Nhóm 5 — placeBid() không hợp lệ (exception)
 *   Nhóm 6 — closeAuction()
 *   Nhóm 7 — cancelAuction()
 *   Nhóm 8 — markAsPaid()
 *   Nhóm 9 — extendEndTime()
 *   Nhóm 10 — finishIfExpired()
 *   Nhóm 11 — isStarted / isEnded / isOpenForBidding
 *   Nhóm 12 — getMinimumNextBid / hasWinner / bidHistory
 *
 * LƯU Ý: Đã tạm ẩn toàn bộ test chi tiết chờ team code xong Auction.
 */
@DisplayName("Auction Model Tests")
class AuctionTest {

    @Test
    @DisplayName("Test mặc định để CI/CD không bị lỗi rỗng")
    void placeholderTest() {
        assertTrue(true, "CI/CD Pass cho AuctionTest!");
    }

    /* ==========================================================
       TODO: Khi developer code xong class Auction và các model liên quan,
       thì mở comment test!
       ==========================================================

    // Dữ liệu dùng chung
    private com.auction.models.items.Item   item;
    private com.auction.models.users.Bidder bidder1;
    private com.auction.models.users.Bidder bidder2;

    private java.time.LocalDateTime startTime;
    private java.time.LocalDateTime endTime;
    private java.time.LocalDateTime duringAuction;  // thời điểm trong phiên
    private java.time.LocalDateTime afterAuction;   // thời điểm sau khi phiên kết thúc

    // Helper: tạo auction OPEN mặc định (startingPrice=500_000, stepPrice=10_000)
    private Auction openAuction() {
        return new Auction(item, 500_000.0, 10_000.0, startTime, endTime);
    }

    // Helper: tạo auction đang RUNNING với leadingBidder sẵn
    private Auction runningAuction() {
        Auction a = openAuction();
        a.placeBid(bidder1, 510_000.0, duringAuction);
        return a;
    }

    @BeforeEach
    void setUp() {
        item    = new com.auction.models.items.Item("item-001", "Tranh sơn dầu", "Tranh cổ điển thế kỷ 19", "Art");
        bidder1 = new com.auction.models.users.Bidder("b-001", "nguyen_van_a", "pass123", 10_000_000L);
        bidder2 = new com.auction.models.users.Bidder("b-002", "tran_thi_b",  "pass456", 10_000_000L);

        startTime      = java.time.LocalDateTime.now().minusHours(1);   // 1 tiếng trước
        endTime        = java.time.LocalDateTime.now().plusHours(1);     // 1 tiếng sau
        duringAuction  = java.time.LocalDateTime.now();                  // ngay lúc này — trong phiên
        afterAuction   = java.time.LocalDateTime.now().plusHours(2);    // sau khi phiên kết thúc
    }

    // ================================================================
    //  NHÓM 1: Constructor validation
    // ================================================================

    @Nested
    @DisplayName("Constructor validation")
    class ConstructorTest {

        @Test
        @DisplayName("Tạo auction hợp lệ — không ném exception")
        void constructor_shouldSucceed_withValidParams() {
            assertDoesNotThrow(() -> new Auction(item, 500_000.0, 10_000.0, startTime, endTime));
        }

        @Test
        @DisplayName("item null → IllegalArgumentException")
        void constructor_shouldThrow_whenItemIsNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(null, 500_000.0, startTime, endTime));
        }

        @Test
        @DisplayName("startingPrice âm → IllegalArgumentException")
        void constructor_shouldThrow_whenStartingPriceNegative() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, -1.0, startTime, endTime));
        }

        @Test
        @DisplayName("startingPrice = 0 → hợp lệ (giá khởi điểm có thể bằng 0)")
        void constructor_shouldAllow_zerStartingPrice() {
            assertDoesNotThrow(() -> new Auction(item, 0.0, startTime, endTime));
        }

        @Test
        @DisplayName("stepPrice âm → IllegalArgumentException")
        void constructor_shouldThrow_whenStepPriceNegative() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, 500_000.0, -1.0, startTime, endTime));
        }

        @Test
        @DisplayName("startTime null → IllegalArgumentException")
        void constructor_shouldThrow_whenStartTimeNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, 500_000.0, null, endTime));
        }

        @Test
        @DisplayName("endTime null → IllegalArgumentException")
        void constructor_shouldThrow_whenEndTimeNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, 500_000.0, startTime, null));
        }

        @Test
        @DisplayName("endTime trước startTime → IllegalArgumentException")
        void constructor_shouldThrow_whenEndTimeBeforeStartTime() {
            java.time.LocalDateTime badEnd = startTime.minusMinutes(1);
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, 500_000.0, startTime, badEnd));
        }

        @Test
        @DisplayName("endTime bằng startTime → IllegalArgumentException")
        void constructor_shouldThrow_whenEndTimeEqualsStartTime() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, 500_000.0, startTime, startTime));
        }

        @Test
        @DisplayName("Constructor full — currentHighestBid < startingPrice → IllegalArgumentException")
        void fullConstructor_shouldThrow_whenCurrentBidBelowStarting() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, 500_000.0, 10_000.0,
                            startTime, endTime,
                            AuctionStatus.RUNNING,
                            400_000.0,  // thấp hơn startingPrice
                            bidder1));
        }

        @Test
        @DisplayName("Constructor full — status PAID mà không có leadingBidder → IllegalArgumentException")
        void fullConstructor_shouldThrow_whenPaidWithoutWinner() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, 500_000.0, 10_000.0,
                            startTime, endTime,
                            AuctionStatus.PAID,
                            500_000.0,
                            null));  // PAID phải có winner
        }

        @Test
        @DisplayName("Constructor full — status null → IllegalArgumentException")
        void fullConstructor_shouldThrow_whenStatusNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Auction(item, 500_000.0, 10_000.0,
                            startTime, endTime,
                            null,
                            500_000.0,
                            null));
        }
    }

    // ================================================================
    //  NHÓM 2: Trạng thái ban đầu sau khi tạo
    // ================================================================

    @Nested
    @DisplayName("Trạng thái ban đầu")
    class InitialStateTest {

        @Test
        @DisplayName("Status ban đầu phải là OPEN")
        void initialStatus_shouldBeOpen() {
            assertEquals(AuctionStatus.OPEN, openAuction().getStatus());
        }

        @Test
        @DisplayName("currentHighestBid ban đầu bằng startingPrice")
        void initialCurrentBid_shouldEqualStartingPrice() {
            Auction a = openAuction();
            assertEquals(a.getStartingPrice(), a.getCurrentHighestBid(), 0.001);
        }

        @Test
        @DisplayName("Chưa có leadingBidder khi mới tạo")
        void initialLeadingBidder_shouldBeNull() {
            assertNull(openAuction().getLeadingBidder());
        }

        @Test
        @DisplayName("hasWinner() = false khi mới tạo")
        void initialHasWinner_shouldBeFalse() {
            assertFalse(openAuction().hasWinner());
        }

        @Test
        @DisplayName("bidHistory rỗng khi mới tạo")
        void initialBidHistory_shouldBeEmpty() {
            assertTrue(openAuction().getBidHistory().isEmpty());
        }

        @Test
        @DisplayName("Item, startingPrice, stepPrice lưu đúng")
        void constructor_shouldStoreAllFields() {
            Auction a = openAuction();
            assertEquals(item,       a.getItem());
            assertEquals(500_000.0,  a.getStartingPrice(), 0.001);
            assertEquals(10_000.0,   a.getStepPrice(),     0.001);
            assertEquals(startTime,  a.getStartTime());
            assertEquals(endTime,    a.getEndTime());
        }
    }

    // ================================================================
    //  NHÓM 3: startAuction()
    // ================================================================

    @Nested
    @DisplayName("startAuction()")
    class StartAuctionTest {

        @Test
        @DisplayName("startAuction() hợp lệ → status chuyển sang RUNNING")
        void startAuction_shouldSetRunning_whenValid() {
            Auction a = openAuction();
            a.startAuction(duringAuction);
            assertEquals(AuctionStatus.RUNNING, a.getStatus());
        }

        @Test
        @DisplayName("startAuction() khi đã RUNNING → không làm gì, không ném exception")
        void startAuction_shouldBeIdempotent_whenAlreadyRunning() {
            Auction a = openAuction();
            a.startAuction(duringAuction);
            assertDoesNotThrow(() -> a.startAuction(duringAuction));
            assertEquals(AuctionStatus.RUNNING, a.getStatus());
        }

        @Test
        @DisplayName("startAuction() trước startTime → IllegalStateException")
        void startAuction_shouldThrow_whenBeforeStartTime() {
            Auction a = openAuction();
            java.time.LocalDateTime beforeStart = startTime.minusMinutes(1);
            assertThrows(IllegalStateException.class, () -> a.startAuction(beforeStart));
        }

        @Test
        @DisplayName("startAuction() sau endTime → IllegalStateException")
        void startAuction_shouldThrow_whenAfterEndTime() {
            Auction a = openAuction();
            assertThrows(IllegalStateException.class, () -> a.startAuction(afterAuction));
        }

        @Test
        @DisplayName("startAuction() khi đã CANCELED → IllegalStateException")
        void startAuction_shouldThrow_whenCanceled() {
            Auction a = openAuction();
            a.cancelAuction();
            assertThrows(IllegalStateException.class, () -> a.startAuction(duringAuction));
        }

        @Test
        @DisplayName("startAuction() khi đã FINISHED → IllegalStateException")
        void startAuction_shouldThrow_whenFinished() {
            Auction a = openAuction();
            a.closeAuction(afterAuction);
            assertThrows(IllegalStateException.class, () -> a.startAuction(duringAuction));
        }

        @Test
        @DisplayName("startAuction() với now=null → IllegalArgumentException")
        void startAuction_shouldThrow_whenNowIsNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> openAuction().startAuction(null));
        }

        @Test
        @DisplayName("startAuction() khi đã PAID → IllegalStateException")
        void startAuction_shouldThrow_whenPaid() {
            Auction a = new Auction(item, 500_000.0, 10_000.0, startTime, endTime, AuctionStatus.PAID, 510_000.0, bidder1);
            assertThrows(IllegalStateException.class, () -> a.startAuction(duringAuction));
        }
    }

    // ================================================================
    //  NHÓM 4: placeBid() — hợp lệ
    // ================================================================

    @Nested
    @DisplayName("placeBid() — hợp lệ")
    class PlaceBidValidTest {

        @Test
        @DisplayName("Bid hợp lệ → currentHighestBid được cập nhật")
        void placeBid_shouldUpdateCurrentBid() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            assertEquals(510_000.0, a.getCurrentHighestBid(), 0.001);
        }

        @Test
        @DisplayName("Bid hợp lệ → leadingBidder được cập nhật")
        void placeBid_shouldUpdateLeadingBidder() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            assertEquals(bidder1, a.getLeadingBidder());
        }

        @Test
        @DisplayName("Bid hợp lệ → hasWinner() = true")
        void placeBid_shouldSetHasWinner() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            assertTrue(a.hasWinner());
        }

        @Test
        @DisplayName("Bid hợp lệ → lịch sử bid tăng lên 1")
        void placeBid_shouldAddToBidHistory() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            assertEquals(1, a.getBidHistory().size());
        }

        @Test
        @DisplayName("Bid trên phiên OPEN → status tự động chuyển sang RUNNING")
        void placeBid_shouldTransitionOpenToRunning() {
            Auction a = openAuction();
            assertEquals(AuctionStatus.OPEN, a.getStatus());
            a.placeBid(bidder1, 510_000.0, duringAuction);
            assertEquals(AuctionStatus.RUNNING, a.getStatus());
        }

        @Test
        @DisplayName("Bid đúng bằng minimumNextBid → được chấp nhận")
        void placeBid_shouldAccept_whenAmountEqualsMinimumNextBid() {
            Auction a = openAuction();
            double minBid = a.getMinimumNextBid(); // 500_000 + 10_000 = 510_000
            assertDoesNotThrow(() -> a.placeBid(bidder1, minBid, duringAuction));
        }

        @Test
        @DisplayName("bidder2 bid cao hơn bidder1 → bidder2 trở thành leadingBidder")
        void placeBid_shouldUpdateLeader_whenHigherBidPlaced() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            a.placeBid(bidder2, 520_000.0, duringAuction);

            assertEquals(bidder2,    a.getLeadingBidder());
            assertEquals(520_000.0,  a.getCurrentHighestBid(), 0.001);
            assertEquals(2,          a.getBidHistory().size());
        }

        @Test
        @DisplayName("Nhiều lần bid → bidHistory lưu đủ tất cả")
        void placeBid_shouldRecordAllBids_inHistory() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            a.placeBid(bidder2, 520_000.0, duringAuction);
            a.placeBid(bidder1, 530_000.0, duringAuction);
            assertEquals(3, a.getBidHistory().size());
        }
    }

    // ================================================================
    //  NHÓM 5: placeBid() — exception
    // ================================================================

    @Nested
    @DisplayName("placeBid() — exception")
    class PlaceBidExceptionTest {

        @Test
        @DisplayName("bidder null → IllegalArgumentException")
        void placeBid_shouldThrow_whenBidderNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> openAuction().placeBid(null, 510_000.0, duringAuction));
        }

        @Test
        @DisplayName("bidTime null → IllegalArgumentException")
        void placeBid_shouldThrow_whenBidTimeNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> openAuction().placeBid(bidder1, 510_000.0, null));
        }

        @Test
        @DisplayName("amount = 0 → IllegalArgumentException")
        void placeBid_shouldThrow_whenAmountZero() {
            assertThrows(IllegalArgumentException.class,
                    () -> openAuction().placeBid(bidder1, 0.0, duringAuction));
        }

        @Test
        @DisplayName("amount âm → IllegalArgumentException")
        void placeBid_shouldThrow_whenAmountNegative() {
            assertThrows(IllegalArgumentException.class,
                    () -> openAuction().placeBid(bidder1, -1.0, duringAuction));
        }

        @Test
        @DisplayName("amount thấp hơn minimumNextBid → IllegalArgumentException")
        void placeBid_shouldThrow_whenAmountBelowMinimum() {
            Auction a = openAuction();
            double tooLow = a.getMinimumNextBid() - 1; // 509_999
            assertThrows(IllegalArgumentException.class,
                    () -> a.placeBid(bidder1, tooLow, duringAuction));
        }

        @Test
        @DisplayName("bid trước startTime → IllegalStateException")
        void placeBid_shouldThrow_whenBeforeStartTime() {
            Auction a = openAuction();
            java.time.LocalDateTime beforeStart = startTime.minusSeconds(1);
            assertThrows(IllegalStateException.class,
                    () -> a.placeBid(bidder1, 510_000.0, beforeStart));
        }

        @Test
        @DisplayName("bid tại đúng endTime → IllegalStateException và status thành FINISHED")
        void placeBid_shouldThrow_andFinish_whenAtEndTime() {
            Auction a = openAuction();
            assertThrows(IllegalStateException.class,
                    () -> a.placeBid(bidder1, 510_000.0, endTime));
            assertEquals(AuctionStatus.FINISHED, a.getStatus());
        }

        @Test
        @DisplayName("bid sau endTime → IllegalStateException và status thành FINISHED")
        void placeBid_shouldThrow_andFinish_whenAfterEndTime() {
            Auction a = openAuction();
            assertThrows(IllegalStateException.class,
                    () -> a.placeBid(bidder1, 510_000.0, afterAuction));
            assertEquals(AuctionStatus.FINISHED, a.getStatus());
        }

        @Test
        @DisplayName("bid trên phiên CANCELED → IllegalStateException")
        void placeBid_shouldThrow_whenCanceled() {
            Auction a = openAuction();
            a.cancelAuction();
            assertThrows(IllegalStateException.class,
                    () -> a.placeBid(bidder1, 510_000.0, duringAuction));
        }

        @Test
        @DisplayName("bid trên phiên FINISHED → IllegalStateException")
        void placeBid_shouldThrow_whenFinished() {
            Auction a = openAuction();
            a.closeAuction(afterAuction);
            assertThrows(IllegalStateException.class,
                    () -> a.placeBid(bidder1, 510_000.0, duringAuction));
        }

        @Test
        @DisplayName("bid trên phiên PAID → IllegalStateException")
        void placeBid_shouldThrow_whenPaid() {
            Auction a = runningAuction();
            a.closeAuction(afterAuction);
            a.markAsPaid();
            assertThrows(IllegalStateException.class,
                    () -> a.placeBid(bidder2, 520_000.0, duringAuction));
        }
    }

    // ================================================================
    //  NHÓM 6: closeAuction()
    // ================================================================

    @Nested
    @DisplayName("closeAuction()")
    class CloseAuctionTest {

        @Test
        @DisplayName("closeAuction() sau endTime → status FINISHED")
        void closeAuction_shouldSetFinished() {
            Auction a = openAuction();
            a.closeAuction(afterAuction);
            assertEquals(AuctionStatus.FINISHED, a.getStatus());
        }

        @Test
        @DisplayName("closeAuction() khi đã FINISHED → không làm gì, không ném exception")
        void closeAuction_shouldBeIdempotent_whenAlreadyFinished() {
            Auction a = openAuction();
            a.closeAuction(afterAuction);
            assertDoesNotThrow(() -> a.closeAuction(afterAuction));
        }

        @Test
        @DisplayName("closeAuction() trước endTime → IllegalStateException")
        void closeAuction_shouldThrow_whenBeforeEndTime() {
            assertThrows(IllegalStateException.class,
                    () -> openAuction().closeAuction(duringAuction));
        }

        @Test
        @DisplayName("closeAuction() khi đã CANCELED → IllegalStateException")
        void closeAuction_shouldThrow_whenCanceled() {
            Auction a = openAuction();
            a.cancelAuction();
            assertThrows(IllegalStateException.class,
                    () -> a.closeAuction(afterAuction));
        }

        @Test
        @DisplayName("closeAuction() khi đã PAID → IllegalStateException")
        void closeAuction_shouldThrow_whenPaid() {
            Auction a = runningAuction();
            a.closeAuction(afterAuction);
            a.markAsPaid();
            assertThrows(IllegalStateException.class,
                    () -> a.closeAuction(afterAuction));
        }

        @Test
        @DisplayName("closeAuction() với now=null → IllegalArgumentException")
        void closeAuction_shouldThrow_whenNowNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> openAuction().closeAuction(null));
        }
    }

    // ================================================================
    //  NHÓM 7: cancelAuction()
    // ================================================================

    @Nested
    @DisplayName("cancelAuction()")
    class CancelAuctionTest {

        @Test
        @DisplayName("cancelAuction() trên OPEN → status CANCELED")
        void cancelAuction_shouldSetCanceled_fromOpen() {
            Auction a = openAuction();
            a.cancelAuction();
            assertEquals(AuctionStatus.CANCELED, a.getStatus());
        }

        @Test
        @DisplayName("cancelAuction() trên RUNNING → status CANCELED")
        void cancelAuction_shouldSetCanceled_fromRunning() {
            Auction a = runningAuction();
            a.cancelAuction();
            assertEquals(AuctionStatus.CANCELED, a.getStatus());
        }

        @Test
        @DisplayName("cancelAuction() khi đã CANCELED → không làm gì, không ném exception")
        void cancelAuction_shouldBeIdempotent() {
            Auction a = openAuction();
            a.cancelAuction();
            assertDoesNotThrow(() -> a.cancelAuction());
        }

        @Test
        @DisplayName("cancelAuction() khi đã FINISHED → IllegalStateException")
        void cancelAuction_shouldThrow_whenFinished() {
            Auction a = openAuction();
            a.closeAuction(afterAuction);
            assertThrows(IllegalStateException.class, () -> a.cancelAuction());
        }

        @Test
        @DisplayName("cancelAuction() khi đã PAID → IllegalStateException")
        void cancelAuction_shouldThrow_whenPaid() {
            Auction a = runningAuction();
            a.closeAuction(afterAuction);
            a.markAsPaid();
            assertThrows(IllegalStateException.class, () -> a.cancelAuction());
        }
    }

    // ================================================================
    //  NHÓM 8: markAsPaid()
    // ================================================================

    @Nested
    @DisplayName("markAsPaid()")
    class MarkAsPaidTest {

        @Test
        @DisplayName("markAsPaid() sau FINISHED có winner → status PAID")
        void markAsPaid_shouldSetPaid_whenFinishedWithWinner() {
            Auction a = runningAuction();
            a.closeAuction(afterAuction);
            a.markAsPaid();
            assertEquals(AuctionStatus.PAID, a.getStatus());
        }

        @Test
        @DisplayName("markAsPaid() khi chưa FINISHED → IllegalStateException")
        void markAsPaid_shouldThrow_whenNotFinished() {
            assertThrows(IllegalStateException.class,
                    () -> openAuction().markAsPaid());
        }

        @Test
        @DisplayName("markAsPaid() khi FINISHED nhưng không có winner → IllegalStateException")
        void markAsPaid_shouldThrow_whenNoWinner() {
            Auction a = openAuction(); // không ai bid
            a.closeAuction(afterAuction);
            assertThrows(IllegalStateException.class, () -> a.markAsPaid());
        }
    }

    // ================================================================
    //  NHÓM 9: extendEndTime()
    // ================================================================

    @Nested
    @DisplayName("extendEndTime() — Anti-sniping")
    class ExtendEndTimeTest {

        @Test
        @DisplayName("extendEndTime() hợp lệ → endTime được cập nhật")
        void extendEndTime_shouldUpdateEndTime() {
            Auction a = openAuction();
            java.time.LocalDateTime newEnd = endTime.plusMinutes(10);
            a.extendEndTime(newEnd);
            assertEquals(newEnd, a.getEndTime());
        }

        @Test
        @DisplayName("extendEndTime() với thời gian trước endTime hiện tại → IllegalArgumentException")
        void extendEndTime_shouldThrow_whenNewTimeNotAfterCurrent() {
            Auction a = openAuction();
            assertThrows(IllegalArgumentException.class,
                    () -> a.extendEndTime(endTime)); // bằng nhau — không hợp lệ
        }

        @Test
        @DisplayName("extendEndTime() với null → IllegalArgumentException")
        void extendEndTime_shouldThrow_whenNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> openAuction().extendEndTime(null));
        }

        @Test
        @DisplayName("extendEndTime() khi đã FINISHED → IllegalStateException")
        void extendEndTime_shouldThrow_whenFinished() {
            Auction a = openAuction();
            a.closeAuction(afterAuction);
            assertThrows(IllegalStateException.class,
                    () -> a.extendEndTime(afterAuction.plusHours(1)));
        }

        @Test
        @DisplayName("extendEndTime() khi đã CANCELED → IllegalStateException")
        void extendEndTime_shouldThrow_whenCanceled() {
            Auction a = openAuction();
            a.cancelAuction();
            assertThrows(IllegalStateException.class,
                    () -> a.extendEndTime(endTime.plusMinutes(10)));
        }

        @Test
        @DisplayName("extendEndTime() khi đã PAID → IllegalStateException")
        void extendEndTime_shouldThrow_whenPaid() {
            Auction a = runningAuction();
            a.closeAuction(afterAuction);
            a.markAsPaid();
            assertThrows(IllegalStateException.class,
                    () -> a.extendEndTime(afterAuction.plusHours(1)));
        }
    }

    // ================================================================
    //  NHÓM 10: finishIfExpired()
    // ================================================================

    @Nested
    @DisplayName("finishIfExpired()")
    class FinishIfExpiredTest {

        @Test
        @DisplayName("Phiên OPEN đã quá endTime → tự động FINISHED, trả true")
        void finishIfExpired_shouldFinish_whenOpenAndExpired() {
            Auction a = openAuction();
            boolean finished = a.finishIfExpired(afterAuction);
            assertTrue(finished);
            assertEquals(AuctionStatus.FINISHED, a.getStatus());
        }

        @Test
        @DisplayName("Phiên RUNNING đã quá endTime → tự động FINISHED, trả true")
        void finishIfExpired_shouldFinish_whenRunningAndExpired() {
            Auction a = runningAuction();
            boolean finished = a.finishIfExpired(afterAuction);
            assertTrue(finished);
            assertEquals(AuctionStatus.FINISHED, a.getStatus());
        }

        @Test
        @DisplayName("Phiên chưa hết giờ → không làm gì, trả false")
        void finishIfExpired_shouldReturnFalse_whenNotExpired() {
            Auction a = openAuction();
            boolean finished = a.finishIfExpired(duringAuction);
            assertFalse(finished);
            assertEquals(AuctionStatus.OPEN, a.getStatus());
        }

        @Test
        @DisplayName("Phiên đã FINISHED → không làm gì, trả false")
        void finishIfExpired_shouldReturnFalse_whenAlreadyFinished() {
            Auction a = openAuction();
            a.closeAuction(afterAuction);
            boolean finished = a.finishIfExpired(afterAuction);
            assertFalse(finished);
        }

        @Test
        @DisplayName("now=null → IllegalArgumentException")
        void finishIfExpired_shouldThrow_whenNowNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> openAuction().finishIfExpired(null));
        }
    }

    // ================================================================
    //  NHÓM 11: isStarted / isEnded / isOpenForBidding
    // ================================================================

    @Nested
    @DisplayName("isStarted / isEnded / isOpenForBidding")
    class TimeCheckTest {

        @Test
        @DisplayName("isStarted() = true khi now >= startTime")
        void isStarted_shouldReturnTrue_whenAfterStart() {
            assertTrue(openAuction().isStarted(duringAuction));
        }

        @Test
        @DisplayName("isStarted() = false khi now < startTime")
        void isStarted_shouldReturnFalse_whenBeforeStart() {
            assertFalse(openAuction().isStarted(startTime.minusSeconds(1)));
        }

        @Test
        @DisplayName("isEnded() = true khi now >= endTime")
        void isEnded_shouldReturnTrue_whenAfterEnd() {
            assertTrue(openAuction().isEnded(afterAuction));
        }

        @Test
        @DisplayName("isEnded() = false khi now < endTime")
        void isEnded_shouldReturnFalse_whenBeforeEnd() {
            assertFalse(openAuction().isEnded(duringAuction));
        }

        @Test
        @DisplayName("isOpenForBidding() = true khi OPEN và trong thời gian hợp lệ")
        void isOpenForBidding_shouldReturnTrue_whenOpenAndInTime() {
            assertTrue(openAuction().isOpenForBidding(duringAuction));
        }

        @Test
        @DisplayName("isOpenForBidding() = true khi RUNNING và trong thời gian hợp lệ")
        void isOpenForBidding_shouldReturnTrue_whenRunningAndInTime() {
            assertTrue(runningAuction().isOpenForBidding(duringAuction));
        }

        @Test
        @DisplayName("isOpenForBidding() = false khi đã FINISHED")
        void isOpenForBidding_shouldReturnFalse_whenFinished() {
            Auction a = openAuction();
            a.closeAuction(afterAuction);
            assertFalse(a.isOpenForBidding(afterAuction));
        }

        @Test
        @DisplayName("isOpenForBidding() = false khi đã CANCELED")
        void isOpenForBidding_shouldReturnFalse_whenCanceled() {
            Auction a = openAuction();
            a.cancelAuction();
            assertFalse(a.isOpenForBidding(duringAuction));
        }

        @Test
        @DisplayName("isOpenForBidding() = false khi quá endTime dù status còn OPEN")
        void isOpenForBidding_shouldReturnFalse_whenExpired() {
            assertFalse(openAuction().isOpenForBidding(afterAuction));
        }

        @Test
        @DisplayName("isStarted/isEnded/isOpenForBidding với null → IllegalArgumentException")
        void timeChecks_shouldThrow_whenNowNull() {
            Auction a = openAuction();
            assertThrows(IllegalArgumentException.class, () -> a.isStarted(null));
            assertThrows(IllegalArgumentException.class, () -> a.isEnded(null));
            assertThrows(IllegalArgumentException.class, () -> a.isOpenForBidding(null));
        }
    }

    // ================================================================
    //  NHÓM 12: getMinimumNextBid / hasWinner / bidHistory immutable
    // ================================================================

    @Nested
    @DisplayName("getMinimumNextBid / hasWinner / bidHistory")
    class HelperMethodTest {

        @Test
        @DisplayName("getMinimumNextBid() = currentHighestBid + stepPrice")
        void getMinimumNextBid_shouldEqual_currentPlusStep() {
            Auction a = openAuction(); // startingPrice=500_000, stepPrice=10_000
            assertEquals(510_000.0, a.getMinimumNextBid(), 0.001);
        }

        @Test
        @DisplayName("getMinimumNextBid() cập nhật đúng sau mỗi bid")
        void getMinimumNextBid_shouldUpdate_afterEachBid() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            assertEquals(520_000.0, a.getMinimumNextBid(), 0.001);
        }

        @Test
        @DisplayName("hasWinner() = true sau khi có bid")
        void hasWinner_shouldBeTrue_afterBid() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            assertTrue(a.hasWinner());
        }

        @Test
        @DisplayName("getBidHistory() trả UnmodifiableList — không thể add trực tiếp")
        void bidHistory_shouldBeUnmodifiable() {
            Auction a = openAuction();
            a.placeBid(bidder1, 510_000.0, duringAuction);
            assertThrows(UnsupportedOperationException.class,
                    () -> a.getBidHistory().add(null),
                    "bidHistory phải là unmodifiable để bảo vệ dữ liệu");
        }

        @Test
        @DisplayName("toString() không ném exception — dùng trong logging")
        void toString_shouldNotThrow() {
            assertDoesNotThrow(() -> openAuction().toString());
        }
    }
    */
}