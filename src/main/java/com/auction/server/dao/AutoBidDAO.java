package com.auction.server.dao;

import java.util.List;

public interface AutoBidDAO {

    void saveAutoBid(int auctionId, int bidderId, double maxBid, double stepPrice);

    List<AutoBidConfig> findAllActive();

    List<AutoBidConfig> findActiveByAuction(int auctionId);

    void deactivate(int auctionId, int bidderId);

    void deactivateAllByAuction(int auctionId);

    void logAutoBid(int auctionId, int bidderId, double bidAmount);


    record AutoBidConfig(
            int auctionId,
            int bidderId,
            double maxBid,
            double stepPrice
    ) {}

    record AutoBidResult(
            int bidderId,
            String bidderName,
            double bidAmount,
            boolean success
    ) {}
}