package com.auction.common.dto;

import java.io.Serializable;

public class AuctionSummary implements Serializable {
    private String auctionId;
    private final String itemId;
    private final String itemName;
    private final String description;
    private final String category;
    private final String imageUrl;
    private final double startingPrice;

    private double currentHighestBid;
    private String leadingBidderUsername;

    private final double stepPrice;
    private final String startTime;
    private final String endTime;
    private final String status;
    private int bidCount;

    public AuctionSummary(
            String auctionId, String itemId, String itemName, String description,
            String category, String imageUrl, double startingPrice, double currentHighestBid,
            double stepPrice, String startTime, String endTime, String status, String leadingBidderUsername
    ) {
        this.auctionId = auctionId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.description = description;
        this.category = category;
        this.imageUrl = imageUrl;
        this.startingPrice = startingPrice;
        this.currentHighestBid = currentHighestBid;
        this.stepPrice = stepPrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.leadingBidderUsername = leadingBidderUsername;
    }

    //  Setter
    public void setAuctionId(String auctionId) { this.auctionId = auctionId; }
    public void setCurrentHighestBid(double currentHighestBid) { this.currentHighestBid = currentHighestBid; }
    public void setLeadingBidderUsername(String leadingBidderUsername) { this.leadingBidderUsername = leadingBidderUsername; }
    public void setBidCount(int bidCount) { this.bidCount = bidCount; }

    // Getter
    public int getBidCount() { return bidCount; }
    public String getAuctionId() { return auctionId; }
    public String getItemId() { return itemId; }
    public String getItemName() { return itemName; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public String getImageUrl() { return imageUrl; }
    public double getStartingPrice() { return startingPrice; }
    public double getCurrentHighestBid() { return currentHighestBid; }
    public double getStepPrice() { return stepPrice; }
    public String getStartTime() { return startTime; }
    public String getEndTime() { return endTime; }
    public String getStatus() { return status; }
    public String getLeadingBidderUsername() { return leadingBidderUsername; }
}
