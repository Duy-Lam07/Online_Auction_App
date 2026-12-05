// package com.auction.client.controller.temp;

// public class UserSession {
//     private static int userId = -1;
//     private static String username;
//     private static String role;
//     private static double balance = 0.0;

//     // Lưu thông tin phiên đăng nhập (tương thích code cũ)
//     public static void setSession(String loggedUsername, String userRole) {
//         username = loggedUsername;
//         role = userRole;
//     }

//     // Lưu đầy đủ thông tin phiên đăng nhập từ Server
//     public static void setSession(int id, String loggedUsername, String userRole, double userBalance) {
//         userId = id;
//         username = loggedUsername;
//         role = userRole;
//         balance = userBalance;
//     }

//     public static int getUserId() {
//         return userId;
//     }

//     public static String getUsername() {
//         return username;
//     }

//     public static String getRole() {
//         return role;
//     }

//     public static double getBalance() {
//         return balance;
//     }

//     public static void setBalance(double userBalance) {
//         balance = userBalance;
//     }

//     // Xóa phiên khi đăng xuất
//     public static void clearSession() {
//         userId = -1;
//         username = null;
//         role = null;
//         balance = 0.0;
//     }
// }