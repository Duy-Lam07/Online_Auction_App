// package com.auction.client.controller.temp;

// import java.io.Serializable;
// import java.time.LocalDateTime;
// import java.time.format.DateTimeFormatter;

// public class Transaction implements Serializable {
//     private static final long serialVersionUID = 1L;

//     private String username;
//     private String type; // "Nạp tiền" hoặc "Rút tiền"
//     private double amount;
//     private LocalDateTime dateTime;

//     public Transaction(String username, String type, double amount, LocalDateTime dateTime) {
//         this.username = username;
//         this.type = type;
//         this.amount = amount;
//         this.dateTime = dateTime;
//     }

//     public String getUsername() { return username; }
//     public String getType() { return type; }
//     public double getAmount() { return amount; }
//     public LocalDateTime getDateTime() { return dateTime; }

//     public String getFormattedDateTime() {
//         if (dateTime == null) return "";
//         return dateTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
//     }
// }