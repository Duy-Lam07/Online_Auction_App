package com.auction.server.runtime;

import java.time.ZoneId;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import com.auction.common.model.auctions.Auction;
import com.auction.common.model.auctions.AuctionStatus;
import com.auction.common.model.users.User;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.UserDAO;
import com.auction.server.engine.AuctionSession;
import com.auction.server.engine.AutoBidManager;

public class BackgroundSyncService {
    private static final int INITIAL_DELAY_SECONDS = 10;
    private static final int PERIOD_SECONDS = 30;
    private static final int MAX_CONCURRENT_DB_TASKS = 5;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService dbSyncExecutor = Executors.newFixedThreadPool(3);
    private final Semaphore dbSemaphore = new Semaphore(MAX_CONCURRENT_DB_TASKS);

    private final UserDAO userDAO;
    private final AuctionDAO auctionDAO;
    private final AutoBidManager autoBidManager;
    private final AuctionSessionRegistry sessionRegistry;
    private final ServerNotifier notifier;

    public BackgroundSyncService(
            UserDAO userDAO,
            AuctionDAO auctionDAO,
            AutoBidManager autoBidManager,
            AuctionSessionRegistry sessionRegistry,
            ServerNotifier notifier
    ) {
        this.userDAO = userDAO;
        this.auctionDAO = auctionDAO;
        this.autoBidManager = autoBidManager;
        this.sessionRegistry = sessionRegistry;
        this.notifier = notifier;
    }

    public void start() {
        scheduler.scheduleAtFixedRate(
                this::syncAll,
                INITIAL_DELAY_SECONDS,
                PERIOD_SECONDS,
                TimeUnit.SECONDS
        );
    }

    private void syncAll() {
        syncSessions();
        submitIfAvailable(this::finishExpiredAuctionsAndPayOrders);
        syncUsers();
    }

    private void finishExpiredAuctionsAndPayOrders() {
        try {
            auctionDAO.startEligibleAuctions();
            auctionDAO.finishExpiredAuctions();
            notifier.notifyAuctionFinished(auctionDAO.findFinishedAuctionNotificationsPendingOrder());
            auctionDAO.createOrdersForFinishedAuctions();
            notifier.notifyPaymentCompleted(auctionDAO.payWaitingOrders());
        } catch (Exception e) {
            System.out.println("Lỗi khi hoàn tất auction đã hết hạn: " + e.getMessage());
        }
    }

    private void syncSessions() {
        for (AuctionSession session : sessionRegistry.all()) {
            boolean submitted = submitIfAvailable(() -> syncSession(session));
            if (!submitted) {
                break;
            }
        }
    }

    private void syncSession(AuctionSession session) {
        try {
            AuctionSession.SyncSnapshot snapshot = session.getSyncSnapshot();
            if (!snapshot.running()) {
                return;
            }

            int itemId = session.getItemId();
            long now = System.currentTimeMillis();

            if (now < snapshot.endTimeMillis()) {
                if (snapshot.dirty()) {
                    boolean isSynced = auctionDAO.syncBidFromSession(
                            itemId,
                            snapshot.currentHighestBid(),
                            snapshot.leadingBidderId()
                    );
                    if (isSynced) {
                        session.markCleanIfVersion(snapshot.version());
                    }
                } else {
                    reconcileCleanSessionFromDb(session, snapshot);
                }
                return;
            }

            long endTimestamp = normalizeTimestampMillis(auctionDAO.findEndTime(itemId));
            // Nếu endTimestamp < 0 (DB đã chuyển sang FINISHED/CANCELLED trước đó) hoặc đã quá giờ kết thúc => đóng session trong RAM
            if (endTimestamp < 0 || (endTimestamp > 0 && now > endTimestamp)) {
                AuctionSession.SyncSnapshot latestSnapshot = session.getSyncSnapshot();
                if (endTimestamp > 0 && latestSnapshot.dirty()) {
                    boolean synced = auctionDAO.syncBidFromSession(
                            itemId,
                            latestSnapshot.currentHighestBid(),
                            latestSnapshot.leadingBidderId()
                    );
                    if (synced) {
                        session.markCleanIfVersion(latestSnapshot.version());
                    }
                }
                closeExpiredSession(session);
                return;
            }

            // Trường hợp DB đã gia hạn endTime lớn hơn snapshot RAM
            if (endTimestamp > snapshot.endTimeMillis()) {
                session.syncFromDatabase(
                        snapshot.currentHighestBid(),
                        snapshot.leadingBidderId(),
                        snapshot.leadingBidderUsername(),
                        endTimestamp
                );
            }

            AuctionSession.SyncSnapshot latestSnapshot = session.getSyncSnapshot();
            if (!latestSnapshot.dirty()) {
                return;
            }

            boolean synced = auctionDAO.syncBidFromSession(
                    itemId,
                    latestSnapshot.currentHighestBid(),
                    latestSnapshot.leadingBidderId()
            );
            if (synced) {
                session.markCleanIfVersion(latestSnapshot.version());
                System.out.println("Đã đồng bộ item " + itemId + " lên database");
            }
        } catch (Exception e) {
            System.out.println("Lỗi đồng bộ item lên database: " + session.getItemId());
        }
    }

