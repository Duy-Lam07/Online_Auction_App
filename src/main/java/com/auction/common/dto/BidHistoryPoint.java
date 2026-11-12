package com.auction.common.dto;

import java.io.Serializable;

public class BidHistoryPoint implements Serializable{
    private final double amount;
    private final String bidTime;
    private final String bidderUsername;

    public BidHistoryPoint(double mamount, String bidTime, String bidderUsername, double amount){
        this.amount = amount;
        this.bidTime = bidTime;
        this.bidderUsername = bidderUsername;
    }

    public double getAmount(){return amount;}
    public String getBidTime(){return bidTime;}
    public String getBidderUsername(){return bidderUsername;}
}
