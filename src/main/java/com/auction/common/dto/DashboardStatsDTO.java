package com.auction.common.dto;

import java.io.Serializable;

public class DashboardStatsDTO implements  Serializable{
    private static final long serialVersionUID = 1L;

    private int totalAuctions;
    private int activeAuction;
    private int pendingAuction;
    private int completedAuctions;
    private long totalRevenue;

    public DashboardStatsDTO(
        int totalAuctions,
        int activeAuction,
        int pendingAuction,
        int completedAuctions,
        long totalRevenue
    ){
        this.totalAuctions = totalAuctions;
        this.activeAuction = activeAuction;
        this.pendingAuction = pendingAuction;
        this.completedAuctions = completedAuctions;
        this.totalRevenue = totalRevenue;
    }

    public int getTotalAuctions(){return totalAuctions;}
    public int getActiveAuction(){return activeAuction;}
    public int getPendingAuction(){return pendingAuction;}
    public int getCompleteAuctions(){return completedAuctions;}
    public long getTotalRevenue(){return totalRevenue;}
}
