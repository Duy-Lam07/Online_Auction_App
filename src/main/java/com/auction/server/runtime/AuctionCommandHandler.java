package com.auction.server.runtime;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.AuctionItemDAO;
import com.auction.server.dao.AutoBidDAO;
import com.auction.server.dao.UserDAO;
import com.auction.server.engine.AuctionSession;
import com.auction.server.engine.AutoBidManager;
import com.auction.server.engine.ClientHandler;
import com.auction.server.service.AuctionService;

public class AuctionCommandHandler {
    private final UserDAO userDAO;
    private final AuctionDAO auctionDAO;
    private final AuctionItemDAO auctionItemDAO;
    private final AuctionService auctionService;
    private final AutoBidManager autoBidManager;
    private final AuctionSessionRegistry sessionRegistry;
    private final ServerNotifier notifier;

    private final Map<Integer, AtomicBoolean> serverAutoBidChains = new ConcurrentHashMap<>();

    private AtomicBoolean getChainLock(int itemId) {
        return serverAutoBidChains.computeIfAbsent(itemId, k -> new AtomicBoolean(false));
    }

    // Trả về true nếu lock thành công
    private boolean tryAcquireChainLock(int itemId) {
        return getChainLock(itemId).compareAndSet(false, true);
    }

    private void releaseChainLock(int itemId) {
        getChainLock(itemId).set(false);
    }

    public AuctionCommandHandler(
            UserDAO userDAO,
            AuctionDAO auctionDAO,
            AuctionItemDAO auctionItemDAO,
            AuctionService auctionService,
            AutoBidManager autoBidManager,
            AuctionSessionRegistry sessionRegistry,
            ServerNotifier notifier
    ) {
        this.userDAO = userDAO;
        this.auctionDAO = auctionDAO;
        this.auctionItemDAO = auctionItemDAO;
        this.auctionService = auctionService;
        this.autoBidManager = autoBidManager;
        this.sessionRegistry = sessionRegistry;
        this.notifier = notifier;
    }

    public void handle(
            String message,
            ClientHandler handler,
            AtomicReference<AuctionSession> joinedSessionRef
    ) {
        String[] parts = message.split(":");
        if (parts.length == 0 || parts[0].isBlank()) {
            handler.sendMessage("ERROR:Lệnh không hợp lệ");
            return;
        }

        String command = parts[0];
        if (!hasEnoughParts(command, parts.length)) {
            handler.sendMessage("ERROR: Lệnh " + command + " thiếu dữ liệu");
            return;
        }

        switch (command) {
            case "JOIN" -> join(parts, handler, joinedSessionRef);
            case "LEAVE" -> leave(handler, joinedSessionRef);
            case "BID" -> bid(parts, handler);
            case "AUTOBID" -> autoBid(parts, handler);
            case "CANCEL_AUTOBID" -> cancelAutoBid(parts, handler);
            default -> handler.sendMessage("ERROR:Lệnh không được hỗ trợ ");
        }
    }

    public void leave(ClientHandler handler, AtomicReference<AuctionSession> joinedSessionRef) {
        AuctionSession joinedSession = joinedSessionRef.getAndSet(null);

        if (joinedSession != null) {
            joinedSession.unregisterObserver(handler);
            handler.setItemId(-1);
        }
    }

    private boolean hasEnoughParts(String command, int length) {
        int minParts = switch (command) {
            case "JOIN" -> 2;
            case "BID" -> 4;
            case "AUTOBID" -> 5;
            case "CANCEL_AUTOBID" -> 3;
            default -> 1;
        };
        return length >= minParts;
    }

    private void join(
            String[] parts,
            ClientHandler handler,
            AtomicReference<AuctionSession> joinedSessionRef
    ) {
        Integer itemId = parseInt(parts[1], "ERROR:itemID không hợp lệ", handler);
        if (itemId == null) {
            return;
        }

        AuctionSession oldSession = joinedSessionRef.get();
        if (oldSession != null) {
            oldSession.unregisterObserver(handler);
        }

        AuctionSession newSession = sessionRegistry.getOrCreate(itemId);
        handler.setItemId(itemId);
        newSession.registerObserver(handler);
        joinedSessionRef.set(newSession);

        try {
            // Lấy thời gian trực tiếp từ RAM Session đang chạy thực tế
            long exactSecondsRemaining = Math.max(0, (newSession.getEndTimeMillis() - System.currentTimeMillis()) / 1000);

            // Bắn gói tin đồng bộ thời gian riêng cho Client vừa mới kết nối
            handler.sendMessage("SYNC_TIME:" + itemId + ":" + exactSecondsRemaining);
        } catch (Exception e) {
            System.err.println("[DEBUG LỆCH GIỜ] Không thể đồng bộ thời gian: " + e.getMessage());
        }
    }

