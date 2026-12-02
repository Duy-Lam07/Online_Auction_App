package com.auction.server.runtime;

import com.auction.common.model.auctions.Auction;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.AuctionItemDAO;
import com.auction.server.engine.AuctionSession;

import java.time.ZoneId;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class AuctionSessionRegistry {
    private final Map<Integer, AuctionSession> sessions = new ConcurrentHashMap<>();
    private final AuctionDAO auctionDAO;
    private final AuctionItemDAO auctionItemDAO;

    public AuctionSessionRegistry(AuctionDAO auctionDAO, AuctionItemDAO auctionItemDAO) {
        this.auctionDAO = auctionDAO;
        this.auctionItemDAO = auctionItemDAO;
    }

    AuctionSession get(int itemId) {
        return sessions.get(itemId);
    }

    AuctionSession getOrCreate(int itemId) {
        return sessions.computeIfAbsent(itemId, this::createSession);
    }

    Collection<AuctionSession> all() {
        return sessions.values();
    }

    void remove(int itemId) {
        sessions.remove(itemId);
    }

    private AuctionSession createSession(int itemId) {
        double currentBid = -1;
        String leadingBidderId = null;
        String leadingBidderUsername = "NONE";
        long endTimeMillis = -1;

        try {
            Optional<Auction> latestAuctionOpt = auctionDAO.findLatestByItemId(String.valueOf(itemId));
            if (latestAuctionOpt.isPresent()) {
                Auction latest = latestAuctionOpt.get();
                currentBid = latest.getCurrentHighestBid();
                if (latest.getLeadingBidder() != null) {
                    leadingBidderId = latest.getLeadingBidder().getId();
                    leadingBidderUsername = latest.getLeadingBidder().getUsername();
                }
                if (latest.getEndTime() != null) {
                    endTimeMillis = latest.getEndTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                }
            }
        } catch (Exception e) {
            System.err.println("Lỗi nạp chi tiết auction từ DB cho item " + itemId + ": " + e.getMessage());
        }

        if (currentBid < 0) {
            currentBid = auctionDAO.findCurrentBidByItemId(itemId);
        }
        if (currentBid < 0) {
            currentBid = auctionItemDAO.getCurrentBid(itemId);
        }
        if (currentBid < 0) {
            currentBid = 0;
        }

        if (leadingBidderId == null || leadingBidderId.isBlank()) {
            leadingBidderId = auctionDAO.findLeadingBidderId(itemId);
        }

        if (endTimeMillis <= 0) {
            endTimeMillis = getEndTimeFromDB(itemId);
        }

        AuctionSession session = new AuctionSession("S" + itemId, itemId, currentBid, endTimeMillis);
        session.restoreLeadingBidder(leadingBidderId, leadingBidderUsername);
        return session;
    }

    private long getEndTimeFromDB(int itemId) {
        try {
            long daoEndTime = auctionDAO.findEndTime(itemId);
            if (daoEndTime > 0) {
                return daoEndTime;
            }

            java.sql.Timestamp endTime = auctionItemDAO.getEndTimeByItemId(itemId);
            if (endTime != null) {
                return endTime.getTime();
            }
        } catch (Exception e) {
            System.err.println("Lỗi khi lấy thời gian kết thúc cho item " + itemId + ": " + e.getMessage());
        }

        return System.currentTimeMillis() + (60 * 60 * 1000L);
    }
}