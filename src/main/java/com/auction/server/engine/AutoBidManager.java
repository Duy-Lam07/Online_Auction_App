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
        return itemConfigs != null ? itemConfigs.get(bidderId) : null;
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
                String newLeadingId = auctionDAO.findLeadingBidderId(itemId);
                if (newLeadingId != null) {
                    try {
                        leadingBidderId = Integer.parseInt(newLeadingId);
                    } catch (Exception ignored) {
                    }
                }
            }

            List<AutoBidConfig> configs = getAutoBidConfigs(itemId);
            if (configs.isEmpty()) {
                return Collections.emptyList();
            }

            List<AutoBidConfig> qualifiedConfigs = new ArrayList<>();
            for (AutoBidConfig cfg : configs) {
                long balance = auctionDAO.getBidderBalance(cfg.bidderId());
                double effectiveMax = Math.min(cfg.maxBid(), (double) balance);
                double nextBidAmount = currentHighestBid + cfg.stepPrice();
                boolean canCompete = (cfg.bidderId() == leadingBidderId && effectiveMax >= currentHighestBid)
                        || (cfg.bidderId() != leadingBidderId && effectiveMax >= nextBidAmount);

                if (canCompete) {
                    qualifiedConfigs.add(new AutoBidConfig(
                            cfg.auctionId(), cfg.bidderId(), effectiveMax, cfg.stepPrice()
                    ));
                } else if (cfg.bidderId() != leadingBidderId) {
                    deactivateAutoBid(itemId, cfg.bidderId());
                }
            }

            if (qualifiedConfigs.isEmpty()) {
                return Collections.emptyList();
            }

            final int currentLeader = leadingBidderId;
            qualifiedConfigs.sort((a, b) -> {
                int cmp = Double.compare(b.maxBid(), a.maxBid());
                if (cmp != 0) return cmp;
                if (a.bidderId() == currentLeader) return -1;
                if (b.bidderId() == currentLeader) return 1;
                return Integer.compare(a.bidderId(), b.bidderId());
            });

            AutoBidConfig top1 = qualifiedConfigs.get(0);
            List<AutoBidResult> allResults = new ArrayList<>();

            // Trường hợp chỉ có 1 auto-bidder đủ điều kiện
            if (qualifiedConfigs.size() == 1) {
                if (top1.bidderId() == leadingBidderId) {
                    return Collections.emptyList();
                }
                double targetPrice = currentHighestBid + top1.stepPrice();
                if (targetPrice <= currentHighestBid || targetPrice > top1.maxBid() + 1e-9) {
                    deactivateAutoBid(itemId, top1.bidderId());
                    return Collections.emptyList();
                }
                executeSingleAutoBid(itemId, auctionId, top1, targetPrice, allResults);
                return allResults;
            }

            // Trường hợp có >= 2 auto-bidder cạnh tranh: tính thẳng mức giá thắng cuối cùng
            AutoBidConfig top2 = qualifiedConfigs.get(1);
            double targetPrice = (top1.maxBid() > top2.maxBid())
                    ? Math.min(top1.maxBid(), top2.maxBid() + top1.stepPrice())
                    : top1.maxBid();

            for (int i = 1; i < qualifiedConfigs.size(); i++) {
                deactivateAutoBid(itemId, qualifiedConfigs.get(i).bidderId());
            }

            if (targetPrice <= currentHighestBid || targetPrice > top1.maxBid() + 1e-9) {
                return Collections.emptyList();
            }

            // Nếu top1 đang dẫn đầu, để top2 đặt 1 lượt trung gian trước rồi top1 chốt giá cuối
            if (top1.bidderId() == leadingBidderId) {
                double challengerPrice = (top1.maxBid() > top2.maxBid())
                        ? top2.maxBid()
                        : Math.max(currentHighestBid + top2.stepPrice(), top2.maxBid() - top1.stepPrice());

                if (challengerPrice > currentHighestBid && challengerPrice < targetPrice) {
                    executeSingleAutoBid(itemId, auctionId, top2, challengerPrice, allResults);
                } else {
                    // Không còn khoảng trống bước giá cho top1 vượt lên -> top2 đặt mức trần
                    executeSingleAutoBid(itemId, auctionId, top2, top2.maxBid(), allResults);
                    deactivateAutoBid(itemId, top1.bidderId());
                    return allResults;
                }
            }

            executeSingleAutoBid(itemId, auctionId, top1, targetPrice, allResults);
            return allResults;
        }
    }

    private void executeSingleAutoBid(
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
            }
        } catch (Exception e) {
            System.out.println("[AutoBid] Lỗi thực thi đặt giá tự động: " + e.getMessage());
        }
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
            return results.get(0);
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