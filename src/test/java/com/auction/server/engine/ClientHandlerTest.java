package com.auction.server.engine;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class ClientHandlerTest {

    static class FakeSocket extends Socket {
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        private final AtomicBoolean streamClosed = new AtomicBoolean(false);
        private final boolean failOnGetStream;

        FakeSocket() {
            this(false);
        }

        FakeSocket(boolean failOnGetStream) {
            this.failOnGetStream = failOnGetStream;
        }

        @Override
        public OutputStream getOutputStream() throws IOException {
            if (failOnGetStream) {
                throw new IOException("Simulated broken socket stream");
            }
            return new OutputStream() {
                @Override
                public void write(int b) {
                    buffer.write(b);
                }

                @Override
                public void write(byte[] b, int off, int len) {
                    buffer.write(b, off, len);
                }

                @Override
                public void flush() throws IOException {
                    buffer.flush();
                }

                @Override
                public void close() throws IOException {
                    streamClosed.set(true);
                    buffer.close();
                }
            };
        }

        List<String> getSentLines() {
            String raw = buffer.toString(StandardCharsets.UTF_8);
            if (raw.isEmpty()) {
                return List.of();
            }
            return Arrays.asList(raw.split("\\R"));
        }

        boolean isStreamClosed() {
            return streamClosed.get();
        }
    }

    private FakeSocket fakeSocket;
    private ClientHandler handler;

    @BeforeEach
    void setUp() {
        fakeSocket = new FakeSocket();
        handler = new ClientHandler(fakeSocket, 42);
    }

    @AfterEach
    void tearDown() {
        if (handler != null) {
            handler.close();
        }
    }

    private List<String> awaitLines(int expectedCount) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 1_000L;
        while (System.currentTimeMillis() < deadline) {
            List<String> lines = fakeSocket.getSentLines();
            if (lines.size() >= expectedCount) {
                return lines;
            }
            Thread.sleep(10);
        }
        return fakeSocket.getSentLines();
    }

    @Nested
    class InitializationTests {

        @Test
        @DisplayName("Constructor ném RuntimeException khi Socket lỗi hoặc null")
        void constructor_throwsRuntimeExceptionWhenStreamFails() {
            FakeSocket brokenSocket = new FakeSocket(true);

            RuntimeException ex1 = assertThrows(RuntimeException.class,
                    () -> new ClientHandler(brokenSocket, 10));
            assertEquals("Không thể tạo output stream cho client.", ex1.getMessage());
            assertInstanceOf(IOException.class, ex1.getCause());

            RuntimeException ex2 = assertThrows(RuntimeException.class,
                    () -> new ClientHandler(null, 10));
            assertEquals("Không thể tạo output stream cho client.", ex2.getMessage());
        }

        @Test
        @DisplayName("setUserId và getUserId lưu đúng ID người dùng")
        void userId_getterAndSetterWorkCorrectly() {
            assertNull(handler.getUserId());

            handler.setUserId("user-25020530");
            assertEquals("user-25020530", handler.getUserId());
        }

        @Test
        @DisplayName("setItemId cập nhật itemId cho các thông báo tiếp theo")
        void setItemId_updatesTargetItemInOutgoingMessages() throws InterruptedException {
            handler.setItemId(99);
            handler.onPriceUpdate(750_000.0, "alice", "u-1");

            List<String> lines = awaitLines(1);
            assertEquals(1, lines.size());
            assertEquals("UPDATE_PRICE:99:750000.0:alice:u-1", lines.get(0));
        }
    }

    @Nested
    class ProtocolFormattingTests {

        @Test
        @DisplayName("onPriceUpdate gửi đúng định dạng UPDATE_PRICE")
        void onPriceUpdate_formatsProtocolMessageCorrectly() throws InterruptedException {
            handler.onPriceUpdate(1_500_000.0, "hoangvudat", "bidder-7");

            List<String> lines = awaitLines(1);
            assertEquals(1, lines.size());
            assertEquals("UPDATE_PRICE:42:1500000.0:hoangvudat:bidder-7", lines.get(0));
        }

        @Test
        @DisplayName("onAuctionEnd gửi đúng định dạng AUCTION_ENDED")
        void onAuctionEnd_formatsProtocolMessageCorrectly() throws InterruptedException {
            handler.onAuctionEnd(3_250_000.0, "minhanh", "bidder-12");

            List<String> lines = awaitLines(1);
            assertEquals(1, lines.size());
            assertEquals("AUCTION_ENDED:42:3250000.0:minhanh:bidder-12", lines.get(0));
        }

        @Test
        @DisplayName("onTimeExtended tính đúng số giây còn lại và chặn ở 0 khi quá hạn")
        void onTimeExtended_calculatesRemainingSecondsAndClampsAtZero() throws InterruptedException {
            long futureEndMillis = System.currentTimeMillis() + 30_500L;
            long pastEndMillis = System.currentTimeMillis() - 10_000L;

            handler.onTimeExtended(futureEndMillis);
            handler.onTimeExtended(pastEndMillis);

            List<String> lines = awaitLines(2);
            assertEquals(2, lines.size());

            String[] futureParts = lines.get(0).split(":");
            assertEquals("TIME_EXTENDED", futureParts[0]);
            assertEquals("42", futureParts[1]);
            long remainingSeconds = Long.parseLong(futureParts[2]);
            assertTrue(remainingSeconds >= 29 && remainingSeconds <= 30);

            assertEquals("TIME_EXTENDED:42:0", lines.get(1));
        }
    }

    @Nested
    class AsyncAndLifecycleTests {

        @Test
        @DisplayName("sendMessage giữ đúng thứ tự FIFO khi gửi nhiều tin liên tiếp")
        void sendMessage_preservesFifoOrderAcrossMultipleMessages() {
            int totalMessages = 20;
            for (int i = 0; i < totalMessages; i++) {
                handler.sendMessage("PING_" + i);
            }

            handler.close();

            List<String> lines = fakeSocket.getSentLines();
            assertEquals(totalMessages, lines.size());
            for (int i = 0; i < totalMessages; i++) {
                assertEquals("PING_" + i, lines.get(i));
            }
        }

        @Test
        @DisplayName("close đóng stream an toàn và từ chối gửi thêm tin mới")
        void close_closesStreamIdempotentlyAndStopsExecutor() {
            handler.sendMessage("FINAL_NOTICE");
            handler.close();

            assertTrue(fakeSocket.isStreamClosed());
            assertEquals(List.of("FINAL_NOTICE"), fakeSocket.getSentLines());

            assertDoesNotThrow(() -> handler.close());
            assertThrows(RejectedExecutionException.class, () -> handler.sendMessage("AFTER_CLOSE"));
        }
    }
}