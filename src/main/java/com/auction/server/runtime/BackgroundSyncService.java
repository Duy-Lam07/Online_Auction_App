package com.auction.server.runtime;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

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
            if (!session.isRunning()) {
                return;
            }

            if (System.currentTimeMillis() < session.getEndTimeMillis()) {
                if (session.isDirty()) {
                    boolean isSynced = auctionDAO.syncBidFromSession(
                            session.getItemId(),
                            session.getCurrentHighestBid(),
                            session.getLeadingBidderId()
                    );

                    if (isSynced) {
                        session.markClean();
                    }
                }
                return;
            }

            long endTimestamp = auctionDAO.findEndTime(session.getItemId());
            // Nếu endTimestamp < 0 (DB đã chuyển sang FINISHED/CANCELLED trước đó) hoặc đã quá giờ kết thúc => đóng session trong RAM
            if (endTimestamp < 0 || (endTimestamp > 0 && System.currentTimeMillis() > endTimestamp)) {
                if (endTimestamp > 0 && session.isDirty()) {
                    auctionDAO.syncBidFromSession(
                            session.getItemId(),
                            session.getCurrentHighestBid(),
                            session.getLeadingBidderId()
                    );
                    session.markClean();
                }
                closeExpiredSession(session);
                return;
            }

            if (!session.isDirty()) {
                return;
            }

            boolean synced = auctionDAO.syncBidFromSession(
                    session.getItemId(),
                    session.getCurrentHighestBid(),
                    session.getLeadingBidderId()
            );
            if (synced) {
                session.markClean();
                System.out.println("Đã đồng bộ item " + session.getItemId() + " lên database");
            }
        } catch (Exception e) {
            System.out.println("Lỗi đồng bộ item lên database: " + session.getItemId());
        }
    }

    private void closeExpiredSession(AuctionSession session) {
        if (!session.isRunning()) {
            return;
        }

        int itemId = session.getItemId();
        String auctionId = auctionDAO.findAuctionIdByItemId(itemId);

        session.closeAuction();

        String winnerId = session.getLeadingBidderId();
        String winner = session.getLeadingBidderUsername();

        auctionDAO.syncBidFromSession(itemId, session.getCurrentHighestBid(), winnerId);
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
}