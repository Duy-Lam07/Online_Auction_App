package com.auction.server.engine;

import org.junit.jupiter.api.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AuctionSession – Test suite")
class AuctionSessionTest {

    // ── Helper: Mock Observer bám sát interface AuctionObserver thực tế ──
    static class MockObserver implements AuctionObserver {
        final List<Double> receivedPrices    = new ArrayList<>();
        final List<String> receivedUsernames = new ArrayList<>();
        final List<String> receivedIds       = new ArrayList<>();
        final List<String> endedWinners      = new ArrayList<>();
        final List<String> endedWinnerIds    = new ArrayList<>();
        final List<Double> endedPrices       = new ArrayList<>();
        final List<Long>   extendedEndTimes  = new ArrayList<>();
        final List<String> receivedMessages  = new ArrayList<>();

        @Override
        public void onPriceUpdate(double newPrice, String leadingBidderUsername, String leadingBidderId) {
            receivedPrices.add(newPrice);
            receivedUsernames.add(leadingBidderUsername);
            receivedIds.add(leadingBidderId);
        }

        @Override
        public void onAuctionEnd(double finalPrice, String winnerUsername, String winnerId) {
            endedPrices.add(finalPrice);
            endedWinners.add(winnerUsername);
            endedWinnerIds.add(winnerId);
        }

        @Override
        public void onTimeExtended(long newEndTimeMillis) {
            extendedEndTimes.add(newEndTimeMillis);
        }

        @Override
        public void sendMessage(String message) {
            receivedMessages.add(message);
        }

        int updateCount() { return receivedPrices.size(); }
        double lastPrice() { return receivedPrices.get(receivedPrices.size() - 1); }
        String lastUsername() { return receivedUsernames.get(receivedUsernames.size() - 1); }
        boolean wasEnded() { return !endedWinners.isEmpty(); }
    }

    private AuctionSession session;
    private static final String SESSION_ID   = "session-001";
    private static final int    ITEM_ID      = 42;
    private static final double STARTING_BID = 100.0;
    private long defaultEndTimeMillis;

    @BeforeEach
    void setUp() {
        // Mặc định phiên còn 1 tiếng (không kích hoạt anti-sniping)
        defaultEndTimeMillis = System.currentTimeMillis() + (60 * 60 * 1000L);
        session = new AuctionSession(SESSION_ID, ITEM_ID, STARTING_BID, defaultEndTimeMillis);
    }

    // ===========================================
    // 1. CONSTRUCTOR & TRẠNG THÁI BAN ĐẦU
    // ===========================================
    @Nested
    @DisplayName("1. Constructor")
    class ConstructorTests {

        @Test
        @DisplayName("Khởi tạo đúng – sessionId, itemId, startingBid, endTimeMillis")
        void initialState() {
            assertEquals(SESSION_ID,           session.getSessionId());
            assertEquals(ITEM_ID,              session.getItemId());
            assertEquals(STARTING_BID,         session.getCurrentHighestBid(), 0.001);
            assertEquals(defaultEndTimeMillis, session.getEndTimeMillis());
            assertTrue(session.isRunning());
            assertFalse(session.isDirty());
        }

        @Test
        @DisplayName("leadingBidderId ban đầu là null")
        void initialLeadingBidderIdIsNull() {
            assertNull(session.getLeadingBidderId());
        }

        @Test
        @DisplayName("leadingBidderUsername ban đầu là 'NONE'")
        void initialLeadingBidderUsernameIsNone() {
            assertEquals("NONE", session.getLeadingBidderUsername());
        }
    }

    // ===========================================
    // 2. OBSERVER (REGISTER & UNREGISTER)
    // ===========================================
    @Nested
    @DisplayName("2. Observer Management")
    class ObserverTests {

        @Test
        @DisplayName("Đăng ký observer → nhận ngay snapshot giá khởi điểm và 'NONE'")
        void registerObserver_receivesImmediateSnapshot() {
            MockObserver obs = new MockObserver();
            session.registerObserver(obs);

            assertEquals(1, obs.updateCount());
            assertEquals(STARTING_BID, obs.lastPrice(), 0.001);
            assertEquals("NONE", obs.lastUsername());
            assertNull(obs.receivedIds.get(0));
        }

