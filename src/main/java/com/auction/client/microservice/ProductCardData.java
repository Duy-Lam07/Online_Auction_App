package com.auction.client.microservice;

import java.time.LocalDateTime;

public class ProductCardData {
    private final double currentPrice;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private final String status;

    public ProductCardData(
            double currentPrice,
            LocalDateTime startTime,
            LocalDateTime endTime,
            String status
    ) {
        this.currentPrice = currentPrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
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