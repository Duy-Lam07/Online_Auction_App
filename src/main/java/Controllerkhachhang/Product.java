package Controllerkhachhang;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Product implements Serializable {
    private static final long serialVersionUID = 1L;

    private String name;
    private double startingPrice;
    private double stepPrice;
    private String description;
    private String category;
    private LocalDateTime startDateTime;
    private LocalDateTime endDateTime;
    private String imagePath;
    private double currentPrice;

    public Product(String name, double startingPrice, double stepPrice, String description,
                   String category, LocalDateTime startDateTime, LocalDateTime endDateTime, String imagePath) {
        this.name = name;
        this.startingPrice = startingPrice;
        this.stepPrice = stepPrice;
        this.description = description;
        this.category = category;
        this.startDateTime = startDateTime;
        this.endDateTime = endDateTime;
        this.imagePath = imagePath;
        this.currentPrice = startingPrice;
    }

    public String getFormattedEndTime() {
        if (endDateTime == null) return "";
        return endDateTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    public String getStatus() {
        LocalDateTime now = LocalDateTime.now();
        if (startDateTime != null && now.isBefore(startDateTime)) {
            return "Sắp diễn ra";
        } else if (endDateTime != null && now.isAfter(endDateTime)) {
            return "Đã kết thúc";
        } else {
            return "Đang diễn ra";
        }
    }

    // --- GETTERS & SETTERS ---
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public double getStartingPrice() { return startingPrice; }
    public void setStartingPrice(double startingPrice) { this.startingPrice = startingPrice; }

    public double getStepPrice() { return stepPrice; }
    public void setStepPrice(double stepPrice) { this.stepPrice = stepPrice; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public LocalDateTime getStartDateTime() { return startDateTime; }
    public void setStartDateTime(LocalDateTime startDateTime) { this.startDateTime = startDateTime; }

    public LocalDateTime getEndDateTime() { return endDateTime; }
    public void setEndDateTime(LocalDateTime endDateTime) { this.endDateTime = endDateTime; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public double getCurrentPrice() { return currentPrice; }
    public void setCurrentPrice(double currentPrice) { this.currentPrice = currentPrice; }
}