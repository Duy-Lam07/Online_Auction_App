package com.auction.server.runtime;

import com.google.gson.Gson;
import com.auction.common.model.users.User;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.UserDAO;
import com.auction.server.engine.ClientHandler;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ServerNotifier {
    private final Gson gson = new Gson();
    private final UserDAO userDAO;
    private final Map<String, User> managedUsers = new ConcurrentHashMap<>();
    private final Map<String, ClientHandler> clientHandlers = new ConcurrentHashMap<>();

    public ServerNotifier(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    void registerUser(User user) {
        if (user != null) {
            managedUsers.put(user.getId(), user);
        }
    }

    void unregisterUser(String userId) {
        if (isBlank(userId)) {
            return;
        }
        managedUsers.remove(userId);
        unregisterClientHandler(userId);
    }

    void registerClientHandler(ClientHandler handler, String userId) {
        if (handler == null || isBlank(userId)) {
            return;
        }
        handler.setUserId(userId);
        clientHandlers.put(userId, handler);
    }

    public void unregisterClientHandler(String userId) {
        if (!isBlank(userId)) {
            clientHandlers.remove(userId);
        }
    }

    Iterable<User> managedUsers() {
        return managedUsers.values();
    }

    void notifyWalletChanged(String userId) {
        if (isBlank(userId)) {
            return;
        }

        UserDAO.WalletBalance wallet = userDAO.getWalletBalance(userId);
        if (wallet.availableBalance() < 0) {
            return;
        }

        User managedUser = managedUsers.get(userId);
        if (managedUser != null) {
            managedUser.loadWallet(wallet.availableBalance(), wallet.unavailableBalance());
        }

        ClientHandler targetHandler = clientHandlers.get(userId);
        if (targetHandler != null) {
            targetHandler.sendMessage("WALLET_UPDATED:" + gson.toJson(wallet));
        }
    }

    void notifyUserOutbid(int itemId, String outbidUserId, double newPrice, String newLeadingBidderName) {
        ClientHandler targetHandler = clientHandlers.get(outbidUserId);
        if (targetHandler != null) {
            targetHandler.sendMessage(
                    "USER_OUTBID:" + itemId + ":" + newPrice + ":" + newLeadingBidderName
            );
        }
    }

    public void notifyAutoBidStopped(int itemId, String bidderId, String reason) {
        if (isBlank(bidderId)) {
            return;
        }
        ClientHandler targetHandler = clientHandlers.get(bidderId);
        if (targetHandler != null) {
            String safeReason = isBlank(reason) ? "Đấu giá tự động đã tự động dừng." : reason;
            targetHandler.sendMessage("AUTOBID_STOPPED:" + itemId + ":" + safeReason);
        }
    }

    void notifyAuctionFinished(List<AuctionDAO.AuctionResultNotification> notifications) {
        if (notifications == null || notifications.isEmpty()) {
            return;
        }

        for (AuctionDAO.AuctionResultNotification notification : notifications) {
            ClientHandler winnerHandler = clientHandlers.get(String.valueOf(notification.winnerId()));
            if (winnerHandler != null) {
                winnerHandler.sendMessage(
                        "AUCTION_FINISHED:" + gson.toJson(new AuctionFinishedPayload(
                                "WINNER",
                                notification.auctionId(),
                                notification.itemId(),
                                notification.itemName(),
                                notification.finalPrice(),
                                null
                        ))
                );
            }

            ClientHandler sellerHandler = clientHandlers.get(String.valueOf(notification.sellerId()));
            if (sellerHandler != null) {
                sellerHandler.sendMessage(
                        "AUCTION_FINISHED:" + gson.toJson(new AuctionFinishedPayload(
                                "SELLER",
                                notification.auctionId(),
                                notification.itemId(),
                                notification.itemName(),
                                notification.finalPrice(),
                                notification.winnerUsername()
                        ))
                );
            }
        }
    }

    void notifyPaymentCompleted(List<AuctionDAO.PaymentNotification> notifications) {
        if (notifications == null || notifications.isEmpty()) {
            return;
        }

        for (AuctionDAO.PaymentNotification notification : notifications) {
            String amount = String.valueOf(notification.finalPrice());
            ClientHandler winnerHandler = clientHandlers.get(String.valueOf(notification.winnerId()));
            if (winnerHandler != null) {
                winnerHandler.sendMessage(
                        "PAYMENT_COMPLETED:BUYER:" + notification.orderId() + ":"
                                + notification.auctionId() + ":" + amount
                );
            }
            notifyWalletChanged(String.valueOf(notification.winnerId()));

            ClientHandler sellerHandler = clientHandlers.get(String.valueOf(notification.sellerId()));
            if (sellerHandler != null) {
                sellerHandler.sendMessage(
                        "PAYMENT_COMPLETED:SELLER:" + notification.orderId() + ":"
                                + notification.auctionId() + ":" + amount
                );
            }
            notifyWalletChanged(String.valueOf(notification.sellerId()));
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record AuctionFinishedPayload(
            String role,
            int auctionId,
            int itemId,
            String itemName,
            long finalPrice,
            String winnerUsername
    ) {}
}