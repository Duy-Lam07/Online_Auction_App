package com.auction.common.moder.auctions;

import com.auction.common.moder.users.Bidder;

import java.time.LocalDateTime;

public class BidTransaction {
    private final String bidderId;
    private final String bidderUsername;
    private final double amount;
    private final LocalDateTime bidTime;
    public BidTransaction(Bidder bidder, double amount, LocalDateTime bidTime){
        if(bidder == null){
            throw new IllegalArgumentException("Bidder không được null.");
        }
        if(amount <= 0){
            throw new IllegalArgumentException("Số tiền bid phải lớn hơn 0.");
        }
        if(bidTime == null){
            throw new IllegalArgumentException("Thời gian bid không được null.");
        }
        this.bidderId = bidder.getId();
        this.bidderUsername = bidder.getUsername();
        this.amount = amount;
        this.bidTime = bidTime;
    }
    public String getBidderId(){
        return bidderId;
    }
    public String getBidderUsername(){
        return bidderUsername;
    }
    public double getAmount(){
        return amount;
    }
    public LocalDateTime getBidTime(){
        return bidTime;
    }
    @Override 
    public String toString(){
        return "Bidtransaction{" +
                "bidderId=' " + bidderUsername + '\'' +
                ", amount=" + amount +
                ", bidTime=" + bidTime +
                '}';
    }
}
