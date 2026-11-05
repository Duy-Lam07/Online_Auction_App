package ControllerLogin;

import java.util.HashMap;
import java.util.Map;

public class UserManager {
    // Lưu tài khoản: Key = Tên đăng nhập, Value = Mật khẩu
    private static final Map<String, String> userDatabase = new HashMap<>();

    static {
        // 👉 Ní sửa lại tên đăng nhập và mật khẩu admin ở đây nhé:
        userDatabase.put("admin", "123456");
    }

    // Hàm đăng ký tài khoản mới cho khách hàng
    public static boolean register(String username, String password) {
        if (userDatabase.containsKey(username)) {
            return false; // Tên đăng nhập đã tồn tại
        }
        userDatabase.put(username, password);
        return true;
    }

    // Hàm kiểm tra đăng nhập
    public static boolean checkLogin(String username, String password) {
        if (userDatabase.containsKey(username)) {
            return userDatabase.get(username).equals(password);
        }
        return false;
    }
}