package com.auction.client.controller.temp;

public class UserSession {
    private static String username;
    private static String role;

    // Lưu thông tin phiên đăng nhập
    public static void setSession(String loggedUsername, String userRole) {
        username = loggedUsername;
        role = userRole;
    }

    public static String getUsername() {
        return username;
    }

    public static String getRole() {
        return role;
    }

    // Xóa phiên khi đăng xuất
    public static void clearSession() {
        username = null;
        role = null;
    }
}