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
    public record SyncSnapshot(
            double currentHighestBid,
            String leadingBidderId,
            String leadingBidderUsername,
            long endTimeMillis,
            boolean running,
            boolean dirty,
            long version
    ) {}

    private final String sessionId;
    private final int itemId;
    private final List<AuctionObserver> observers = new ArrayList<>();

    private double currentHighestBid;
    private String leadingBidderUsername;
    private String leadingBidderId;
    private boolean running;
    private boolean closing;
    private boolean dirty;
    private long stateVersion;

    private long endTimeMillis;
    private static final long EXTENSION_THRESHOLD = 60 * 1000L;
    private static final long EXTEND_BY = 3 * 60 * 1000L;

    public AuctionSession(String sessionId, int itemId, double startingBid, long endTimeMillis) {
        this.sessionId = sessionId;
        this.itemId = itemId;
        this.currentHighestBid = startingBid;
        this.endTimeMillis = normalizeTimestampMillis(endTimeMillis);
        this.leadingBidderUsername = "NONE";
        this.leadingBidderId = null;
        this.running = true;
        this.closing = false;
        this.dirty = false;
        this.stateVersion = 0L;
    }

    private static long normalizeTimestampMillis(long timestamp) {
        if (timestamp > 0 && timestamp < 10_000_000_000L) {
            return timestamp * 1000L;
        }
        return timestamp;
    }

    public synchronized void restoreLeadingBidder(String bidderId, String bidderUsername) {
        if (bidderId != null && !bidderId.isBlank()) {
            this.leadingBidderId = bidderId;
            this.leadingBidderUsername = (bidderUsername == null || bidderUsername.isBlank()) ? "ANON" : bidderUsername;
        }
    }

    public synchronized void markClosedFromDb() {
        this.running = false;
        this.closing = false;
        this.dirty = false;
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
        return running && !closing;
    }

    public synchronized long getEndTimeMillis() {
        return endTimeMillis;
    }

    public synchronized SyncSnapshot getSyncSnapshot() {
        return new SyncSnapshot(
                currentHighestBid,
                leadingBidderId,
                leadingBidderUsername,
                endTimeMillis,
                running,
                dirty,
                stateVersion
        );
    }

    public synchronized void markClean() {
        dirty = false;
    }

    public synchronized void markCleanIfVersion(long expectedVersion) {
        if (this.stateVersion == expectedVersion) {
            this.dirty = false;
        }
    }

    public synchronized boolean tryBeginClosing() {
        if (!running || closing) {
            return false;
        }
        closing = true;
        return true;
    }

    public void syncFromDatabase(double dbBid, String dbLeaderId, String dbLeaderUsername, long dbEndTimeMillis) {
        List<AuctionObserver> observerSnapshot = null;
        double newBidSnapshot = 0;
        String leadingBidderSnapshot = null;
        String leadingBidderIdSnapshot = null;
        boolean priceUpdated = false;
        boolean timeUpdated = false;
        long newEndTimeSnapshot = 0;

        synchronized (this) {
            if (!running || closing) {
                return;
            }

            long normalizedDbEnd = normalizeTimestampMillis(dbEndTimeMillis);
            if (normalizedDbEnd > 0 && normalizedDbEnd != this.endTimeMillis && !this.dirty) {
                this.endTimeMillis = normalizedDbEnd;
                timeUpdated = true;
                newEndTimeSnapshot = this.endTimeMillis;
            }

            if (dbBid > this.currentHighestBid) {
                this.currentHighestBid = dbBid;
                if (dbLeaderId != null && !dbLeaderId.isBlank()) {
                    this.leadingBidderId = dbLeaderId;
                }
                if (dbLeaderUsername != null && !dbLeaderUsername.isBlank()) {
                    this.leadingBidderUsername = dbLeaderUsername;
                }
                this.dirty = false;
                this.stateVersion++;
                priceUpdated = true;
                newBidSnapshot = this.currentHighestBid;
                leadingBidderSnapshot = this.leadingBidderUsername;
                leadingBidderIdSnapshot = this.leadingBidderId;
            }

            if (priceUpdated || timeUpdated) {
                observerSnapshot = new ArrayList<>(observers);
            }
        }

        if (observerSnapshot != null) {
            if (priceUpdated) {
                notifyObservers(observerSnapshot, newBidSnapshot, leadingBidderSnapshot, leadingBidderIdSnapshot);
            }
            if (timeUpdated) {
                for (AuctionObserver obs : observerSnapshot) {
                    obs.onTimeExtended(newEndTimeSnapshot);
                }
            }
        }
    }

    public void registerObserver(AuctionObserver observer) {
        double currentBidSnapshot;
        String leadingBidderSnapshot;
        String leadingBidderIdSnapshot;
        boolean runningSnapshot;

        synchronized (this) {
            observers.add(observer);
            currentBidSnapshot = currentHighestBid;
            leadingBidderSnapshot = leadingBidderUsername;
            leadingBidderIdSnapshot = leadingBidderId;
            runningSnapshot = running;
        }

        observer.onPriceUpdate(currentBidSnapshot, leadingBidderSnapshot, leadingBidderIdSnapshot);
        if (!runningSnapshot) {
            observer.onAuctionEnd(currentBidSnapshot, leadingBidderSnapshot, leadingBidderIdSnapshot);
        }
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
            if (!running || closing) {
                throw new Exception("Phiên đấu giá đã kết thúc.");
            }
            if (bidAmount <= currentHighestBid) {
                throw new Exception("Giá đặt phải lớn hơn giá hiện tại.");
            }

            currentHighestBid = bidAmount;
            leadingBidderUsername = (bidderUsername == null || bidderUsername.isBlank()) ? "ANON" : bidderUsername;
            leadingBidderId = (bidderId == null || bidderId.isBlank()) ? null : bidderId;
            dirty = true;
            stateVersion++;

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
            closing = false;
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