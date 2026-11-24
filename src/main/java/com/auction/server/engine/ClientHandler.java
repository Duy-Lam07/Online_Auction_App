package com.auction.server.engine;

import java.io.PrintWriter;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class ClientHandler implements AuctionObserver {
    private static final AtomicInteger SENDER_COUNTER = new AtomicInteger(0);
    private final PrintWriter out;
    private int itemId;
    private String userId;  // ID của người dùng đang được handler này phục vụ
    private final ExecutorService sender = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "client-sender-" + SENDER_COUNTER.getAndIncrement());
        t.setDaemon(true);
        return t;
    });

    public ClientHandler(Socket socket, int itemId) {
        try {
            this.itemId = itemId;
            this.out = new PrintWriter(socket.getOutputStream(), true);// autoFlush=true để gửi dữ liệu realtime ngay
        } catch (Exception e) {
            throw new RuntimeException("Không thể tạo output stream cho client.", e);
        }
    }

    public void setItemId(int itemId) {
        this.itemId = itemId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserId() {
        return userId;
    }

    @Override
    public void onPriceUpdate(double newPrice, String leadingBidderUsername, String leadingBidderId) {
        // Send asynchronously to avoid blocking caller thread (which may be a shared worker)
        sendMessage("UPDATE_PRICE:" + itemId + ":" + newPrice + ":" + leadingBidderUsername + ":" + leadingBidderId);
    }

    @Override
    public void onAuctionEnd(double finalPrice, String winnerUsername, String winnerId) {
        sendMessage("AUCTION_ENDED:" + itemId + ":" + finalPrice + ":" + winnerUsername + ":" + winnerId);
    }

    public void sendMessage(String message) {
        sender.submit(() -> {
            synchronized (out) {
                out.println(message); // for Server dùng để trả lỗi protocol về client
                if (out.checkError()) {
                    System.out.println("Client đã ngắt kết nối.");
                }
            }
        });
    }

    public synchronized void close() {
        try {
            sender.shutdown();
            if (!sender.awaitTermination(2, TimeUnit.SECONDS)) {
                sender.shutdownNow();
            }
        } catch (InterruptedException e) {
            sender.shutdownNow();
            Thread.currentThread().interrupt();
        }
        out.close(); // synchronized để tránh ghi và đóng cùng lúc
    }
    @Override
    public void onTimeExtended(long newEndTimeMillis) {
        // Tính số giây còn lại thay vì gửi millis thô
        long secondsRemaining = Math.max(0, (newEndTimeMillis - System.currentTimeMillis()) / 1000);
        sendMessage("TIME_EXTENDED:" + this.itemId + ":" + secondsRemaining);
    }
}