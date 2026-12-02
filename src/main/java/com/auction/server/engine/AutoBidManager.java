package com.auction.server.engine;

import com.auction.server.service.AuctionService;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.AuctionDAOImpl;
import com.auction.server.dao.AutoBidDAO;
import com.auction.server.dao.AutoBidDAOImpl;
import com.auction.server.dao.AutoBidDAO.AutoBidConfig;
import com.auction.server.dao.AutoBidDAO.AutoBidResult;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class AutoBidManager {

    private static final int MAX_SIMULATION_ROUNDS = 100_000;
    private static AutoBidManager instance;

    private final Map<Integer, Map<Integer, AutoBidConfig>> autoBidConfigs = new ConcurrentHashMap<>();
    private final Map<Integer, Object> itemLocks = new ConcurrentHashMap<>();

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

    private Object getItemLock(int itemId) {
        return itemLocks.computeIfAbsent(itemId, k -> new Object());
    }

    private void loadFromDatabase() {
        for (AutoBidConfig cfg : autoBidDAO.findAllActive()) {
            int itemId = auctionDAO.findItemIdByAuctionId(cfg.auctionId());
            if (itemId <= 0) continue;
            autoBidConfigs
                    .computeIfAbsent(itemId, k -> new ConcurrentHashMap<>())
                    .put(cfg.bidderId(), cfg);
        }
    }

    public boolean registerAutoBid(int itemId, int bidderId, double maxBid, double autoBidStep, double sessionStepPrice) {
        System.out.println("[AutoBid] Nhận yêu cầu đăng ký: itemId=" + itemId + ", bidderId=" + bidderId + ", maxBid=" + maxBid + ", bước nâng=" + autoBidStep);

        if (autoBidStep <= 0 || sessionStepPrice <= 0) {
            System.out.println("[AutoBid] -> ĐĂNG KÝ THẤT BẠI: Bước giá phải lớn hơn 0.");
            return false;
        }

        if (maxBid <= autoBidStep) {
            System.out.println("[AutoBid] -> ĐĂNG KÝ THẤT BẠI: Giá tối đa (maxBid=" + maxBid + ") không được nhỏ hơn hoặc bằng bước nâng (autoBidStep=" + autoBidStep + ").");
            return false;
        }

        if (autoBidStep < sessionStepPrice) {
            System.out.println("[AutoBid] -> ĐĂNG KÝ THẤT BẠI: Bước nâng người dùng nhập (autoBidStep=" + autoBidStep + ") thấp hơn bước giá tối thiểu của phiên (sessionStepPrice=" + sessionStepPrice + ").");
            return false;
        }

        int auctionId;
        try {
            auctionId = parseAuctionId(itemId);
        } catch (Exception e) {
            System.out.println("[AutoBid] -> ĐĂNG KÝ THẤT BẠI: Lỗi parseAuctionId từ itemId=" + itemId + ". Chi tiết: " + e.getMessage());
            return false;
        }

        autoBidConfigs
                .computeIfAbsent(itemId, k -> new ConcurrentHashMap<>())
                .put(bidderId, new AutoBidConfig(auctionId, bidderId, maxBid, autoBidStep));

        try {
            autoBidDAO.saveAutoBid(auctionId, bidderId, maxBid, autoBidStep);
            System.out.println("[AutoBid] -> ĐĂNG KÝ THÀNH CÔNG: Đã lưu RAM và ghi nhận vào Database cho bidderId=" + bidderId);
        } catch (Exception e) {
            System.out.println("[AutoBid] -> CẢNH BÁO: Đã lưu RAM thành công nhưng lỗi ghi Database: " + e.getMessage());
        }

        return true;
    }

    public void cancelAutoBid(int itemId, int bidderId) {
        Map<Integer, AutoBidConfig> itemConfigs = autoBidConfigs.get(itemId);
        if (itemConfigs != null) {
            itemConfigs.remove(bidderId);
        }
        try {
            int auctionId = parseAuctionId(itemId);
            autoBidDAO.deactivate(auctionId, bidderId);
        } catch (Exception e) {
            System.out.println("AutoBidManager lỗi hủy: " + e.getMessage());
        }
    }

    public AutoBidConfig getAutoBidConfig(int itemId, int bidderId) {
        Map<Integer, AutoBidConfig> itemConfigs = autoBidConfigs.get(itemId);
        AutoBidConfig inRam = itemConfigs != null ? itemConfigs.get(bidderId) : null;
        if (inRam != null) {
            return inRam;
        }

        try {
            int auctionId = parseAuctionId(itemId);
            for (AutoBidConfig cfg : autoBidDAO.findActiveByAuction(auctionId)) {
                autoBidConfigs
                        .computeIfAbsent(itemId, k -> new ConcurrentHashMap<>())
                        .put(cfg.bidderId(), cfg);
                if (cfg.bidderId() == bidderId) {
                    return cfg;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public List<AutoBidConfig> getAutoBidConfigs(int itemId) {
        Map<Integer, AutoBidConfig> itemConfigs = autoBidConfigs.get(itemId);
        if (itemConfigs == null || itemConfigs.isEmpty()) {
            return Collections.emptyList();
        }
        return new ArrayList<>(itemConfigs.values());
    }

    public List<AutoBidResult> processAutoBid(
            int itemId,
            double currentHighestBid,
            double sessionStepPrice,
            int leadingBidderId,
            String leadingBidderName
    ) {
        Object lock = getItemLock(itemId);
        synchronized (lock) {
            if (!isAuctionStillRunning(itemId)) {
                deactivateAllByAuction(itemId);
                return Collections.emptyList();
            }

            int auctionId;
            try {
                auctionId = parseAuctionId(itemId);
            } catch (Exception e) {
                return Collections.emptyList();
            }

            double actualCurrentBid = auctionDAO.findCurrentBidByItemId(itemId);
            if (actualCurrentBid > currentHighestBid) {
                currentHighestBid = actualCurrentBid;
            }
            String actualLeaderStr = auctionDAO.findLeadingBidderId(itemId);
            if (actualLeaderStr != null && !actualLeaderStr.isBlank()) {
                try {
                    leadingBidderId = Integer.parseInt(actualLeaderStr);
                } catch (Exception ignored) {
                }
            }

            List<AutoBidConfig> rawConfigs = getAutoBidConfigs(itemId);
            if (rawConfigs.isEmpty()) {
                return Collections.emptyList();
            }

            // Tính toán ngưỡng trần khả dụng thực tế (tối thiểu giữa maxBid và số dư ví)
            Map<Integer, AutoBidConfig> effectiveConfigs = new HashMap<>();
            for (AutoBidConfig cfg : rawConfigs) {
                long balance = auctionDAO.getBidderBalance(cfg.bidderId());
                double effectiveMax = Math.min(cfg.maxBid(), (double) balance);
                effectiveConfigs.put(cfg.bidderId(), new AutoBidConfig(
                        cfg.auctionId(), cfg.bidderId(), effectiveMax, cfg.stepPrice()
                ));
            }

            int initialLeaderId = leadingBidderId;
            double simBid = currentHighestBid;
            int simLeaderId = initialLeaderId;
            int previousSimLeaderId = -1;
            double previousSimBid = -1;

            Map<Integer, Double> peakBidByUser = new HashMap<>();
            Set<Integer> exhaustedUsers = new HashSet<>();

            // Mô phỏng cuộc đua nâng giá trong RAM để tìm kết quả cuối cùng mà không giới hạn 100 bước DB
            int rounds = 0;
            while (rounds < MAX_SIMULATION_ROUNDS) {
                rounds++;
                List<AutoBidConfig> challengers = new ArrayList<>();

                for (AutoBidConfig cfg : effectiveConfigs.values()) {
                    if (cfg.bidderId() == simLeaderId || exhaustedUsers.contains(cfg.bidderId())) {
                        continue;
                    }
                    double nextBidAmount = simBid + cfg.stepPrice();
                    if (cfg.maxBid() + 1e-9 >= nextBidAmount) {
                        challengers.add(cfg);
                    } else {
                        exhaustedUsers.add(cfg.bidderId());
                    }
                }

                if (challengers.isEmpty()) {
                    break;
                }

                challengers.sort((a, b) -> {
                    int cmp = Double.compare(b.maxBid(), a.maxBid());
                    if (cmp != 0) return cmp;
                    cmp = Double.compare(a.stepPrice(), b.stepPrice());
                    if (cmp != 0) return cmp;
                    return Integer.compare(a.bidderId(), b.bidderId());
                });

                AutoBidConfig nextBidder = challengers.get(0);
                double nextPrice = simBid + nextBidder.stepPrice();

                if (nextPrice <= simBid || nextPrice > nextBidder.maxBid() + 1e-9) {
                    exhaustedUsers.add(nextBidder.bidderId());
                    continue;
                }

                previousSimLeaderId = simLeaderId;
                previousSimBid = simBid;

                simBid = nextPrice;
                simLeaderId = nextBidder.bidderId();
                peakBidByUser.put(simLeaderId, simBid);
            }

            // Hủy kích hoạt các cấu hình không còn đủ khả năng theo giá mới
            for (int exhaustedBidderId : exhaustedUsers) {
                deactivateAutoBid(itemId, exhaustedBidderId);
            }

            if (simLeaderId == initialLeaderId || !peakBidByUser.containsKey(simLeaderId)) {
                return Collections.emptyList();
            }

            List<AutoBidResult> allResults = new ArrayList<>();

            // Nếu có người về nhì đẩy giá lên trước khi người thắng chốt hạ, ghi nhận bước đẩy giá đỉnh của người về nhì
            if (previousSimLeaderId > 0
                    && previousSimLeaderId != initialLeaderId
                    && previousSimLeaderId != simLeaderId
                    && previousSimBid > currentHighestBid) {
                AutoBidConfig runnerUpCfg = effectiveConfigs.get(previousSimLeaderId);
                if (runnerUpCfg != null) {
                    executeSingleAutoBid(itemId, auctionId, runnerUpCfg, previousSimBid, allResults);
                }
            }

            // Ghi nhận lệnh đặt giá chiến thắng cuối cùng của người dẫn đầu
            AutoBidConfig winnerCfg = effectiveConfigs.get(simLeaderId);
            if (winnerCfg != null) {
                boolean placed = executeSingleAutoBid(itemId, auctionId, winnerCfg, simBid, allResults);
                if (!placed) {
                    deactivateAutoBid(itemId, simLeaderId);
                }
            }

            return allResults;
        }
    }

    private boolean executeSingleAutoBid(
            int itemId,
            int auctionId,
            AutoBidConfig bidderCfg,
            double bidPrice,
            List<AutoBidResult> results
    ) {
        try {
            AuctionService.BidResult bidResult = auctionService.placeBid(
                    String.valueOf(auctionId),
                    String.valueOf(bidderCfg.bidderId()),
                    bidPrice
            );

            if (bidResult != null) {
                autoBidDAO.logAutoBid(auctionId, bidderCfg.bidderId(), bidPrice);

                if (Math.abs(bidderCfg.maxBid() - bidPrice) < 1e-9) {
                    deactivateAutoBid(itemId, bidderCfg.bidderId());
                }

                results.add(new AutoBidResult(
                        bidderCfg.bidderId(),
                        bidResult.getLeadingBidderUsername(),
                        bidPrice,
                        true
                ));
                return true;
            }
        } catch (Exception e) {
            System.out.println("[AutoBid] Lỗi thực thi đặt giá tự động: " + e.getMessage());
        }
        return false;
    }

    public AutoBidResult processAutoBidForUser(int itemId, int bidderId, double currentHighestBid, double sessionStepPrice) {
        int actualLeadingBidderId = -1;
        try {
            String leadingIdStr = auctionDAO.findLeadingBidderId(itemId);
            if (leadingIdStr != null && !leadingIdStr.isBlank()) {
                actualLeadingBidderId = Integer.parseInt(leadingIdStr);
            }
        } catch (Exception ignored) {}

        List<AutoBidResult> results = processAutoBid(itemId, currentHighestBid, sessionStepPrice, actualLeadingBidderId, "");
        if (!results.isEmpty()) {
            return results.get(results.size() - 1);
        }
        return null;
    }

    private boolean isAuctionStillRunning(int itemId) {
        try {
            long endTimestamp = auctionDAO.findEndTime(itemId);
            if (endTimestamp < 0) return false;
            if (endTimestamp == 0) return true;
            return System.currentTimeMillis() <= endTimestamp;
        } catch (Exception e) {
            return false;
        }
    }

    private void deactivateAutoBid(int itemId, int bidderId) {
        Map<Integer, AutoBidConfig> itemConfigs = autoBidConfigs.get(itemId);
        if (itemConfigs != null) {
            itemConfigs.remove(bidderId);
        }
        try {
            int auctionId = parseAuctionId(itemId);
            autoBidDAO.deactivate(auctionId, bidderId);
        } catch (Exception ignored) {}
    }

    public void deactivateAllByAuction(int itemId) {
        int auctionId;
        try {
            auctionId = parseAuctionId(itemId);
        } catch (Exception e) {
            System.err.println("[AutoBid] Không thể resolve auctionId từ itemId=" + itemId + ". Tiến hành xóa RAM khẩn cấp: " + e.getMessage());
            autoBidConfigs.remove(itemId);
            return;
        }

        autoBidConfigs.remove(itemId);

        try {
            autoBidDAO.deactivateAllByAuction(auctionId);
        } catch (Exception ignored) {}
    }

    private int parseAuctionId(int itemId) {
        String aid = auctionDAO.findAuctionIdByItemId(itemId);
        if (aid == null) throw new IllegalStateException("Không tìm thấy auction cho item: " + itemId);
        return Integer.parseInt(aid);
    }
}