package com.auction.server.engine;

import com.auction.common.model.auctions.Auction;
import com.auction.common.model.auctions.AuctionStatus;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.AuctionDAOImpl;
import com.auction.server.dao.AutoBidDAO;
import com.auction.server.dao.AutoBidDAO.AutoBidConfig;
import com.auction.server.dao.AutoBidDAO.AutoBidResult;
import com.auction.server.dao.AutoBidDAOImpl;
import com.auction.server.service.AuctionService;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class AutoBidManager {

    @FunctionalInterface
    public interface AutoBidDeactivationListener {
        void onAutoBidDeactivated(int itemId, int auctionId, int bidderId, String reason);
    }

    private static AutoBidManager instance;

    private final Map<Integer, Map<Integer, AutoBidConfig>> autoBidConfigs = new ConcurrentHashMap<>();
    private final Map<Integer, Map<Integer, Long>> registrationOrder = new ConcurrentHashMap<>();
    private final Map<Integer, Object> itemLocks = new ConcurrentHashMap<>();
    private final Set<Integer> emptyItemCache = ConcurrentHashMap.newKeySet();
    private final AtomicLong registrationSeq = new AtomicLong(0);

    private volatile boolean cacheInitialized = false;
    private volatile AutoBidDeactivationListener deactivationListener;

    private final AuctionService auctionService;
    private final AuctionDAO auctionDAO;
    private final AutoBidDAO autoBidDAO;

    private AutoBidManager() {
        this.auctionService = AuctionService.getInstance();
        this.auctionDAO = new AuctionDAOImpl();
        this.autoBidDAO = new AutoBidDAOImpl();
        loadFromDatabase();
    }

    AutoBidManager(AuctionService auctionService, AuctionDAO auctionDAO, AutoBidDAO autoBidDAO) {
        this.auctionService = auctionService;
        this.auctionDAO = auctionDAO;
        this.autoBidDAO = autoBidDAO;
    }

    public static synchronized AutoBidManager getInstance() {
        if (instance == null) {
            instance = new AutoBidManager();
        }
        return instance;
    }

    public void setDeactivationListener(AutoBidDeactivationListener listener) {
        this.deactivationListener = listener;
    }

    private Object getItemLock(int itemId) {
        return itemLocks.computeIfAbsent(itemId, k -> new Object());
    }

    private void recordRegistrationOrderIfAbsent(int itemId, int bidderId) {
        registrationOrder
                .computeIfAbsent(itemId, k -> new ConcurrentHashMap<>())
                .putIfAbsent(bidderId, registrationSeq.incrementAndGet());
    }

    private void loadFromDatabase() {
        try {
            for (AutoBidConfig cfg : autoBidDAO.findAllActive()) {
                int itemId = auctionDAO.findItemIdByAuctionId(cfg.auctionId());
                if (itemId <= 0) continue;
                autoBidConfigs
                        .computeIfAbsent(itemId, k -> new ConcurrentHashMap<>())
                        .put(cfg.bidderId(), cfg);
                recordRegistrationOrderIfAbsent(itemId, cfg.bidderId());
            }
            cacheInitialized = true;
        } catch (Exception e) {
            System.err.println("[AutoBid] Lỗi nạp danh sách AutoBid khi khởi động: " + e.getMessage());
        }
    }

    public boolean registerAutoBid(int itemId, int bidderId, double maxBid, double autoBidStep, double sessionStepPrice) {
        if (autoBidStep <= 0 || sessionStepPrice <= 0 || autoBidStep < sessionStepPrice) {
            return false;
        }

        double roundedMaxBid = Math.round(maxBid);
        double roundedStep = Math.round(autoBidStep);
        double roundedSessionStep = Math.round(sessionStepPrice);

        synchronized (getItemLock(itemId)) {
            int auctionId;
            try {
                auctionId = parseAuctionId(itemId);
            } catch (Exception e) {
                return false;
            }

            if (!isAuctionStillRunning(itemId, auctionId)) {
                return false;
            }

            double currentBid = Math.round(auctionDAO.findCurrentBidByItemId(itemId));
            int currentLeaderId = parseLeaderId(auctionDAO.findLeadingBidderId(itemId));

            double minRequiredBid = currentBid + roundedSessionStep;
            if (roundedMaxBid < minRequiredBid) {
                return false;
            }

            long balance = auctionDAO.getBidderBalance(bidderId);
            double availableFunds = (bidderId == currentLeaderId) ? balance + currentBid : balance;
            if (availableFunds < minRequiredBid) {
                return false;
            }

            try {
                autoBidDAO.saveAutoBid(auctionId, bidderId, roundedMaxBid, roundedStep);
                autoBidConfigs
                        .computeIfAbsent(itemId, k -> new ConcurrentHashMap<>())
                        .put(bidderId, new AutoBidConfig(auctionId, bidderId, roundedMaxBid, roundedStep));
                emptyItemCache.remove(itemId);
                recordRegistrationOrderIfAbsent(itemId, bidderId);
                return true;
            } catch (Exception e) {
                System.err.println("[AutoBid] Lỗi lưu AutoBid vào DB: " + e.getMessage());
                return false;
            }
        }
    }

    public void cancelAutoBid(int itemId, int bidderId) {
        synchronized (getItemLock(itemId)) {
            try {
                int auctionId = parseAuctionId(itemId);
                autoBidDAO.deactivate(auctionId, bidderId);
                removeFromMemoryCache(itemId, bidderId);
            } catch (Exception e) {
                System.err.println("[AutoBid] Lỗi hủy AutoBid: " + e.getMessage());
            }
        }
    }

    public AutoBidConfig getAutoBidConfig(int itemId, int bidderId) {
        synchronized (getItemLock(itemId)) {
            Map<Integer, AutoBidConfig> itemConfigs = autoBidConfigs.get(itemId);
            if (itemConfigs != null && itemConfigs.containsKey(bidderId)) {
                return itemConfigs.get(bidderId);
            }
            if (cacheInitialized || emptyItemCache.contains(itemId)) {
                return null;
            }

            for (AutoBidConfig cfg : getAutoBidConfigs(itemId)) {
                if (cfg.bidderId() == bidderId) {
                    return cfg;
                }
            }
            return null;
        }
    }

    public List<AutoBidConfig> getAutoBidConfigs(int itemId) {
        synchronized (getItemLock(itemId)) {
            try {
                int auctionId = parseAuctionId(itemId);
                return getAutoBidConfigs(itemId, auctionId);
            } catch (Exception e) {
                System.err.println("[AutoBid] Lỗi tải danh sách AutoBid từ DB: " + e.getMessage());
                return Collections.emptyList();
            }
        }
    }

    private List<AutoBidConfig> getAutoBidConfigs(int itemId, int auctionId) {
        Map<Integer, AutoBidConfig> itemConfigs = autoBidConfigs.get(itemId);
        if (itemConfigs != null && !itemConfigs.isEmpty()) {
            return new ArrayList<>(itemConfigs.values());
        }
        if (cacheInitialized || emptyItemCache.contains(itemId)) {
            return Collections.emptyList();
        }

        List<AutoBidConfig> fromDb = autoBidDAO.findActiveByAuction(auctionId);
        if (!fromDb.isEmpty()) {
            Map<Integer, AutoBidConfig> loadedMap = autoBidConfigs.computeIfAbsent(itemId, k -> new ConcurrentHashMap<>());
            for (AutoBidConfig cfg : fromDb) {
                loadedMap.put(cfg.bidderId(), cfg);
                recordRegistrationOrderIfAbsent(itemId, cfg.bidderId());
            }
            emptyItemCache.remove(itemId);
            return new ArrayList<>(loadedMap.values());
        }

        emptyItemCache.add(itemId);
        return Collections.emptyList();
    }

    public List<AutoBidResult> processAutoBid(
            int itemId,
            double currentHighestBid,
            double sessionStepPrice,
            int leadingBidderId,
            String leadingBidderName
    ) {
        if (hasNoActiveConfigsFast(itemId)) {
            return Collections.emptyList();
        }

        synchronized (getItemLock(itemId)) {
            if (hasNoActiveConfigsFast(itemId)) {
                return Collections.emptyList();
            }

            int auctionId;
            try {
                auctionId = parseAuctionId(itemId);
            } catch (Exception e) {
                return Collections.emptyList();
            }

            if (!isAuctionStillRunning(itemId, auctionId)) {
                deactivateAllByAuction(itemId);
                return Collections.emptyList();
            }

            List<AutoBidConfig> rawConfigs = getAutoBidConfigs(itemId, auctionId);
            if (rawConfigs.isEmpty()) {
                return Collections.emptyList();
            }

            double actualCurrentBid = auctionDAO.findCurrentBidByItemId(itemId);
            if (actualCurrentBid > currentHighestBid) {
                currentHighestBid = actualCurrentBid;
            }
            currentHighestBid = Math.round(currentHighestBid);

            int dbLeaderId = parseLeaderId(auctionDAO.findLeadingBidderId(itemId));
            if (dbLeaderId > 0) {
                leadingBidderId = dbLeaderId;
            }

            double safeSessionStep = Math.max(1.0, Math.round(sessionStepPrice));
            double minNextBid = currentHighestBid + safeSessionStep;

            Map<Integer, AutoBidConfig> rawConfigMap = new HashMap<>();
            List<AutoBidConfig> eligible = new ArrayList<>();
            Map<Integer, String> exhaustedReasons = new LinkedHashMap<>();

            for (AutoBidConfig cfg : rawConfigs) {
                rawConfigMap.put(cfg.bidderId(), cfg);

                long balance = auctionDAO.getBidderBalance(cfg.bidderId());
                double availableFunds = (cfg.bidderId() == leadingBidderId)
                        ? balance + currentHighestBid
                        : balance;

                double effectiveMax = Math.floor(Math.min(cfg.maxBid(), availableFunds));
                double effectiveStep = Math.max(safeSessionStep, Math.round(cfg.stepPrice()));

                if (effectiveMax + 1e-9 >= minNextBid) {
                    eligible.add(new AutoBidConfig(
                            cfg.auctionId(),
                            cfg.bidderId(),
                            effectiveMax,
                            effectiveStep
                    ));
                } else {
                    exhaustedReasons.put(cfg.bidderId(), buildStopReason(cfg.maxBid(), availableFunds, minNextBid));
                }
            }

            if (eligible.isEmpty()) {
                for (Map.Entry<Integer, String> entry : exhaustedReasons.entrySet()) {
                    deactivateAutoBid(itemId, entry.getKey(), entry.getValue());
                }
                return Collections.emptyList();
            }

            Map<Integer, Long> orderMap = registrationOrder.getOrDefault(itemId, Collections.emptyMap());
            eligible.sort((a, b) -> {
                int cmp = Double.compare(b.maxBid(), a.maxBid());
                if (cmp != 0) return cmp;
                long seqA = orderMap.getOrDefault(a.bidderId(), Long.MAX_VALUE);
                long seqB = orderMap.getOrDefault(b.bidderId(), Long.MAX_VALUE);
                cmp = Long.compare(seqA, seqB);
                if (cmp != 0) return cmp;
                return Integer.compare(a.bidderId(), b.bidderId());
            });

            AutoBidConfig top1 = eligible.get(0);
            AutoBidConfig top2 = eligible.size() > 1 ? eligible.get(1) : null;

            if (top1.bidderId() == leadingBidderId && top2 == null) {
                for (Map.Entry<Integer, String> entry : exhaustedReasons.entrySet()) {
                    if (entry.getKey() != leadingBidderId) {
                        deactivateAutoBid(itemId, entry.getKey(), entry.getValue());
                    }
                }
                return Collections.emptyList();
            }

            double finalWinBid;
            if (top2 != null) {
                if (Math.abs(top1.maxBid() - top2.maxBid()) < 1e-9) {
                    finalWinBid = top1.maxBid();
                } else {
                    finalWinBid = Math.min(top1.maxBid(), top2.maxBid() + safeSessionStep);
                }
            } else {
                finalWinBid = Math.min(top1.maxBid(), currentHighestBid + top1.stepPrice());
            }

            finalWinBid = Math.max(minNextBid, Math.round(finalWinBid));
            if (finalWinBid > top1.maxBid() + 1e-9) {
                return Collections.emptyList();
            }

            List<AutoBidResult> allResults = new ArrayList<>();
            boolean isTop1Leading = (top1.bidderId() == leadingBidderId);

            // Ghi nhận bước đẩy giá trung gian của top2 khi khoảng giá đủ cho cả 2 bước hợp lệ
            if (isTop1Leading && top2 != null) {
                double challengerBid = Math.round(finalWinBid - safeSessionStep);
                AutoBidConfig challengerRawCfg = rawConfigMap.get(top2.bidderId());
                if (challengerRawCfg != null
                        && challengerBid >= minNextBid
                        && challengerBid <= top2.maxBid() + 1e-9) {
                    executeSingleAutoBid(
                            itemId, auctionId, top2, challengerRawCfg, challengerBid, allResults
                    );
                }
            }

            // top1 luôn thực thi finalWinBid (kể cả khi top1 đang dẫn và challengerBid < minNextBid)
            boolean winnerPlaced = false;
            AutoBidConfig winnerRawCfg = rawConfigMap.get(top1.bidderId());
            if (winnerRawCfg != null) {
                winnerPlaced = executeSingleAutoBid(
                        itemId, auctionId, top1, winnerRawCfg, finalWinBid, allResults
                );
            }

            // Fallback chỉ chạy khi top1 đặt giá thất bại và chưa có lượt nào được đặt
            if (!winnerPlaced && top2 != null && allResults.isEmpty()) {
                AutoBidConfig runnerUpRawCfg = rawConfigMap.get(top2.bidderId());
                if (runnerUpRawCfg != null && top2.bidderId() != leadingBidderId) {
                    double fallbackBid = Math.round(Math.min(
                            top2.maxBid(),
                            Math.max(minNextBid, currentHighestBid + top2.stepPrice())
                    ));
                    if (fallbackBid >= minNextBid) {
                        executeSingleAutoBid(
                                itemId, auctionId, top2, runnerUpRawCfg, fallbackBid, allResults
                        );
                    }
                }
            }

            if (winnerPlaced) {
                double nextRequiredAfterWin = finalWinBid + safeSessionStep;
                for (AutoBidConfig cfg : rawConfigs) {
                    if (cfg.bidderId() == top1.bidderId()) continue;
                    long bal = auctionDAO.getBidderBalance(cfg.bidderId());
                    double effMax = Math.floor(Math.min(cfg.maxBid(), bal));
                    if (effMax + 1e-9 < nextRequiredAfterWin) {
                        deactivateAutoBid(
                                itemId,
                                cfg.bidderId(),
                                buildStopReason(cfg.maxBid(), bal, nextRequiredAfterWin)
                        );
                    }
                }
            } else if (allResults.isEmpty()) {
                for (Map.Entry<Integer, String> entry : exhaustedReasons.entrySet()) {
                    deactivateAutoBid(itemId, entry.getKey(), entry.getValue());
                }
            }

            return allResults;
        }
    }

    private boolean hasNoActiveConfigsFast(int itemId) {
        Map<Integer, AutoBidConfig> cached = autoBidConfigs.get(itemId);
        if (cached != null && !cached.isEmpty()) {
            return false;
        }
        return cacheInitialized || emptyItemCache.contains(itemId);
    }

    private String buildStopReason(double configuredMaxBid, double availableFunds, double requiredBid) {
        if (configuredMaxBid + 1e-9 < requiredBid) {
            return "Đấu giá tự động đã tắt do giá phiên đã vượt ngưỡng tối đa ("
                    + String.format("%,.0f", configuredMaxBid) + " VNĐ).";
        }
        return "Đấu giá tự động đã tắt do số dư khả dụng không đủ cho mức đặt tiếp theo.";
    }

    private boolean executeSingleAutoBid(
            int itemId,
            int auctionId,
            AutoBidConfig effectiveCfg,
            AutoBidConfig rawCfg,
            double bidPrice,
            List<AutoBidResult> results
    ) {
        double roundedPrice = Math.round(bidPrice);
        try {
            AuctionService.BidResult bidResult = auctionService.placeBid(
                    String.valueOf(auctionId),
                    String.valueOf(effectiveCfg.bidderId()),
                    roundedPrice
            );

            if (bidResult != null) {
                autoBidDAO.logAutoBid(auctionId, effectiveCfg.bidderId(), roundedPrice);

                if (effectiveCfg.maxBid() - roundedPrice < 1e-9 || rawCfg.maxBid() - roundedPrice < 1e-9) {
                    String stopReason = (rawCfg.maxBid() - roundedPrice < 1e-9)
                            ? "Đấu giá tự động đã tắt vì đã đạt ngưỡng giá tối đa ("
                            + String.format("%,.0f", rawCfg.maxBid()) + " VNĐ)."
                            : "Đấu giá tự động đã tắt vì số dư khả dụng không đủ để tiếp tục nâng giá.";
                    deactivateAutoBid(itemId, effectiveCfg.bidderId(), stopReason);
                }

                results.add(new AutoBidResult(
                        effectiveCfg.bidderId(),
                        bidResult.getLeadingBidderUsername(),
                        roundedPrice,
                        true
                ));
                return true;
            }
        } catch (Exception e) {
            System.err.println("[AutoBid] Lỗi thực thi đặt giá tự động cho bidderId=" + effectiveCfg.bidderId() + ": " + e.getMessage());
        }
        return false;
    }

    public AutoBidResult processAutoBidForUser(int itemId, int bidderId, double currentHighestBid, double sessionStepPrice) {
        List<AutoBidResult> results = processAutoBid(itemId, currentHighestBid, sessionStepPrice, -1, "");
        for (int i = results.size() - 1; i >= 0; i--) {
            if (results.get(i).bidderId() == bidderId) {
                return results.get(i);
            }
        }
        return null;
    }

    private boolean isAuctionStillRunning(int itemId, int auctionId) {
        try {
            long endTimestamp = auctionDAO.findEndTime(itemId);
            if (endTimestamp < 0) return false;
            if (endTimestamp > 0) {
                if (endTimestamp < 10_000_000_000L) {
                    endTimestamp *= 1000L;
                }
                if (System.currentTimeMillis() > endTimestamp) {
                    return false;
                }
            }

            if (auctionId > 0) {
                Optional<Auction> auctionOpt = auctionDAO.findById(String.valueOf(auctionId));
                if (auctionOpt != null && auctionOpt.isPresent()) {
                    return auctionOpt.get().getStatus() == AuctionStatus.RUNNING;
                }
            }
            return true;
        } catch (Exception e) {
            System.err.println("[AutoBid] Lỗi kiểm tra thời gian phiên itemId=" + itemId + ": " + e.getMessage());
            return false;
        }
    }

    private void deactivateAutoBid(int itemId, int bidderId, String reason) {
        synchronized (getItemLock(itemId)) {
            try {
                int auctionId = parseAuctionId(itemId);
                autoBidDAO.deactivate(auctionId, bidderId);
                boolean removed = removeFromMemoryCache(itemId, bidderId);

                AutoBidDeactivationListener listener = deactivationListener;
                if (removed && listener != null && reason != null && !reason.isBlank()) {
                    listener.onAutoBidDeactivated(itemId, auctionId, bidderId, reason);
                }
            } catch (Exception e) {
                System.err.println("[AutoBid] Lỗi deactivate AutoBid (bidderId=" + bidderId + "): " + e.getMessage());
            }
        }
    }

    public void deactivateAllByAuction(int itemId) {
        synchronized (getItemLock(itemId)) {
            try {
                int auctionId = parseAuctionId(itemId);
                autoBidDAO.deactivateAllByAuction(auctionId);
                autoBidConfigs.remove(itemId);
                registrationOrder.remove(itemId);
                emptyItemCache.add(itemId);
            } catch (Exception e) {
                System.err.println("[AutoBid] Lỗi deactivateAllByAuction (itemId=" + itemId + "): " + e.getMessage());
            }
        }
    }

    private boolean removeFromMemoryCache(int itemId, int bidderId) {
        boolean removed = false;
        Map<Integer, AutoBidConfig> itemConfigs = autoBidConfigs.get(itemId);
        if (itemConfigs != null) {
            removed = itemConfigs.remove(bidderId) != null;
            if (itemConfigs.isEmpty()) {
                autoBidConfigs.remove(itemId);
                emptyItemCache.add(itemId);
            }
        }
        Map<Integer, Long> orderMap = registrationOrder.get(itemId);
        if (orderMap != null) {
            orderMap.remove(bidderId);
            if (orderMap.isEmpty()) {
                registrationOrder.remove(itemId);
            }
        }
        return removed;
    }

    private int parseAuctionId(int itemId) {
        String aid = auctionDAO.findAuctionIdByItemId(itemId);
        if (aid == null) throw new IllegalStateException("Không tìm thấy auction cho item: " + itemId);
        return Integer.parseInt(aid.trim());
    }

    private int parseLeaderId(String leaderStr) {
        if (leaderStr == null || leaderStr.isBlank()) {
            return -1;
        }
        try {
            return Integer.parseInt(leaderStr.trim());
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}