        @Test
        @DisplayName("Đăng ký sau khi có bid → nhận ngay snapshot giá và người dẫn đầu mới nhất")
        void registerAfterBid_receivesCurrentSnapshot() throws Exception {
            session.placeBid(200.0, "alice", "uid-1");

            MockObserver obs = new MockObserver();
            session.registerObserver(obs);

            assertEquals(200.0, obs.lastPrice(), 0.001);
            assertEquals("alice", obs.lastUsername());
            assertEquals("uid-1", obs.receivedIds.get(0));
        }

        @Test
        @DisplayName("Sau unregisterObserver → không nhận bất kỳ thông báo nào nữa")
        void unregister_stopsAllNotifications() throws Exception {
            MockObserver obs = new MockObserver();
            session.registerObserver(obs);
            session.unregisterObserver(obs);

            int countBefore = obs.updateCount();
            session.placeBid(200.0, "alice", "uid-1");
            session.broadcastMessage("Hello");
            session.closeAuction();

            assertEquals(countBefore, obs.updateCount());
            assertTrue(obs.receivedMessages.isEmpty());
            assertFalse(obs.wasEnded());
        }
    }

    // ===========================================
    // 3. PLACE BID (CƠ BẢN & VALIDATION)
    // ===========================================
    @Nested
    @DisplayName("3. placeBid – Nghiệp vụ cơ bản")
    class PlaceBidTests {

        @Test
        @DisplayName("Bid hợp lệ → cập nhật giá, username, id, dirty=true và trả về false (không gia hạn)")
        void validBid_updatesState() throws Exception {
            boolean extended = session.placeBid(150.0, "alice", "uid-1");

            assertFalse(extended);
            assertEquals(150.0, session.getCurrentHighestBid(), 0.001);
            assertEquals("alice", session.getLeadingBidderUsername());
            assertEquals("uid-1", session.getLeadingBidderId());
            assertTrue(session.isDirty());
        }

        @Test
        @DisplayName("Bid thấp hơn giá hiện tại → ném Exception")
        void bidTooLow_throwsException() {
            assertThrows(Exception.class,
                    () -> session.placeBid(50.0, "alice", "uid-1"));
        }

        @Test
        @DisplayName("Bid bằng giá hiện tại → ném Exception")
        void bidEqual_throwsException() {
            assertThrows(Exception.class,
                    () -> session.placeBid(STARTING_BID, "alice", "uid-1"));
        }

        @Test
        @DisplayName("Bid khi phiên đã đóng → ném Exception")
        void bidOnClosedSession_throwsException() {
            session.closeAuction();
            assertThrows(Exception.class,
                    () -> session.placeBid(200.0, "alice", "uid-1"));
        }

        @Test
        @DisplayName("username null hoặc blank → tự động gán thành 'ANON'")
        void nullOrBlankUsername_setsAnon() throws Exception {
            session.placeBid(200.0, null, "uid-1");
            assertEquals("ANON", session.getLeadingBidderUsername());

            session.placeBid(250.0, "   ", "uid-2");
            assertEquals("ANON", session.getLeadingBidderUsername());
        }

        @Test
        @DisplayName("bidderId null hoặc blank → lưu thành null")
        void nullOrBlankBidderId_storesNull() throws Exception {
            session.placeBid(200.0, "alice", null);
            assertNull(session.getLeadingBidderId());

            session.placeBid(250.0, "bob", "   ");
            assertNull(session.getLeadingBidderId());
        }

        @Test
        @DisplayName("Bid thành công → notify tất cả observer đang theo dõi")
        void bid_notifiesAllObservers() throws Exception {
            MockObserver obs1 = new MockObserver();
            MockObserver obs2 = new MockObserver();
            session.registerObserver(obs1);
            session.registerObserver(obs2);

            session.placeBid(200.0, "alice", "uid-1");

            assertEquals(2, obs1.updateCount());
            assertEquals(2, obs2.updateCount());
            assertEquals(200.0, obs1.lastPrice(), 0.001);
            assertEquals("alice", obs2.lastUsername());
        }

        @Test
        @DisplayName("Bid thất bại → không notify observer và không bật dirty")
        void failedBid_doesNotNotifyOrDirty() {
            MockObserver obs = new MockObserver();
            session.registerObserver(obs);
            int countBefore = obs.updateCount();

            assertThrows(Exception.class, () -> session.placeBid(50.0, "alice", "uid-1"));

            assertEquals(countBefore, obs.updateCount());
            assertFalse(session.isDirty());
        }
    }

    // ===========================================
    // 4. ANTI-SNIPING (TỰ ĐỘNG GIA HẠN THỜI GIAN)
    // ===========================================
    @Nested
    @DisplayName("4. Anti-sniping – Gia hạn khi bid phút chót")
    class AntiSnipingTests {

