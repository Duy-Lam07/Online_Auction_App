package com.auction.server.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.DashboardStatsDTO;
import com.auction.common.moder.auctions.AuctionStatus;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.AuctionDAOImpl;
import com.auction.server.dao.UserDAO;
import com.auction.common.moder.users.Bidder;
import com.auction.common.moder.auctions.Auction;
import com.auction.common.dto.DashboardStatsDTO;

public class AuctionService {

    private static final ScheduledExecutorService STATUS_SCHEDULER = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "auction-status-scheduler");
        thread.setDaemon(true);
        return thread;
    });

    private static volatile AuctionService instance;

    public static volatile boolean disableBackgroundSync = false;

    private final AuctionDAO auctionDAO;
    private final UserDAO userDAO;

    // Private constructor cho singleton — chỉ getInstance() được phép gọi
    private AuctionService() {
        instance = this;
        this.auctionDAO = new AuctionDAOImpl();
        this.userDAO = new UserDAO();
        startBackgroundStatusSync();
    }

    // Public constructor với DI — reuse singleton nếu đã tồn tại
    public AuctionService(AuctionDAO auctionDAO, UserDAO userDAO) {
        this.auctionDAO = auctionDAO;
        this.userDAO = userDAO;
        if (instance == null) {
            synchronized (AuctionService.class) {
                if (instance == null) {
                    instance = this;
                    startBackgroundStatusSync();
                }
            }
        }
    }

    public static AuctionService getInstance() {
        if (instance == null) {
            synchronized (AuctionService.class) {
                if (instance == null) {
                    instance = new AuctionService();
                }
            }
        }
        return instance;
    }

    private void startBackgroundStatusSync() {
        if (disableBackgroundSync) {
            return;
        }
        STATUS_SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                refreshAllAuctionStatuses();
            } catch (Exception e) {
                System.err.println("Lỗi quét trạng thái phiên đấu giá ngầm: " + e.getMessage());
            }
        }, 0, 30, TimeUnit.SECONDS);
    }

    private void refreshAllAuctionStatuses() {
        auctionDAO.startEligibleAuctions();
        auctionDAO.finishExpiredAuctions();
    }

    public List<AuctionSummary> getOpenAuctionSummaries() {
        refreshAllAuctionStatuses();
        return auctionDAO.findOpenAuctionSummaries();
    }

    public List<AuctionSummary> getAllAuctionSummaries() {
        refreshAllAuctionStatuses();
        return auctionDAO.findAllAuctionSummaries();
    }

    public Auction getAuctionById(String auctionId) {
        refreshAllAuctionStatuses();
        return findAuctionOrThrow(auctionId);
    }

    public DashboardStatsDTO getDashboardStats() {
        refreshAllAuctionStatuses();
        return auctionDAO.getDashboardStats();
    }

    public String createAuction(Auction auction, String sellerId) {
        return createAuction(auction, sellerId, 0);
    }

    public String createAuction(Auction auction, String sellerId, double stepPrice) {
        if (auction == null) {
            throw new IllegalArgumentException("Phiên đấu giá không được null.");
        }
        if (sellerId == null || sellerId.isBlank()) {
            throw new IllegalArgumentException("Mã seller không được null hoặc rỗng.");
        }
        if (stepPrice < 0) {
            throw new IllegalArgumentException("Bước giá không được âm.");
        }

        String itemId = auction.getItem().getId();
        if (auctionDAO.existsByItemId(itemId)) {
            throw new IllegalStateException("Item này đã có phiên đấu giá đang hoạt động.");
        }

        return auctionDAO.createAuction(auction, sellerId, stepPrice);
    }


    public BidResult placeBid(String auctionId, String bidderId, double amount) {
        refreshAllAuctionStatuses();

        //  Validate trước khi chạm DB
        Auction auction = findAuctionOrThrow(auctionId);

        boolean isRunning = auction.getStatus() == AuctionStatus.RUNNING;
        boolean isTimeValid = LocalDateTime.now().isBefore(auction.getEndTime());

        if (!isRunning || !isTimeValid) {
            throw new IllegalStateException("Phiên đấu giá đã kết thúc hoặc chưa bắt đầu.");
        }

        Bidder bidder = findBidderOrThrow(bidderId);

        String previousLeadingBidderId = auction.getLeadingBidder() != null
                ? auction.getLeadingBidder().getId()
                : null;
        long previousHighestBid = Math.round(auction.getCurrentHighestBid());

        long previousLockedAmount = bidderId.equals(previousLeadingBidderId)
                ? previousHighestBid
                : 0;
        long newLockedAmount = Math.round(amount);
        long additionalLock = newLockedAmount - previousLockedAmount;

        // Đọc balance trước để fail-fast (tránh lock DB nếu rõ ràng không đủ tiền)
        long freshBalance = userDAO.getLatestBalance(bidderId);
        if (freshBalance < 0) {
            throw new IllegalArgumentException("Không thể đọc số dư tài khoản.");
        }
        if (additionalLock > freshBalance) {
            throw new IllegalArgumentException("Số dư không đủ để đặt giá");
        }

        LocalDateTime bidTime = LocalDateTime.now();

        // Tạo bản sao trạng thái để kiểm tra mà không ảnh hưởng object gốc
        auction.placeBid(bidder, amount, bidTime);

        boolean locked = false;
        try {
            if (!userDAO.lockBidFunds(bidder.getId(), newLockedAmount, previousLockedAmount)) {
                throw new IllegalArgumentException("Số dư không đủ để đặt giá (race condition detected).");
            }
            locked = true;

            auctionDAO.saveBidTransaction(auctionId, bidder.getId(), amount, bidTime);
            auctionDAO.updateCurrentBid(auctionId, auction.getCurrentHighestBid(), bidder.getId(), auction.getStatus());

        } catch (RuntimeException e) {
            // Nếu lock thành công nhưng ghi DB thất bại => release ngay để tránh fund bị kẹt
            if (locked && additionalLock > 0) {
                userDAO.releaseBidFunds(bidder.getId(), additionalLock);
            }
            throw e;
        }

        // Release tiền của người dẫn đầu cũ (vừa bị vượt giá)
        if (previousLeadingBidderId != null && !previousLeadingBidderId.equals(bidder.getId())) {
            userDAO.releaseBidFunds(previousLeadingBidderId, previousHighestBid);
        }

        return new BidResult(
                auctionId,
                auction.getCurrentHighestBid(),
                bidder.getId(),
                bidder.getUsername(),
                auction.getStatus(),
                bidTime
        );
    }

    public void startAuction(String auctionId) {
        refreshAllAuctionStatuses();
        Auction auction = findAuctionOrThrow(auctionId);
        auction.startAuction(LocalDateTime.now());
        auctionDAO.updateStatus(auctionId, auction.getStatus());
    }

    public void closeAuction(String auctionId) {
        Auction auction = findAuctionOrThrow(auctionId);
        auction.closeAuction(LocalDateTime.now(), true);
        auctionDAO.updateStatus(auctionId, auction.getStatus());
        auctionDAO.createOrdersForFinishedAuctions();
        auctionDAO.payWaitingOrders();
    }

    public void cancelAuction(String auctionId) {
        Auction auction = findAuctionOrThrow(auctionId);
        String leadingBidderId = auction.getLeadingBidder() != null ? auction.getLeadingBidder().getId() : null;
        long lockedAmount = Math.round(auction.getCurrentHighestBid());

        auction.cancelAuction();
        auctionDAO.updateStatus(auctionId, auction.getStatus());

        if (leadingBidderId != null && lockedAmount > 0) {
            userDAO.releaseBidFunds(leadingBidderId, lockedAmount);
        }
    }

    public void markAsPaid(String auctionId) {
        Auction auction = findAuctionOrThrow(auctionId);
        auction.markAsPaid();
        auctionDAO.markAsPaid(auctionId);
    }

    private Auction findAuctionOrThrow(String auctionId) {
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("Mã phiên đấu giá không được null hoặc rỗng.");
        }
        return auctionDAO.findById(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiên đấu giá: " + auctionId));
    }

    private Bidder findBidderOrThrow(String bidderId) {
        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException("Mã bidder không được null hoặc rỗng.");
        }
        Bidder bidder = userDAO.findBidderById(bidderId);
        if (bidder == null) {
            throw new IllegalArgumentException("Không tìm thấy người đấu giá: " + bidderId);
        }
        return bidder;
    }


    public Auction getFreshAuction(String auctionId) {
        return auctionDAO.findById(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiên"));
    }

    public List<AuctionSummary> getRecentSoldAuctions() {
        try {
            return auctionDAO.getRecentSoldAuctions();
        } catch (Exception e) {
            System.err.println("Lỗi khi lấy danh sách Ticker: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public static class BidResult {
        private final String auctionId;
        private final double currentHighestBid;
        private final String leadingBidderId;
        private final String leadingBidderUsername;
        private final AuctionStatus status;
        private final LocalDateTime bidTime;

        public BidResult(
                String auctionId,
                double currentHighestBid,
                String leadingBidderId,
                String leadingBidderUsername,
                AuctionStatus status,
                LocalDateTime bidTime
        ) {
            this.auctionId = auctionId;
            this.currentHighestBid = currentHighestBid;
            this.leadingBidderId = leadingBidderId;
            this.leadingBidderUsername = leadingBidderUsername;
            this.status = status;
            this.bidTime = bidTime;
        }

        public String getAuctionId() { return auctionId; }
        public double getCurrentHighestBid() { return currentHighestBid; }
        public String getLeadingBidderId() { return leadingBidderId; }
        public String getLeadingBidderUsername() { return leadingBidderUsername; }
        public AuctionStatus getStatus() { return status; }
        public LocalDateTime getBidTime() { return bidTime; }
    }
}