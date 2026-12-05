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
    private final Map<Integer, AtomicBoolean> serverAutoBidPending = new ConcurrentHashMap<>();

    private AtomicBoolean getChainLock(int itemId) {
        return serverAutoBidChains.computeIfAbsent(itemId, k -> new AtomicBoolean(false));
    }

    private AtomicBoolean getPendingFlag(int itemId) {
        return serverAutoBidPending.computeIfAbsent(itemId, k -> new AtomicBoolean(false));
    }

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
            long exactSecondsRemaining = Math.max(0, (newSession.getEndTimeMillis() - System.currentTimeMillis()) / 1000);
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

        String bidderUsername = parts.length >= 4 && !parts[3].isBlank() ? parts[3] : "Ẩn Danh";
        String bidderId = findUserId(bidderUsername, handler);
        if (bidderId == null) {
            return;
        }

        String auctionId = findAuctionId(itemId, handler);
        if (auctionId == null) {
            return;
        }

        if (!isAuctionStarted(itemId, handler)) {
            return;
        }

        try {
            AuctionSession session = sessionRegistry.getOrCreate(itemId);

            if (session != null && !session.isRunning()) {
                handler.sendMessage("ERROR:Phiên đấu giá đã kết thúc.");
                return;
            }

            String sessionPrevLeaderId = session != null ? session.getLeadingBidderId() : null;
            AuctionService.BidResult result = auctionService.placeBid(auctionId, bidderId, price);

            if (session != null) {
                boolean timeExtended = session.placeBid(
                        result.getCurrentHighestBid(),
                        result.getLeadingBidderUsername(),
                        result.getLeadingBidderId()
                );

                if (timeExtended) {
                    auctionDAO.updateEndTime(auctionId, new java.sql.Timestamp(session.getEndTimeMillis()));
                }
            }

            String previousLeadingBidderId = result.getPreviousLeadingBidderId() != null
                    ? result.getPreviousLeadingBidderId()
                    : sessionPrevLeaderId;

            notifyBidWalletChanges(result.getLeadingBidderId(), previousLeadingBidderId);

            if (previousLeadingBidderId != null
                    && !previousLeadingBidderId.isBlank()
                    && !previousLeadingBidderId.equals(result.getLeadingBidderId())) {
                notifier.notifyUserOutbid(
                        itemId,
                        previousLeadingBidderId,
                        result.getCurrentHighestBid(),
                        result.getLeadingBidderUsername()
                );
            }

            handler.sendMessage("BID_OK:" + result.getCurrentHighestBid() + ":" + result.getLeadingBidderUsername());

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

        if (Double.isNaN(maxBid) || Double.isInfinite(maxBid) || maxBid % 1 != 0
                || Double.isNaN(autoBidStep) || Double.isInfinite(autoBidStep) || autoBidStep % 1 != 0) {
            handler.sendMessage("ERROR:Ngưỡng AUTOBID và bước giá phải là số nguyên dương hợp lệ.");
            return;
        }

        String username = parts[4];
        String bidderId = findUserId(username, handler);
        if (bidderId == null) {
            return;
        }

        AuctionSession session = sessionRegistry.getOrCreate(itemId);
        if (session != null && !session.isRunning()) {
            handler.sendMessage("ERROR:Phiên đấu giá đã kết thúc, không thể bật Auto-Bid.");
            return;
        }

        String auctionId = findAuctionId(itemId, handler);
        if (auctionId == null) {
            return;
        }

        if (!isAuctionStarted(itemId, handler)) {
            return;
        }

        if (userDAO.isAuctionSeller(auctionId, bidderId)) {
            handler.sendMessage("ERROR:Bạn không thể bật Auto-Bid cho sản phẩm của chính mình.");
            return;
        }

        int bidderIdNumber = Integer.parseInt(bidderId);
        long balance = userDAO.getLatestBalance(bidderId);
        if (balance < 0) {
            handler.sendMessage("ERROR:Không đọc được số dư tài khoản.");
            return;
        }

        double sessionStepPrice = auctionItemDAO.getStepPriceByItemId(itemId);
        if (!validateAutoBidStep(autoBidStep, maxBid, sessionStepPrice, handler)) {
            return;
        }

        double currentBid = session != null ? session.getCurrentHighestBid() : 0;
        if (currentBid <= 0) {
            currentBid = auctionDAO.findCurrentBidByItemId(itemId);
        }

        String currentLeaderId = session != null ? session.getLeadingBidderId() : null;
        if (currentLeaderId == null || currentLeaderId.isBlank()) {
            currentLeaderId = auctionDAO.findLeadingBidderId(itemId);
        }

        boolean isAlreadyLeading = bidderId.equals(currentLeaderId);
        long effectiveBalance = isAlreadyLeading
                ? balance + Math.round(currentBid)
                : balance;

        if (maxBid > effectiveBalance) {
            handler.sendMessage("ERROR:Ngưỡng AUTOBID không được vượt quá số dư khả dụng hiện tại.");
            return;
        }

        double minRequiredNextBid = currentBid + sessionStepPrice;
        if (isAlreadyLeading) {
            if (maxBid < minRequiredNextBid) {
                handler.sendMessage("ERROR:Ngưỡng AUTOBID phải tối thiểu bằng giá dẫn đầu hiện tại + bước giá phiên ("
                        + String.format("%,.0f", minRequiredNextBid) + ").");
                return;
            }
        } else {
            double minRequiredMax = currentBid + autoBidStep;
            if (maxBid < minRequiredMax) {
                handler.sendMessage("ERROR:Ngưỡng AUTOBID phải tối thiểu bằng giá hiện tại + bước nâng ("
                        + String.format("%,.0f", minRequiredMax) + ").");
                return;
            }
        }

        boolean registered = autoBidManager.registerAutoBid(
                itemId,
                bidderIdNumber,
                maxBid,
                autoBidStep,
                sessionStepPrice
        );
        if (!registered) {
            handler.sendMessage("ERROR:Không thể đăng ký AUTOBID. Vui lòng kiểm tra lại ngưỡng giá và thử lại.");
            return;
        }

        handler.sendMessage("AUTOBID_OK:" + maxBid + ":" + autoBidStep);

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
            handler.sendMessage("ERROR:Bước giá AUTOBID phải >= bước giá phiên (" + String.format("%,.0f", sessionStepPrice) + ").");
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
        AuctionSession session = sessionRegistry.getOrCreate(itemId);

        String leadingBidderIdStr = session != null ? session.getLeadingBidderId() : null;
        if (leadingBidderIdStr == null || leadingBidderIdStr.isBlank()) {
            leadingBidderIdStr = auctionDAO.findLeadingBidderId(itemId);
        }

        if (leadingBidderIdStr != null && !leadingBidderIdStr.isBlank()) {
            try {
                if (Integer.parseInt(leadingBidderIdStr.trim()) == bidderIdNumber) {
                    return;
                }
            } catch (NumberFormatException ignored) {
            }
        }

        runAutoBidChain(itemId);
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

    private void triggerAutoBidIfNeeded(int itemId) {
        AuctionSession session = sessionRegistry.getOrCreate(itemId);
        if (session == null || !session.isRunning()) {
            return;
        }
        runAutoBidChain(itemId);
    }

    private void runAutoBidChain(int itemId) {
        AtomicBoolean pendingFlag = getPendingFlag(itemId);
        pendingFlag.set(true);

        while (pendingFlag.get()) {
            if (!tryAcquireChainLock(itemId)) {
                return;
            }

            try {
                while (pendingFlag.getAndSet(false)) {
                    AuctionSession currentSession = sessionRegistry.getOrCreate(itemId);
                    if (currentSession == null || !currentSession.isRunning()) {
                        break;
                    }

                    String leadingIdStr = currentSession.getLeadingBidderId();
                    if (leadingIdStr == null || leadingIdStr.isBlank()) {
                        leadingIdStr = auctionDAO.findLeadingBidderId(itemId);
                    }

                    int leadingBidderId = -1;
                    if (leadingIdStr != null && !leadingIdStr.isBlank()) {
                        try {
                            leadingBidderId = Integer.parseInt(leadingIdStr.trim());
                        } catch (NumberFormatException ignored) {
                        }
                    }

                    double currentBid = currentSession.getCurrentHighestBid();
                    if (currentBid <= 0) {
                        currentBid = auctionDAO.findCurrentBidByItemId(itemId);
                    }

                    double stepPrice = auctionItemDAO.getStepPriceByItemId(itemId);

                    List<AutoBidDAO.AutoBidResult> results = autoBidManager.processAutoBid(
                            itemId,
                            currentBid,
                            stepPrice,
                            leadingBidderId,
                            currentSession.getLeadingBidderUsername()
                    );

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
            } catch (Exception e) {
                System.err.println("[AutoBid] Lỗi xử lý chuỗi Auto-Bid: " + e.getMessage());
                break;
            } finally {
                releaseChainLock(itemId);
            }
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

            if (timeExtended) {
                String auctionId = auctionDAO.findAuctionIdByItemId(itemId);
                if (auctionId != null) {
                    auctionDAO.updateEndTime(auctionId, new java.sql.Timestamp(session.getEndTimeMillis()));
                }
            }

            notifyBidWalletChanges(String.valueOf(result.bidderId()), previousLeadingBidderId);

            if (outbidUserId != null && !outbidUserId.isBlank() && !outbidUserId.equals(String.valueOf(result.bidderId()))) {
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

    private boolean isAuctionStarted(int itemId, ClientHandler handler) {
        try {
            String startTimeStr = auctionDAO.getStartTimeByItemId(itemId);
            if (startTimeStr != null) {
                java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                java.time.LocalDateTime startTime = java.time.LocalDateTime.parse(startTimeStr, formatter);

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