        @Test
        @DisplayName("Bid khi còn dưới 60 giây → gia hạn thêm 3 phút, trả về true và gọi onTimeExtended")
        void bidUnderThreshold_extendsEndTimeAndNotifies() throws Exception {
            long soonEndTime = System.currentTimeMillis() + 30_000L; // Còn 30 giây (< 60s)
            AuctionSession urgentSession = new AuctionSession("s-urgent", 99, 100.0, soonEndTime);

            MockObserver obs = new MockObserver();
            urgentSession.registerObserver(obs);

            long beforeBid = System.currentTimeMillis();
            boolean extended = urgentSession.placeBid(150.0, "sniper", "uid-99");

            assertTrue(extended, "Phải trả về true khi kích hoạt gia hạn");
            assertTrue(urgentSession.getEndTimeMillis() >= beforeBid + (3 * 60 * 1000L) - 100,
                    "endTimeMillis phải được cộng thêm 3 phút");
            assertEquals(1, obs.extendedEndTimes.size(), "Phải thông báo onTimeExtended cho observer");
            assertEquals(urgentSession.getEndTimeMillis(), obs.extendedEndTimes.get(0));
        }

        @Test
        @DisplayName("Bid khi còn trên 60 giây → không gia hạn, trả về false, không gọi onTimeExtended")
        void bidAboveThreshold_doesNotExtend() throws Exception {
            MockObserver obs = new MockObserver();
            session.registerObserver(obs);

            boolean extended = session.placeBid(150.0, "alice", "uid-1");

            assertFalse(extended);
            assertEquals(defaultEndTimeMillis, session.getEndTimeMillis());
            assertTrue(obs.extendedEndTimes.isEmpty());
        }

        @Test
        @DisplayName("Bid khi phiên đã quá giờ (timeRemaining <= 0) → không gia hạn thêm")
        void bidAfterEndTimePassed_doesNotExtend() throws Exception {
            long pastEndTime = System.currentTimeMillis() - 5_000L;
            AuctionSession expiredSession = new AuctionSession("s-exp", 88, 100.0, pastEndTime);

            boolean extended = expiredSession.placeBid(150.0, "late_user", "uid-88");

            assertFalse(extended);
            assertEquals(pastEndTime, expiredSession.getEndTimeMillis());
        }
    }

    // ===========================================
    // 5. DIRTY FLAG (ĐỒNG BỘ DB)
    // ===========================================
    @Nested
    @DisplayName("5. Dirty Flag")
    class DirtyFlagTests {

        @Test
        @DisplayName("Chu trình clean → dirty sau bid → markClean() → dirty lại khi có bid mới")
        void dirtyLifecycle() throws Exception {
            assertFalse(session.isDirty());

            session.placeBid(200.0, "alice", "uid-1");
            assertTrue(session.isDirty());

            session.markClean();
            assertFalse(session.isDirty());

            session.placeBid(300.0, "bob", "uid-2");
            assertTrue(session.isDirty());
        }
    }

    // ===========================================
    // 6. CLOSE AUCTION
    // ===========================================
    @Nested
    @DisplayName("6. closeAuction")
    class CloseAuctionTests {

        @Test
        @DisplayName("Đóng phiên có người thắng → running=false và gửi đúng winner cho observer")
        void closeWithWinner_notifiesWinner() throws Exception {
            session.placeBid(250.0, "alice", "uid-1");
            MockObserver obs = new MockObserver();
            session.registerObserver(obs);

            session.closeAuction();

            assertFalse(session.isRunning());
            assertTrue(obs.wasEnded());
            assertEquals(250.0, obs.endedPrices.get(0), 0.001);
            assertEquals("alice", obs.endedWinners.get(0));
            assertEquals("uid-1", obs.endedWinnerIds.get(0));
        }

        @Test
        @DisplayName("Đóng phiên không có ai đặt giá → observer nhận winner='NONE', winnerId=null")
        void closeWithoutWinner_notifiesNone() {
            MockObserver obs = new MockObserver();
            session.registerObserver(obs);

            session.closeAuction();

            assertEquals("NONE", obs.endedWinners.get(0));
            assertNull(obs.endedWinnerIds.get(0));
            assertEquals(STARTING_BID, obs.endedPrices.get(0), 0.001);
        }

        @Test
        @DisplayName("Gọi closeAuction() nhiều lần → chỉ notify onAuctionEnd đúng 1 lần")
        void closeTwice_idempotent() {
            MockObserver obs = new MockObserver();
            session.registerObserver(obs);

            session.closeAuction();
            session.closeAuction();

            assertEquals(1, obs.endedWinners.size());
        }
    }

