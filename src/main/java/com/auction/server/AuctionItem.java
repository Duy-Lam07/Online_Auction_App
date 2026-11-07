package com.auction.server;

public class AuctionItem {
    private int ID;
    private String name;
    private double curBid;

    public AuctionItem(int i, String n, double bid)
    {
        ID = i;
        name = n;
        curBid = bid;
    }
    public int getID()
    {
        return ID;
    }
    public String getName()
    {
        return name;
    }
    public double getCurBid()
    {
        return curBid;
    }
}
