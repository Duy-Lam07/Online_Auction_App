package com.auction.common;

import java.io.Serializable;

public class AdminRecordDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final String productName;
    private final String category;
    private final double currentPrice;
    private final String sellerName;
    private final String status;
    private final String endTime;

    public AdminRecordDTO(int id, String productName, String category,
                          double currentPrice, String sellerName,
                          String status, String endTime) {
        this.id = id;
        this.productName = productName;
        this.category = category;
        this.currentPrice = currentPrice;
        this.sellerName = sellerName;
        this.status = status;
        this.endTime = endTime;
    }

    public int getId() { return id; }
    public String getProductName() { return productName; }
    public String getCategory() { return category; }
    public double getCurrentPrice() { return currentPrice; }
    public String getSellerName() { return sellerName; }
    public String getStatus() { return status; }
    public String getEndTime() { return endTime; }
}