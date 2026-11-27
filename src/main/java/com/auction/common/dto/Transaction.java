package com.auction.common.dto;

import java.io.Serializable;

public class Transaction implements Serializable {
    private int orderId;
    private int auctionId;
    private String productName;
    private String sellerId;
    private String winnerId;
    private double finalPrice;
    private String status;
    private String createdAt;

    // Constructor rỗng (Bắt buộc phải có để thư viện Gson có thể parse JSON)
    public Transaction() {
    }

    public Transaction(int orderId, int auctionId, String productName, String sellerId,
                       String winnerId, double finalPrice, String status, String createdAt) {
        this.orderId = orderId;
        this.auctionId = auctionId;
        this.productName = productName;
        this.sellerId = sellerId;
        this.winnerId = winnerId;
        this.finalPrice = finalPrice;
        this.status = status;
        this.createdAt = createdAt;
    }

    public int getOrderId() { return orderId; }
    public void setOrderId(int orderId) { this.orderId = orderId; }

    public int getAuctionId() { return auctionId; }
    public void setAuctionId(int auctionId) { this.auctionId = auctionId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public String getSellerId() { return sellerId; }
    public void setSellerId(String sellerId) { this.sellerId = sellerId; }

    public String getWinnerId() { return winnerId; }
    public void setWinnerId(String winnerId) { this.winnerId = winnerId; }

    public double getFinalPrice() { return finalPrice; }
    public void setFinalPrice(double finalPrice) { this.finalPrice = finalPrice; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}