    // ===========================================
    // 7. BROADCAST & NOTIFY THỦ CÔNG
    // ===========================================
    @Nested
    @DisplayName("7. broadcastMessage & notifyPriceUpdated")
    class BroadcastTests {

        @Test
        @DisplayName("broadcastMessage() → gửi tin nhắn tới tất cả observer")
        void broadcastMessage_sendsToAllObservers() {
            MockObserver obs1 = new MockObserver();
            MockObserver obs2 = new MockObserver();
            session.registerObserver(obs1);
            session.registerObserver(obs2);

            session.broadcastMessage("Phiên đấu giá sắp kết thúc!");

            assertEquals(1, obs1.receivedMessages.size());
            assertEquals("Phiên đấu giá sắp kết thúc!", obs1.receivedMessages.get(0));
            assertEquals("Phiên đấu giá sắp kết thúc!", obs2.receivedMessages.get(0));
        }

        @Test
        @DisplayName("notifyPriceUpdated() → phát lại giá hiện tại cho tất cả observer")
        void notifyPriceUpdated_reBroadcastsCurrentPrice() throws Exception {
            session.placeBid(300.0, "alice", "uid-1");
            MockObserver obs = new MockObserver();
            session.registerObserver(obs); // nhận snapshot lần 1

            session.notifyPriceUpdated(); // phát lại lần 2

            assertEquals(2, obs.updateCount());
            assertEquals(300.0, obs.lastPrice(), 0.001);
        }
    }

    // ===========================================
    // 8. CONCURRENCY (ĐA LUỒNG)
    // ===========================================
    @Nested
    @DisplayName("8. Concurrency – Thread safety")
    class ConcurrencyTests {

        @Test
        @DisplayName("10 thread bid tăng dần cùng lúc → không lost update, chốt đúng giá cao nhất")
        void concurrentBids_noLostUpdate() throws InterruptedException {
            int threadCount = 10;
            ExecutorService pool = Executors.newFixedThreadPool(threadCount);
            CountDownLatch ready = new CountDownLatch(threadCount);
            CountDownLatch go    = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger(0);

            for (int i = 0; i < threadCount; i++) {
                final double amount = 200.0 + i * 10;
                final String user   = "user_" + i;
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        go.await();
                        session.placeBid(amount, user, "id_" + user);
                        successCount.incrementAndGet();
                    } catch (Exception ignored) {
                    }
                });
            }

            ready.await();
            go.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

            assertTrue(successCount.get() >= 1);
            assertEquals(290.0, session.getCurrentHighestBid(), 0.001);
        }

        @Test
        @DisplayName("2 thread bid trùng mức giá → chỉ đúng 1 thread thành công")
        void twoThreadsSameAmount_onlyOneWins() throws InterruptedException {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go    = new CountDownLatch(1);
            AtomicInteger success = new AtomicInteger(0);

            Runnable task = () -> {
                ready.countDown();
                try {
                    go.await();
                    session.placeBid(500.0, "racer", "id-racer");
                    success.incrementAndGet();
                } catch (Exception ignored) {
                }
            };

            Thread t1 = new Thread(task);
            Thread t2 = new Thread(task);
            t1.start();
            t2.start();
            ready.await();
            go.countDown();
            t1.join(3000);
            t2.join(3000);

            assertEquals(1, success.get());
            assertEquals(500.0, session.getCurrentHighestBid(), 0.001);
        }

        @Test
        @DisplayName("Đăng ký/hủy observer song song với đặt giá → không deadlock hay ConcurrentModificationException")
        void registerWhileBidding_noDeadlock() throws InterruptedException {
            CountDownLatch done = new CountDownLatch(2);

            Thread bidder = new Thread(() -> {
                for (int i = 0; i < 30; i++) {
                    try {
                        session.placeBid(200.0 + i, "user", "id");
                    } catch (Exception ignored) {}
                }
                done.countDown();
            });

            Thread registrar = new Thread(() -> {
                for (int i = 0; i < 20; i++) {
                    MockObserver obs = new MockObserver();
                    session.registerObserver(obs);
                    session.unregisterObserver(obs);
                }
                done.countDown();
            });

            bidder.start();
            registrar.start();

            assertTrue(done.await(5, TimeUnit.SECONDS), "Phát hiện deadlock hoặc timeout");
        }
    }
}