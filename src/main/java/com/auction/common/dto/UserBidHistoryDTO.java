package com.auction.common.dto;

public class UserBidHistoryDTO {
    private String itemName;
    private double userBidAmount;
    private double finalPrice;
    private String result;
    private String endTime;
    private String sellerUsername;

    public UserBidHistoryDTO() {}

    public UserBidHistoryDTO(
            String itemName,
            double userBidAmount,
            double finalPrice,
            String result,
            String endTime,
            String sellerUsername
    ) {
        this.itemName = itemName;
        this.userBidAmount = userBidAmount;
        this.finalPrice = finalPrice;
        this.result = result;
        this.endTime = endTime;
        this.sellerUsername = sellerUsername;
    }

    public String getItemName() { return itemName; }
    public double getUserBidAmount() { return userBidAmount; }
    public double getFinalPrice() { return finalPrice; }
    public String getResult() { return result; }
    public String getEndTime() { return endTime; }
    public String getSellerUsername() { return sellerUsername; }
}