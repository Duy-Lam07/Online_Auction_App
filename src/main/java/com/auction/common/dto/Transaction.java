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

    private String type;
    private double amount;
    private String description;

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
        this.amount = finalPrice;
    }

    public static Transaction walletTx(int txId, String type, double amount, String description, String createdAt) {
        Transaction tx = new Transaction();
        tx.orderId = txId;
        tx.type = type;
        tx.amount = amount;
        tx.finalPrice = amount;
        tx.description = description;
        tx.productName = description;
        tx.status = "COMPLETED";
        tx.createdAt = createdAt;
        return tx;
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

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}