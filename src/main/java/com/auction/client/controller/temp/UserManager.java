package com.auction.client.controller.temp;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

public class UserManager {
    private static String currentUser = "SellerA";
    private static final String FILE_PATH = "users.dat";
    private static Map<String, String> userDatabase = new HashMap<>();  // username -> password
    private static Map<String, String> roleDatabase = new HashMap<>();  // username -> role
    private static Map<String, String> emailDatabase = new HashMap<>(); // username -> email

    // Lớp gói thông tin tài khoản để ghi file an toàn
    public static class UserAccount implements Serializable {
        private static final long serialVersionUID = 1L;
        private String password;
        private String role;
        private String email;

        public UserAccount(String password, String role) {
            this(password, role, null);
        }

        public UserAccount(String password, String role, String email) {
            this.password = password;
            this.role = role;
            this.email = email;
        }

        public String getPassword() { return password; }
        public String getRole() { return role; }
        public String getEmail() { return email; }
    }

    static {
        loadUsersFromFile();
        // Mặc định tạo các tài khoản dùng thử nếu chưa có
        if (!userDatabase.containsKey("SellerA")) {
            userDatabase.put("SellerA", "123456");
            roleDatabase.put("SellerA", "Seller");
            emailDatabase.put("SellerA", "sellera@uet.vnu.edu.vn");
        }
        if (!userDatabase.containsKey("SellerB")) {
            userDatabase.put("SellerB", "123456");
            roleDatabase.put("SellerB", "Seller");
            emailDatabase.put("SellerB", "sellerb@uet.vnu.edu.vn");
        }
        if (!userDatabase.containsKey("admin")) {
            userDatabase.put("admin", "123456");
            roleDatabase.put("admin", "Admin");
            emailDatabase.put("admin", "admin@uet.vnu.edu.vn");
        }
        saveUsersToFile();
    }

    public static boolean checkLogin(String username, String password) {
        if (username == null || password == null) return false;

        String u = username.trim();
        String p = password.trim();

        if (userDatabase.containsKey(u) && userDatabase.get(u).equals(p)) {
            currentUser = u;
            return true;
        }
        return false;
    }

    // Đăng ký mặc định (nếu không truyền role) thì gán là Bidder
    public static boolean register(String username, String password) {
        return register(username, password, "Bidder", null);
    }

    // Đăng ký có kèm theo role (Seller hoặc Bidder)
    public static boolean register(String username, String password, String role) {
        return register(username, password, role, null);
    }

    // Đăng ký có kèm theo role và email
    public static boolean register(String username, String password, String role, String email) {
        if (username == null || username.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            return false;
        }
        String u = username.trim();
        String p = password.trim();
        String r = (role != null && !role.trim().isEmpty()) ? role.trim() : "Bidder";
        String e = (email != null && !email.trim().isEmpty()) ? email.trim() : u.toLowerCase() + "@uet.vnu.edu.vn";

        if (userDatabase.containsKey(u)) {
            return false; // Tài khoản đã tồn tại
        }
        userDatabase.put(u, p);
        roleDatabase.put(u, r);
        emailDatabase.put(u, e);
        saveUsersToFile(); // Lưu ngay xuống đĩa cứng
        return true;
    }

    // --- ĐỔI MẬT KHẨU & LƯU NGAY XUỐNG FILE ---
    public static boolean changePassword(String username, String oldPassword, String newPassword) {
        if (username == null || oldPassword == null || newPassword == null) return false;

        String u = username.trim();
        String oldP = oldPassword.trim();
        String newP = newPassword.trim();

        if (newP.isEmpty()) return false;

        if (userDatabase.containsKey(u) && userDatabase.get(u).equals(oldP)) {
            userDatabase.put(u, newP);
            saveUsersToFile(); // Cập nhật mật khẩu mới xuống users.dat
            return true;
        }
        return false;
    }

