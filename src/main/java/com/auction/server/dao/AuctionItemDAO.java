package com.auction.server.dao;

import com.auction.server.AuctionItem;
import java.util.List;

public interface AuctionItemDAO {
     List<AuctionItem> getAllOpenItems();
    double getCurrentBid(int itemId);
    boolean updateBid(int itemId, double newBid);
    double getStepPriceByItemId(int itemId);
    java.sql.Timestamp getEndTimeByItemId(int itemId);
}