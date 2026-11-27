package com.auction.client.microservice;

import com.auction.client.session.UserSession;
import com.auction.common.model.users.User;
import com.auction.server.network.ClientSocket;

public class AuctionBidService {

    // Xử lý logic Đặt giá thủ công
    public void placeBid(String itemId, String rawBid, double currentPrice, double minStep, long secondsRemaining) throws Exception {
        if (secondsRemaining == -1) {
            throw new Exception("Phiên đấu giá chưa đến giờ mở. Vui lòng chờ.");
        }

        if (rawBid == null || rawBid.isBlank()) {
            throw new Exception("Vui lòng nhập giá đấu.");
        }

        double bid = Double.parseDouble(rawBid.trim().replace(",", ""));

        if (bid < currentPrice + minStep) {
            throw new Exception("Bạn cần đặt tối thiểu: " + String.format("%,.0f đ", currentPrice + minStep));
        }

        User currentUser = UserSession.getInstance().getCurrentUser();
        if (currentUser == null) {
            throw new Exception("Bạn cần đăng nhập trước khi đặt giá.");
        }

        double additionalNeeded = bid - currentPrice;

        if (additionalNeeded > currentUser.getBalance()) {
            throw new Exception(String.format(
                    "Số dư khả dụng không đủ.\n\n" +
                            "• Giá hiện tại: %, .0f đ\n" +
                            "• Bạn muốn đặt: %, .0f đ\n" +
                            "• Cần thêm: %, .0f đ",
                    currentPrice, bid, additionalNeeded
            ));
        }


        // Nếu qua hết các vòng kiểm tra, tiến hành gửi lệnh lên Server
        ClientSocket.getInstance().sendMessage("BID:" + itemId + ":" + bid + ":" + currentUser.getUsername());
    }

    // Xử lý logic Lưu cấu hình Đấu giá tự động (Auto-Bid)
    public double saveAutoBidConfig(String itemId, String rawMaxBid, String rawAutoBidStep, double currentPrice, double sessionStep, long secondsRemaining) throws Exception {
        User currentUser = UserSession.getInstance().getCurrentUser();
        if (currentUser == null) {
            throw new Exception("Bạn cần đăng nhập để sử dụng Auto-Bid.");
        }
        if (secondsRemaining <= 0) {
            throw new Exception("Không thể bật Auto-Bid vì phiên đấu giá đã kết thúc.");
        }
        if (rawMaxBid == null || rawMaxBid.isBlank()) {
            throw new Exception("Vui lòng nhập ngưỡng giá tối đa.");
        }

        double maxBid = Double.parseDouble(rawMaxBid.trim());

        // Parse auto-bid step price
        double autoBidStep;
        if (rawAutoBidStep == null || rawAutoBidStep.isBlank()) {
            autoBidStep = sessionStep;
        } else {
            autoBidStep = Double.parseDouble(rawAutoBidStep.trim());
        }

        // Validate auto-bid step
        if (autoBidStep < sessionStep) {
            throw new Exception("Bước giá auto-bid phải lớn hơn hoặc bằng bước giá phiên (" + String.format("%,.0f đ", sessionStep) + ").");
        }
        if (autoBidStep >= maxBid) {
            throw new Exception("Bước giá auto-bid phải nhỏ hơn ngưỡng tối đa (" + String.format("%,.0f đ", maxBid) + ").");
        }

        // INCREMENTAL CHO AUTO-BID
        double additionalForMax = maxBid - currentPrice;
        if (additionalForMax > currentUser.getBalance()) {
            throw new Exception(String.format(
                    "Ngưỡng tối đa quá cao.\n" +
                            "Giá hiện tại: %, .0f đ\n" +
                            "Bạn muốn đặt tối đa: %, .0f đ\n" +
                            "Cần thêm: %, .0f đ",
                    currentPrice, maxBid, additionalForMax
            ));
        }


        if (maxBid <= currentPrice) {
            throw new Exception("Ngưỡng giá tối đa phải lớn hơn giá hiện tại: " + String.format("%,.0f đ", currentPrice));
        }

        // Gửi cấu hình auto-bid lên server
        String message = "AUTOBID:" + itemId + ":" + maxBid + ":" + autoBidStep + ":" + currentUser.getUsername();
        System.out.println("[DEBUG] Sending AUTOBID message: " + message);
        ClientSocket.getInstance().sendMessage(message);

        return maxBid;
    }

    // Xử lý logic Hủy Đấu giá tự động
    public void cancelAutoBid(String itemId) {
        User currentUser = UserSession.getInstance().getCurrentUser();
        if (currentUser != null && itemId != null && !itemId.isBlank()) {
            ClientSocket.getInstance().sendMessage("CANCEL_AUTOBID:" + itemId + ":" + currentUser.getUsername());
        }
    }


     // Đặt giá ngay lập tức mà không hiển thị alert thành công.
     // Dùng cho auto-bid để tránh spam alert.

    public void placeBidImmediate(String itemId, double bidAmount, String username) {
        if (itemId != null && !itemId.isBlank() && username != null && !username.isBlank()) {
            ClientSocket.getInstance().sendMessage("BID:" + itemId + ":" + bidAmount + ":" + username);
        }
    }

    public void requestAutoBid(String itemId, String maxBid, String stepPrice) {
        if (itemId == null || maxBid == null || stepPrice == null) return;


        String message = String.format("AUTOBID:%s:%s:%s", itemId, maxBid, stepPrice);
        ClientSocket.getInstance().sendMessage(message);
    }
}