    // --- LẤY & CẬP NHẬT EMAIL ---
    public static String getEmail(String username) {
        if (username == null || username.trim().isEmpty()) return "guest@uet.vnu.edu.vn";
        String u = username.trim();
        String savedEmail = emailDatabase.get(u);
        if (savedEmail != null && !savedEmail.isEmpty()) {
            return savedEmail;
        }
        return u.toLowerCase() + "@uet.vnu.edu.vn";
    }

    public static void setEmail(String username, String email) {
        if (username != null && !username.trim().isEmpty() && email != null && !email.trim().isEmpty()) {
            emailDatabase.put(username.trim(), email.trim());
            saveUsersToFile();
        }
    }

    // --- HÀM XÓA TÀI KHOẢN ---
    public static boolean deleteUser(String username) {
        if (username == null || username.trim().isEmpty()) return false;
        String u = username.trim();

        // Không cho phép xóa tài khoản admin gốc
        if ("admin".equalsIgnoreCase(u)) {
            return false;
        }

        if (userDatabase.containsKey(u)) {
            userDatabase.remove(u);
            roleDatabase.remove(u);
            emailDatabase.remove(u);
            saveUsersToFile(); // Cập nhật lại tệp users.dat
            return true;
        }
        return false;
    }

    // Lấy vai trò của người dùng
    public static String getRole(String username) {
        if (username == null) return "Bidder";
        return roleDatabase.getOrDefault(username.trim(), "Bidder");
    }

    public static String getCurrentUser() {
        return currentUser;
    }

    public static void setCurrentUser(String username) {
        currentUser = username;
    }

    public static Map<String, String> getAllUsers() {
        return userDatabase;
    }

    // --- ĐỌC & LƯU TÀI KHOẢN XUỐNG FILE TĨNH ---
    private static void saveUsersToFile() {
        Map<String, UserAccount> accountsMap = new HashMap<>();
        for (String u : userDatabase.keySet()) {
            String pwd = userDatabase.get(u);
            String role = roleDatabase.getOrDefault(u, "Bidder");
            String email = emailDatabase.getOrDefault(u, u.toLowerCase() + "@uet.vnu.edu.vn");
            accountsMap.put(u, new UserAccount(pwd, role, email));
        }

        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_PATH))) {
            oos.writeObject(accountsMap);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    private static void loadUsersFromFile() {
        File file = new File(FILE_PATH);
        if (!file.exists()) return;

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            Object data = ois.readObject();
            if (data instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) data;
                if (!map.isEmpty()) {
                    Object firstVal = map.values().iterator().next();
                    if (firstVal instanceof String) {
                        // Tương thích ngược với file cấu trúc cũ (Map<String, String>)
                        userDatabase = (Map<String, String>) data;
                        for (String u : userDatabase.keySet()) {
                            if (u.equalsIgnoreCase("admin")) roleDatabase.put(u, "Admin");
                            else if (u.startsWith("Seller")) roleDatabase.put(u, "Seller");
                            else roleDatabase.put(u, "Bidder");
                            emailDatabase.put(u, u.toLowerCase() + "@uet.vnu.edu.vn");
                        }
                    } else if (firstVal instanceof UserAccount) {
                        // Cấu trúc mới chuẩn (Map<String, UserAccount>)
                        Map<String, UserAccount> accounts = (Map<String, UserAccount>) data;
                        for (Map.Entry<String, UserAccount> entry : accounts.entrySet()) {
                            String username = entry.getKey();
                            UserAccount acc = entry.getValue();
                            userDatabase.put(username, acc.getPassword());
                            roleDatabase.put(username, acc.getRole());

                            String savedEmail = acc.getEmail();
                            if (savedEmail != null && !savedEmail.isEmpty()) {
                                emailDatabase.put(username, savedEmail);
                            } else {
                                emailDatabase.put(username, username.toLowerCase() + "@uet.vnu.edu.vn");
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}