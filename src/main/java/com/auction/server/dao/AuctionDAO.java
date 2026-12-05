package com.auction.server.dao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.BidHistoryPoint;
import com.auction.common.dto.DashboardStatsDTO;
import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.dto.UserBidHistoryDTO;
import com.auction.common.model.auctions.Auction;
import com.auction.common.model.auctions.AuctionStatus;

public interface AuctionDAO {
    record PaymentNotification(
            int orderId,
            int auctionId,
            int sellerId,
            int winnerId,
            long finalPrice
    ) {}

    record AuctionResultNotification(
            int auctionId,
            int itemId,
            String itemName,
            int sellerId,
            int winnerId,
            String winnerUsername,
            long finalPrice
    ) {}

    List<AuctionSummary> findAllAuctionSummaries();

    List<AuctionSummary> getRecentSoldAuctions();

    String createAuction(Auction auction, String sellerId);

    String createAuction(Auction auction, String sellerId, double stepPrice);

    Optional<Auction> findById(String auctionId);

    Optional<Auction> findOpenByItemId(String itemId);

    Optional<Auction> findLatestByItemId(String itemId);

    Map<String, ProductAuctionInfo> findLatestAuctionInfoByItemIds(List<String> itemIds);

    void updateStatus(String auctionId, AuctionStatus status);

    void updateCurrentBid(
            String auctionId,
            double currentHighestBid,
            String leadingBidderId,
            AuctionStatus status
    );

    void saveBidTransaction(
            String auctionId,
            String bidderId,
            double amount,
            LocalDateTime bidTime
    );

    List<BidHistoryPoint> findBidHistoryByAuctionId(String auctionId);

    List<UserBidHistoryDTO> findUserBidHistory(String userId);

    void markAsPaid(String auctionId);

    boolean existsByItemId(String itemId);

    List<AuctionSummary> findOpenAuctionSummaries();

    void finishExpiredAuctions();
    List<AuctionResultNotification> findFinishedAuctionNotificationsPendingOrder();
    void createOrdersForFinishedAuctions();
    List<PaymentNotification> payWaitingOrders();

    boolean syncBidFromSession(int itemId, double newBid, String leadingBidderId);

    double findCurrentBidByItemId(int itemId);

    long findEndTime(int itemId);

    String findAuctionIdByItemId(int itemId);

    int findItemIdByAuctionId(int auctionId);

    boolean updateOpenAuctionByItemId(
            String itemId,
            double startingPrice,
            double stepPrice,
            LocalDateTime startTime,
            LocalDateTime endTime
    );

    DashboardStatsDTO getDashboardStats();

    String findLeadingBidderId(int itemId);

    long getBidderBalance(int bidderId);

    void startEligibleAuctions();

    void updateEndTime(String auctionId, java.sql.Timestamp newEndTime);

    String getEndTimeByItemId(int itemId);

    String getStartTimeByItemId(int itemId);

    boolean approvePendingAuction(String auctionId, String itemId);

    boolean rejectPendingAuction(String auctionId, String itemId);
}