    private void reconcileCleanSessionFromDb(AuctionSession session, AuctionSession.SyncSnapshot snapshot) {
        try {
            Optional<Auction> latestOpt = auctionDAO.findLatestByItemId(String.valueOf(session.getItemId()));
            if (latestOpt.isEmpty()) {
                return;
            }

            Auction latest = latestOpt.get();
            AuctionStatus status = latest.getStatus();
            if (status != null
                    && status != AuctionStatus.RUNNING
                    && status != AuctionStatus.OPEN
                    && status != AuctionStatus.PENDING) {
                closeExpiredSession(session);
                return;
            }

            double dbBid = latest.getCurrentHighestBid();
            String dbLeaderId = latest.getLeadingBidder() != null ? latest.getLeadingBidder().getId() : null;
            String dbLeaderUsername = latest.getLeadingBidder() != null ? latest.getLeadingBidder().getUsername() : null;
            long dbEndTimeMillis = latest.getEndTime() != null
                    ? latest.getEndTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    : snapshot.endTimeMillis();

            if (dbBid > snapshot.currentHighestBid() || dbEndTimeMillis != snapshot.endTimeMillis()) {
                session.syncFromDatabase(dbBid, dbLeaderId, dbLeaderUsername, dbEndTimeMillis);
            }
        } catch (Exception ignored) {
        }
    }

    private void closeExpiredSession(AuctionSession session) {
        if (!session.tryBeginClosing()) {
            return;
        }

        int itemId = session.getItemId();
        String auctionId = auctionDAO.findAuctionIdByItemId(itemId);

        AuctionSession.SyncSnapshot finalSnapshot = session.getSyncSnapshot();
        session.closeAuction();

        String winnerId = finalSnapshot.leadingBidderId();
        String winner = finalSnapshot.leadingBidderUsername();

        boolean synced = auctionDAO.syncBidFromSession(itemId, finalSnapshot.currentHighestBid(), winnerId);
        if (synced) {
            session.markCleanIfVersion(finalSnapshot.version());
        }
        System.out.println("Đã đóng phiên đấu giá item " + itemId + " - Người thắng: " + winner);

        finishExpiredAuctionsAndPayOrders();

        forceCompleteStuckOrders(auctionId, itemId, winnerId);

        autoBidManager.deactivateAllByAuction(itemId);
        sessionRegistry.remove(itemId);

        if (winnerId != null && !winnerId.isBlank()) {
            notifier.notifyWalletChanged(winnerId);
        }
    }

    private void forceCompleteStuckOrders(String auctionId, int itemId, String winnerId) {
        try {
            int fixed = (auctionId != null)
                    ? userDAO.forceCompleteStuckOrder(auctionId)
                    : userDAO.forceCompleteStuckOrderByItemId(itemId);

            if (fixed > 0) {
                System.err.println("[WARN] forceCompleteStuckOrder: đã xử lý " + fixed
                        + " order bị kẹt cho item " + itemId + ".");
                if (winnerId != null && !winnerId.isBlank()) {
                    notifier.notifyWalletChanged(winnerId);
                }
            }
        } catch (Exception e) {
            System.err.println("[ERROR] forceCompleteStuckOrders: " + e.getMessage());
        }
    }

    private void syncUsers() {
        for (User user : notifier.managedUsers()) {
            boolean submitted = submitIfAvailable(() -> syncUser(user));
            if (!submitted) {
                break;
            }
        }
    }

    private void syncUser(User user) {
        try {
            if (!user.isDirty()) {
                return;
            }
            boolean updated = userDAO.updateUser(user);
            if (updated) {
                user.markClean();
            }
        } catch (Exception e) {
            System.out.println("Lỗi đồng bộ DB cho user " + user.getUsername());
        }
    }

    private boolean submitIfAvailable(Runnable task) {
        if (!dbSemaphore.tryAcquire()) {
            return false;
        }

        dbSyncExecutor.submit(() -> {
            try {
                task.run();
            } finally {
                dbSemaphore.release();
            }
        });
        return true;
    }

    private static long normalizeTimestampMillis(long timestamp) {
        if (timestamp > 0 && timestamp < 10_000_000_000L) {
            return timestamp * 1000L;
        }
        return timestamp;
    }
}