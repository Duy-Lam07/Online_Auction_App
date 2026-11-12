package ControllerLogin;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

public class UserManager {
    private static String currentUser = "SellerA";
    private static final String FILE_PATH = "users.dat";
    private static Map<String, String> userDatabase = new HashMap<>();

    static {
        loadUsersFromFile();
        // Mặc định tạo các tài khoản dùng thử nếu chưa có
        if (!userDatabase.containsKey("SellerA")) userDatabase.put("SellerA", "123456");
        if (!userDatabase.containsKey("SellerB")) userDatabase.put("SellerB", "123456");
        if (!userDatabase.containsKey("admin")) userDatabase.put("admin", "123456");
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

    public static boolean register(String username, String password) {
        if (username == null || username.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            return false;
        }
        String u = username.trim();
        String p = password.trim();

        if (userDatabase.containsKey(u)) {
            return false; // Tài khoản đã tồn tại
        }
        userDatabase.put(u, p);
        saveUsersToFile(); // Lưu ngay xuống đĩa cứng
        return true;
    }

    public static String getCurrentUser() {
        return currentUser;
    }

    public static void setCurrentUser(String username) {
        currentUser = username;
    }

    // --- ĐỌC & LƯU TÀI KHOẢN XUỐNG FILE TĨNH ---
    private static void saveUsersToFile() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_PATH))) {
            oos.writeObject(userDatabase);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    // Thêm phương thức này vào cuối class UserManager
    public static Map<String, String> getAllUsers() {
        return userDatabase;
    }
    @SuppressWarnings("unchecked")
    private static void loadUsersFromFile() {
        File file = new File(FILE_PATH);
        if (!file.exists()) return;

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            Object data = ois.readObject();
            if (data instanceof Map) {
                userDatabase = (Map<String, String>) data;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}