    private void bid(String[] parts, ClientHandler handler) {
        Integer itemId = parseInt(parts[1], "ERROR:itemID hoặc gia hạn bid không hợp lệ ", handler);
        Double price = parseDouble(parts[2], "ERROR:itemID hoặc gia hạn bid không hợp lệ ", handler);
        if (itemId == null || price == null) {
            return;
        }

        String bidderUsername = parts.length >= 4 && !parts[3].isBlank() ? parts[3] : "Ẩm Danh";
        String bidderId = findUserId(bidderUsername, handler);
        if (bidderId == null) {
            return;
        }

        String auctionId = findAuctionId(itemId, handler);
        if (auctionId == null) {
            return;
        }

        // Kiểm tra xem phiên đấu giá đã bắt đầu hay chưa
        if (!isAuctionStarted(itemId, handler)) {
            return;
        }

        try {
            AuctionSession session = sessionRegistry.get(itemId);

            // Kiểm tra session còn đang chạy không trước khi bid
            if (session != null && !session.isRunning()) {
                handler.sendMessage("ERROR:Phiên đấu giá đã kết thúc.");
                return;
            }

            String previousLeadingBidderId = session != null ? session.getLeadingBidderId() : null;
            AuctionService.BidResult result = auctionService.placeBid(auctionId, bidderId, price);

            if (session != null) {
                // Lấy giá trị trả về xem có được gia hạn thời gian không
                boolean timeExtended = session.placeBid(
                        result.getCurrentHighestBid(),
                        result.getLeadingBidderUsername(),
                        result.getLeadingBidderId()
                );

                // Nếu có gia hạn, cập nhật ngay xuống DB cho Worker biết
                if (timeExtended) {
                    auctionDAO.updateEndTime(auctionId, new java.sql.Timestamp(session.getEndTimeMillis()));
                }
            }
            notifyBidWalletChanges(result.getLeadingBidderId(), previousLeadingBidderId);
            handler.sendMessage("BID_OK:" + result.getCurrentHighestBid() + ":" + result.getLeadingBidderUsername());

            // Đã dọn dẹp tham số bidderId dư thừa tại đây
            triggerAutoBidIfNeeded(itemId);

        } catch (Exception e) {
            handler.sendMessage("ERROR:" + e.getMessage());
        }
    }

    private void autoBid(String[] parts, ClientHandler handler) {
        Integer itemId = parseInt(parts[1], "ERROR:Dữ liệu AUTOBID không hợp lệ ", handler);
        Double maxBid = parseDouble(parts[2], "ERROR:Dữ liệu AUTOBID không hợp lệ ", handler);
        Double autoBidStep = parseDouble(parts[3], "ERROR:Dữ liệu AUTOBID không hợp lệ ", handler);
        if (itemId == null || maxBid == null || autoBidStep == null) {
            return;
        }

        String username = parts[4];
        String bidderId = findUserId(username, handler);
        if (bidderId == null) {
            return;
        }

        // Kiểm tra session còn đang chạy không trước khi đăng ký auto-bid
        AuctionSession session = sessionRegistry.get(itemId);
        if (session != null && !session.isRunning()) {
            handler.sendMessage("ERROR:Phiên đấu giá đã kết thúc, không thể bật Auto-Bid.");
            return;
        }

        int bidderIdNumber = Integer.parseInt(bidderId);
        long balance = userDAO.getLatestBalance(bidderId);
        if (balance < 0) {
            handler.sendMessage("ERROR: không đọc được số dư");
            return;
        }
        if (maxBid > balance) {
            handler.sendMessage("ERROR: ngướng AUTOBID không được vượt quá số dư hiện tại");
            return;
        }

        String auctionId = findAuctionId(itemId, handler);
        if (auctionId == null) {
            return;
        }

        // Không cho phép cài đặt Auto-Bid trước khi phiên mở cửa công khai
        if (!isAuctionStarted(itemId, handler)) {
            return;
        }

        double sessionStepPrice = auctionItemDAO.getStepPriceByItemId(itemId);
        if (!validateAutoBidStep(autoBidStep, maxBid, sessionStepPrice, handler)) {
            return;
        }

        boolean registered = autoBidManager.registerAutoBid(
                itemId,
                bidderIdNumber,
                maxBid,
                autoBidStep,
                sessionStepPrice
        );
        if (!registered) {
            handler.sendMessage("ERROR:Ngưỡng AUTOBID phải lớn hơn bước giá (" + sessionStepPrice + ")");
            return;
        }

        placeImmediateAutoBidIfNeeded(
                itemId,
                auctionId,
                bidderId,
                bidderIdNumber,
                maxBid,
                autoBidStep,
                balance,
                handler
        );
    }

