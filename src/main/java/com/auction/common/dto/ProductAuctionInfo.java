package com.auction.common.dto;

import java.time.LocalDateTime;

public class ProductAuctionInfo {
    private final String itemId;
    private final double currentPrice;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private final String status;

    public ProductAuctionInfo(
            String itemId,
            double currentPrice,
            LocalDateTime startTime,
            LocalDateTime endTime,
            String status
    ) {
        this.itemId = itemId;
        this.currentPrice = currentPrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
    }

    public String getItemId() {
        return itemId;
    }

    public double getCurrentPrice() {
        return currentPrice;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public String getStatus() {
        return status;
    }
}
