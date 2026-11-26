package com.auction.client.controller.temp;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Product implements Serializable {
    private static final long serialVersionUID = 2L;

    public static class BidEntry implements Serializable {
        private static final long serialVersionUID = 1L;
        private final String time;
        private final String username;
        private final double amount;

        public BidEntry(String time, String username, double amount) {
            this.time = time;
            this.username = username;
            this.amount = amount;
        }

        public String getTime() { return time; }
        public String getUsername() { return username; }
        public double getAmount() { return amount; }
    }

    private String name;
    private double startingPrice;
    private double currentPrice;
    private double stepPrice;
    private String description;
    private String imagePath;
    private LocalDateTime endDateTime;
    private String category;
    private String ownerUsername;
    private String status;

    private String highestBidder;
    private Map<String, Double> userBids = new HashMap<>();
    private List<BidEntry> bidHistory = new ArrayList<>();

    public Product(String name, double startingPrice, double stepPrice, String description, String imagePath, LocalDateTime endDateTime) {
        this.name = name;
        this.startingPrice = startingPrice;
        this.currentPrice = startingPrice;
        this.stepPrice = stepPrice;
        this.description = description;
        this.imagePath = imagePath;
        this.endDateTime = endDateTime;
        this.status = "Đang diễn ra";
        this.category = "Art";
        this.ownerUsername = "SellerA";
    }

    // Ghi nhận một lượt đặt giá mới
    public void recordBid(String username, double amount) {
        this.currentPrice = amount;
        this.highestBidder = username;

        if (userBids == null) userBids = new HashMap<>();
        double prevMax = userBids.getOrDefault(username, 0.0);
        if (amount > prevMax) {
            userBids.put(username, amount);
        }

        if (bidHistory == null) bidHistory = new ArrayList<>();
        String timeStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss dd/MM"));
        bidHistory.add(0, new BidEntry(timeStr, username, amount));
    }

    public boolean hasUserBid(String username) {
        return username != null && userBids != null && userBids.containsKey(username);
    }

    public double getUserBidAmount(String username) {
        if (username == null || userBids == null) return 0.0;
        return userBids.getOrDefault(username, 0.0);
    }

    public String getResultForUser(String username) {
        if (!hasUserBid(username)) return "Chưa tham gia";
        boolean isEnded = "Đã kết thúc".equals(getStatus());
        boolean isLeading = username.equalsIgnoreCase(highestBidder);

        if (isEnded) {
            return isLeading ? "Đã thắng" : "Đã thua";
        }
        return isLeading ? "Đang dẫn đầu" : "Bị vượt giá";
    }

    public List<BidEntry> getBidHistory() {
        if (bidHistory == null) bidHistory = new ArrayList<>();
        return bidHistory;
    }

    public String getHighestBidder() { return highestBidder; }

    // --- GETTERS & SETTERS CƠ BẢN ---
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public double getStartingPrice() { return startingPrice; }
    public void setStartingPrice(double startingPrice) { this.startingPrice = startingPrice; }

    public double getCurrentPrice() { return currentPrice; }
    public void setCurrentPrice(double currentPrice) { this.currentPrice = currentPrice; }

    public double getStepPrice() { return stepPrice; }
    public void setStepPrice(double stepPrice) { this.stepPrice = stepPrice; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public LocalDateTime getEndDateTime() { return endDateTime; }
    public void setEndDateTime(LocalDateTime endDateTime) { this.endDateTime = endDateTime; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getOwnerUsername() { return ownerUsername; }
    public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }

    public String getStatus() {
        if (endDateTime != null && LocalDateTime.now().isAfter(endDateTime)) {
            return "Đã kết thúc";
        }
        return status;
    }

    public String getFormattedEndTime() {
        if (endDateTime == null) return "";
        return endDateTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }
}