    private boolean validateAutoBidStep(
            double autoBidStep,
            double maxBid,
            double sessionStepPrice,
            ClientHandler handler
    ) {
        if (autoBidStep < sessionStepPrice) {
            handler.sendMessage("ERROR:Bước giá AUTOBID phải >= bước giá phiên(" + String.format("%,.0f", sessionStepPrice) + ").");
            return false;
        }
        if (autoBidStep >= maxBid) {
            handler.sendMessage("ERROR:Bước giá AUTOBID phải nhỏ hơn ngưỡng tối đa (" + String.format("%,.0f", maxBid) + ").");
            return false;
        }
        return true;
    }

    private void placeImmediateAutoBidIfNeeded(
            int itemId,
            String auctionId,
            String bidderId,
            int bidderIdNumber,
            double maxBid,
            double autoBidStep,
            long balance,
            ClientHandler handler
    ) {
        AuctionSession session = sessionRegistry.get(itemId);

        // Đang dẫn đầu rồi → không cần làm gì
        String leadingBidderIdStr = session != null ? session.getLeadingBidderId() : null;
        if (leadingBidderIdStr != null) {
            try {
                if (Integer.parseInt(leadingBidderIdStr) == bidderIdNumber) {
                    handler.sendMessage("AUTOBID_OK:" + maxBid + ":" + autoBidStep + ":LEADING");
                    return;
                }
            } catch (NumberFormatException ignored) {}
        }

        if (!tryAcquireChainLock(itemId)) {
            handler.sendMessage("AUTOBID_OK:" + maxBid + ":" + autoBidStep);
            return;
        }

        try {
            final int MAX_CHAIN = 20;
            double sessionStepPrice = auctionItemDAO.getStepPriceByItemId(itemId);

            for (int iteration = 0; iteration < MAX_CHAIN; iteration++) {
                AuctionSession currentSession = sessionRegistry.get(itemId);
                String currentLeadingIdStr = currentSession != null
                        ? currentSession.getLeadingBidderId()
                        : leadingBidderIdStr;

                int leadingId = -1;
                if (currentLeadingIdStr != null) {
                    try {
                        leadingId = Integer.parseInt(currentLeadingIdStr);
                    } catch (NumberFormatException ignored) {}
                }

                double currentBid = currentSession != null
                        ? currentSession.getCurrentHighestBid()
                        : auctionDAO.findCurrentBidByItemId(itemId);
                String leadingUsername = currentSession != null
                        ? currentSession.getLeadingBidderUsername()
                        : "";

                List<AutoBidDAO.AutoBidResult> results = autoBidManager.processAutoBid(
                        itemId,
                        currentBid,
                        sessionStepPrice,
                        leadingId,
                        leadingUsername
                );

                if (results.isEmpty()) {
                    break;
                }

                String previousLeadingId = currentLeadingIdStr;
                for (AutoBidDAO.AutoBidResult result : results) {
                    applyAutoBidResult(itemId, previousLeadingId, currentSession, result, previousLeadingId);
                    previousLeadingId = String.valueOf(result.bidderId());
                }
            }
        } finally {
            releaseChainLock(itemId);
        }

        handler.sendMessage("AUTOBID_OK:" + maxBid + ":" + autoBidStep);
    }

    private void cancelAutoBid(String[] parts, ClientHandler handler) {
        Integer itemId = parseInt(parts[1], "ERROR: Dữ liệu CANCEL_AUTOBID không hợp lệ", handler);
        if (itemId == null) {
            return;
        }

        String username = parts[2];
        String bidderId = findUserId(username, handler);
        if (bidderId == null) {
            return;
        }

        autoBidManager.cancelAutoBid(itemId, Integer.parseInt(bidderId));
        handler.sendMessage("AUTOBID_CANCELLED:" + itemId);
    }

