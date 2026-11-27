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

    // Sử dụng ConcurrentHashMap cho cả map cha và map con để đảm bảo Thread-safe tuyệt đối không cần lock đại cục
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

        //  Guard chặn giá trị âm hoặc bằng 0 để tránh vòng lặp vô hạn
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

            List<AutoBidResult> allResults = new ArrayList<>();
            boolean isFirstIteration = true;

            while (true) {
                if (isFirstIteration) {
                    double actualCurrentBid = auctionDAO.findCurrentBidByItemId(itemId);
                    if (actualCurrentBid > currentHighestBid) {
                        currentHighestBid = actualCurrentBid;
                        String newLeadingId = auctionDAO.findLeadingBidderId(itemId);
                        if (newLeadingId != null) {
                            try { leadingBidderId = Integer.parseInt(newLeadingId); } catch (Exception ignored) {}
                        }
                    }
                    isFirstIteration = false;
                }

                List<AutoBidConfig> configs = getAutoBidConfigs(itemId);
                if (configs.isEmpty()) break;

                List<AutoBidConfig> qualifiedConfigs = new ArrayList<>();
                for (AutoBidConfig cfg : configs) {
                    long balance = auctionDAO.getBidderBalance(cfg.bidderId());

                    //  Ép kiểu tường minh (double) cho balance để so sánh chính xác đơn vị tiền tệ
                    boolean canAffordNext = cfg.bidderId() == leadingBidderId
                            || (double) balance >= currentHighestBid + cfg.stepPrice();

                    if (cfg.maxBid() >= currentHighestBid && canAffordNext) {
                        qualifiedConfigs.add(cfg);
                    } else {
                        deactivateAutoBid(itemId, cfg.bidderId());
                    }
                }

                if (qualifiedConfigs.isEmpty()) {
                    try { autoBidDAO.deactivateAllByAuction(auctionId); } catch (Exception ignored) {}
                    break;
                }

                qualifiedConfigs.sort((c1, c2) -> Double.compare(c2.maxBid(), c1.maxBid()));
                AutoBidConfig top1 = qualifiedConfigs.get(0);

                if (top1.bidderId() == leadingBidderId) break;

                int winnerId = -1;
                double finalPrice = currentHighestBid;

                if (qualifiedConfigs.size() == 1) {
                    winnerId = top1.bidderId();
                    finalPrice = currentHighestBid + top1.stepPrice();
                    if (finalPrice > top1.maxBid()) {
                        deactivateAutoBid(itemId, top1.bidderId());
                        try { autoBidDAO.deactivateAllByAuction(auctionId); } catch (Exception ignored) {}
                        break;
                    }
                } else {
                    AutoBidConfig top2 = qualifiedConfigs.get(1);
                    winnerId = top1.bidderId();

                    if (top1.maxBid() > top2.maxBid()) {
                        finalPrice = Math.min(top1.maxBid(), top2.maxBid() + top1.stepPrice());
                    } else {
                        winnerId = (top2.bidderId() == leadingBidderId) ? top2.bidderId() : top1.bidderId();
                        finalPrice = top1.maxBid();
                    }

                    if (finalPrice < currentHighestBid + top1.stepPrice()) {
                        finalPrice = currentHighestBid + top1.stepPrice();
                    }
                }

                if (winnerId == -1 || finalPrice <= currentHighestBid) break;

                try {
                    AuctionService.BidResult bidResult = auctionService.placeBid(
                            String.valueOf(auctionId),
                            String.valueOf(winnerId),
                            finalPrice
                    );

                    if (bidResult == null) break;

                    autoBidDAO.logAutoBid(auctionId, winnerId, finalPrice);

                    //   so sánh == bằng khoảng cách Epsilon (1e-9) an toàn cho số thực double
                    if (Math.abs(top1.maxBid() - finalPrice) < 1e-9) {
                        deactivateAutoBid(itemId, top1.bidderId());
                    }

                    allResults.add(new AutoBidResult(
                            winnerId,
                            bidResult.getLeadingBidderUsername(),
                            finalPrice,
                            true
                    ));

                    currentHighestBid = finalPrice;
                    leadingBidderId = winnerId;
                    leadingBidderName = bidResult.getLeadingBidderUsername();

                } catch (Exception e) {
                    System.out.println("[AutoBid] Lỗi thực thi đặt giá cuối: " + e.getMessage());
                    break;
                }
            }

            return allResults;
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

    // Bỏ hoàn toàn khối synchronized(this) vì Map con cũng đã là ConcurrentHashMap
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

    //  parse thành công DB Id trước rồi mới xóa RAM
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