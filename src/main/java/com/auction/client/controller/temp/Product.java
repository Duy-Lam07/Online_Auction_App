package com.auction.client.controller.temp;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Product implements Serializable {
    private static final long serialVersionUID = 1L;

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

    // CONSTRUCTOR KHỚP VỚI SELLERDASHBOARDCONTROLLER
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

    // --- GETTERS & SETTERS ---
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
        if (endDateTime != null) {
            LocalDateTime now = LocalDateTime.now();
            // Nếu thời gian hiện tại đã sau thời gian kết thúc -> Trả về "Đã kết thúc"
            if (now.isAfter(endDateTime)) {
                return "Đã kết thúc";
            }
        }
        return status; // Nếu chưa hết giờ thì trả về trạng thái hiện tại (Đang diễn ra)
    }

    public String getFormattedEndTime() {
        if (endDateTime == null) return "";
        return endDateTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }
}