    // FIX BUG-02: Thêm vòng lặp chain để xử lý tất cả autobid liên tiếp.
    // Trước đây chỉ gọi processAutoBid 1 lần → chỉ 1 người được đặt giá.
    // Sau fix: lặp lại cho đến khi không còn autobid nào đủ điều kiện (results.isEmpty()).
    private void triggerAutoBidIfNeeded(int itemId) {
        AuctionSession session = sessionRegistry.get(itemId);
        if (session == null || !session.isRunning() || session.getLeadingBidderId() == null) {
            return;
        }

        if (!tryAcquireChainLock(itemId)) {
            return; // Một chain đang xử lý, tránh chạy song song
        }

        try {
            final int MAX_CHAIN = 20; // chống vòng lặp vô tận
            for (int iteration = 0; iteration < MAX_CHAIN; iteration++) {
                // Re-fetch session state sau mỗi vòng (session.placeBid đã cập nhật)
                AuctionSession currentSession = sessionRegistry.get(itemId);
                if (currentSession == null || !currentSession.isRunning()) break;

                String leadingIdStr = currentSession.getLeadingBidderId();
                if (leadingIdStr == null) break;

                int leadingBidderId;
                try {
                    leadingBidderId = Integer.parseInt(leadingIdStr);
                } catch (NumberFormatException e) {
                    break;
                }

                double stepPrice = auctionItemDAO.getStepPriceByItemId(itemId);

                List<AutoBidDAO.AutoBidResult> results = autoBidManager.processAutoBid(
                        itemId,
                        currentSession.getCurrentHighestBid(),
                        stepPrice,
                        leadingBidderId,
                        currentSession.getLeadingBidderUsername()
                );

                // Không còn ai đủ điều kiện autobid → dừng chain
                if (results.isEmpty()) break;

                String previousLeadingIdForChain = leadingIdStr;
                for (AutoBidDAO.AutoBidResult result : results) {
                    applyAutoBidResult(
                            itemId,
                            previousLeadingIdForChain,
                            currentSession,
                            result,
                            previousLeadingIdForChain
                    );
                    previousLeadingIdForChain = String.valueOf(result.bidderId());
                }
            }
        } finally {
            releaseChainLock(itemId);
        }
    }

    private void applyAutoBidResult(
            int itemId,
            String outbidUserId,
            AuctionSession session,
            AutoBidDAO.AutoBidResult result,
            String previousLeadingBidderId
    ) {
        if (result == null || !result.success()) {
            return;
        }

        try {
            boolean timeExtended = session.placeBid(result.bidAmount(), result.bidderName(), String.valueOf(result.bidderId()));

            // Cập nhật DB nếu chuỗi auto-bid này làm gia hạn thời gian phiên
            if (timeExtended) {
                String auctionId = auctionDAO.findAuctionIdByItemId(itemId);
                if (auctionId != null) {
                    auctionDAO.updateEndTime(auctionId, new java.sql.Timestamp(session.getEndTimeMillis()));
                }
            }

            // Đọc lại số dư mới nhất từ DB
            notifyBidWalletChanges(String.valueOf(result.bidderId()), previousLeadingBidderId);

            // Chỉ thông báo outbid khi thực sự có người bị vượt giá trước đó
            if (outbidUserId != null && !outbidUserId.isBlank()) {
                notifier.notifyUserOutbid(itemId, outbidUserId, result.bidAmount(), result.bidderName());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void notifyBidWalletChanges(String leadingBidderId, String previousLeadingBidderId) {
        notifier.notifyWalletChanged(leadingBidderId);
        if (previousLeadingBidderId != null && !previousLeadingBidderId.equals(leadingBidderId)) {
            notifier.notifyWalletChanged(previousLeadingBidderId);
        }
    }

    // Kiểm tra thời gian bắt đầu của phiên
    private boolean isAuctionStarted(int itemId, ClientHandler handler) {
        try {
            String startTimeStr = auctionDAO.getStartTimeByItemId(itemId);
            if (startTimeStr != null) {
                java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                java.time.LocalDateTime startTime = java.time.LocalDateTime.parse(startTimeStr, formatter);

                // Nếu thời gian hiện tại của SERVER trước thời gian start_time trong DB
                if (java.time.LocalDateTime.now().isBefore(startTime)) {
                    handler.sendMessage("ERROR:Phiên đấu giá chưa mở cửa! Hãy quay lại sau.");
                    return false;
                }
            }
        } catch (Exception e) {
            System.err.println("[DEBUG CHƯA BẮT ĐẦU] Lỗi kiểm tra start_time: " + e.getMessage());
        }
        return true;
    }

    private String findUserId(String username, ClientHandler handler) {
        String bidderId = userDAO.findUserIdByUsername(username);
        if (bidderId == null || bidderId.trim().isEmpty()) {
            handler.sendMessage("ERROR: không tìm thấy người dùng: " + username);
            return null;
        }
        return bidderId;
    }

    private String findAuctionId(int itemId, ClientHandler handler) {
        String auctionId = auctionDAO.findAuctionIdByItemId(itemId);
        if (auctionId == null) {
            handler.sendMessage("ERROR: Không tìm thấy phiên đấu giá cho item này");
            return null;
        }
        return auctionId;
    }

    private Integer parseInt(String value, String errorMessage, ClientHandler handler) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            handler.sendMessage(errorMessage);
            return null;
        }
    }

    private Double parseDouble(String value, String errorMessage, ClientHandler handler) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            handler.sendMessage(errorMessage);
            return null;
        }
    }
}