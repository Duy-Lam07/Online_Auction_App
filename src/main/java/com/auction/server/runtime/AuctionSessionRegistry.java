package com.auction.server.runtime;

import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.AuctionItemDAO;
import com.auction.server.engine.AuctionSession;

import java.util.Collection;
import java.util.Map;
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
        // lấy giá hiện tại
        double currentBid = auctionDAO.findCurrentBidByItemId(itemId);
        if (currentBid < 0) {
            currentBid = auctionItemDAO.getCurrentBid(itemId);
        }
        if (currentBid < 0) {
            currentBid = 0;
        }

        // lấy thời gian kết thúc của phiên đấu giá từ DB
        long endTimeMillis = getEndTimeFromDB(itemId);

        // Khởi tạo Session
        return new AuctionSession("S" + itemId, itemId, currentBid, endTimeMillis);
    }


    private long getEndTimeFromDB(int itemId) {
        try {
            // Tùy thuộc vào thiết kế DB, gọi hàm DAO tương ứng.
            java.sql.Timestamp endTime = auctionItemDAO.getEndTimeByItemId(itemId);

            if (endTime != null) {
                return endTime.getTime();
            }
        } catch (Exception e) {
            System.err.println("Lỗi khi lấy thời gian kết thúc cho item " + itemId + ": " + e.getMessage());
        }

        // Nếu không có dữ liệu, mặc định cho phiên kết thúc sau 1 giờ tính từ lúc tạo
        return System.currentTimeMillis() + (60 * 60 * 1000L);
    }
}