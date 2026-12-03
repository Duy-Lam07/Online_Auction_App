package com.auction.server.engine;

import java.util.ArrayList;
import java.util.List;

interface AuctionObserver {
    void onPriceUpdate(double newPrice, String leadingBidderUsername, String leadingBidderId);
    void onAuctionEnd(double finalPrice, String winnerUsername, String winnerId);
    void onTimeExtended(long newEndTimeMillis);

    void sendMessage(String message);
}

public class AuctionSession {
    private final String sessionId;
    private final int itemId;
    private final List<AuctionObserver> observers = new ArrayList<>();

    private double currentHighestBid;
    private String leadingBidderUsername;
    private String leadingBidderId;
    private boolean running;
    private boolean dirty;

    private long endTimeMillis;
    private static final long EXTENSION_THRESHOLD = 60 * 1000L;
    private static final long EXTEND_BY = 3 * 60 * 1000L;

    public AuctionSession(String sessionId, int itemId, double startingBid, long endTimeMillis) {
        this.sessionId = sessionId;
        this.itemId = itemId;
        this.currentHighestBid = startingBid;
        this.endTimeMillis = endTimeMillis;
        this.leadingBidderUsername = "NONE";
        this.leadingBidderId = null;
        this.running = true;
        this.dirty = false;
    }

    public synchronized void restoreLeadingBidder(String bidderId, String bidderUsername) {
        if (bidderId != null && !bidderId.isBlank()) {
            this.leadingBidderId = bidderId;
            this.leadingBidderUsername = (bidderUsername == null || bidderUsername.isBlank()) ? "ANON" : bidderUsername;
        }
    }

    public String getSessionId() {
        return sessionId;
    }

    public int getItemId() {
        return itemId;
    }

    public synchronized double getCurrentHighestBid() {
        return currentHighestBid;
    }

    public synchronized String getLeadingBidderUsername() {
        return leadingBidderUsername;
    }

    public synchronized String getLeadingBidderId() {
        return leadingBidderId;
    }

    public synchronized boolean isDirty() {
        return dirty;
    }

    public synchronized boolean isRunning() {
        return running;
    }

    public synchronized long getEndTimeMillis() {
        return endTimeMillis;
    }

    public synchronized void markClean() {
        dirty = false;
    }

    public void registerObserver(AuctionObserver observer) {
        double currentBidSnapshot;
        String leadingBidderSnapshot;
        String leadingBidderIdSnapshot;

        synchronized (this) {
            observers.add(observer);
            currentBidSnapshot = currentHighestBid;
            leadingBidderSnapshot = leadingBidderUsername;
            leadingBidderIdSnapshot = leadingBidderId;
        }

        observer.onPriceUpdate(currentBidSnapshot, leadingBidderSnapshot, leadingBidderIdSnapshot);
    }

    public synchronized void unregisterObserver(AuctionObserver observer) {
        observers.remove(observer);
    }

    public boolean placeBid(double bidAmount, String bidderUsername, String bidderId) throws Exception {
        List<AuctionObserver> observerSnapshot;
        double newBidSnapshot;
        String leadingBidderSnapshot;
        String leadingBidderIdSnapshot;

        boolean timeExtended = false;
        long newEndTimeSnapshot = 0;

        synchronized (this) {
            if (!running) {
                throw new Exception("Phiên đấu giá đã kết thúc.");
            }
            if (bidAmount <= currentHighestBid) {
                throw new Exception("Giá đặt phải lớn hơn giá hiện tại.");
            }

            currentHighestBid = bidAmount;
            leadingBidderUsername = (bidderUsername == null || bidderUsername.isBlank()) ? "ANON" : bidderUsername;
            leadingBidderId = (bidderId == null || bidderId.isBlank()) ? null : bidderId;
            dirty = true;

            long now = System.currentTimeMillis();
            long timeRemaining = endTimeMillis - now;

            if (timeRemaining > 0 && timeRemaining < EXTENSION_THRESHOLD) {
                endTimeMillis = Math.max(endTimeMillis, now + EXTEND_BY);
                timeExtended = true;
            }

            observerSnapshot = new ArrayList<>(observers);
            newBidSnapshot = currentHighestBid;
            leadingBidderSnapshot = leadingBidderUsername;
            leadingBidderIdSnapshot = leadingBidderId;
            newEndTimeSnapshot = endTimeMillis;
        }

        notifyObservers(observerSnapshot, newBidSnapshot, leadingBidderSnapshot, leadingBidderIdSnapshot);

        if (timeExtended) {
            for (AuctionObserver obs : observerSnapshot) {
                obs.onTimeExtended(newEndTimeSnapshot);
            }
        }

        return timeExtended;
    }

    private void notifyObservers(List<AuctionObserver> observerSnapshot, double newPrice,
                                 String leadingBidderUsername, String leadingBidderId) {
        for (AuctionObserver observer : observerSnapshot) {
            observer.onPriceUpdate(newPrice, leadingBidderUsername, leadingBidderId);
        }
    }

    public void closeAuction() {
        List<AuctionObserver> snapshot;
        double finalPrice;
        String winner, winnerId;

        synchronized (this) {
            if (!running) return;
            running = false;
            finalPrice = currentHighestBid;
            winner = leadingBidderUsername;
            winnerId = leadingBidderId;
            snapshot = new ArrayList<>(observers);
        }

        for (AuctionObserver obs : snapshot) {
            obs.onAuctionEnd(finalPrice, winner, winnerId);
        }
    }

    public void notifyPriceUpdated() {
        List<AuctionObserver> snapshot;
        double priceSnapshot;
        String usernameSnapshot;
        String idSnapshot;

        synchronized (this) {
            snapshot = new ArrayList<>(observers);
            priceSnapshot = currentHighestBid;
            usernameSnapshot = leadingBidderUsername;
            idSnapshot = leadingBidderId;
        }

        notifyObservers(snapshot, priceSnapshot, usernameSnapshot, idSnapshot);
    }

    public void broadcastMessage(String message) {
        List<AuctionObserver> snapshot;
        synchronized (this) {
            snapshot = new ArrayList<>(observers);
        }

        for (AuctionObserver observer : snapshot) {
            observer.sendMessage(message);
        }
    }
}