package com.auction.client.microservice;

import com.auction.client.session.UserSession;
import com.auction.common.model.users.Admin;
import com.auction.common.model.users.Bidder;
import com.auction.common.model.users.Seller;
import com.auction.common.model.users.User;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class AuthService {
    private final ApiClient apiClient;
    private final UserSession userSession;
    private final Gson gson = new Gson();

    public AuthService() {
        this(ApiClient.getInstance(), UserSession.getInstance());
    }

    AuthService(ApiClient apiClient, UserSession userSession) {
        this.apiClient = apiClient;
        this.userSession = userSession;
    }

    public User login(String username, String password) throws ValidationException, ServiceOperationException {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new ValidationException("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu.");
        }

        // Client chỉ gửi request qua socket. Server mới được quyền gọi UserDAO/database.
        ApiResponse response = apiClient.request(new ApiRequest(
                "LOGIN",
                gson.toJson(new LoginPayload(username.trim(), password))
        ));

        if (!response.isSuccess()) {
            throw new ServiceOperationException(response.getMessage());
        }

        User loggedInUser = toUser(response.getData());
        userSession.setCurrentUser(loggedInUser);
        return loggedInUser;
    }

    public void registerBidder(String username, String password, String confirmPassword)
            throws ValidationException, DuplicateUsernameException, ServiceOperationException {
        if (username == null || username.isBlank() || password == null || password.isBlank()
                || confirmPassword == null || confirmPassword.isBlank()) {
            throw new ValidationException("Vui lòng nhập đầy đủ thông tin.");
        }

        String normalizedUsername = username.trim();
        String passwordPattern = "^(?=.*[!@#$%^&*(),.?\":{}|<>]).{8,}$";
        if (!password.matches(passwordPattern)) {
            throw new ValidationException(
                    "Mật khẩu phải dài ít nhất 8 ký tự và chứa ít nhất 1 ký tự đặc biệt."
            );
        }

        if (!password.equals(confirmPassword)) {
            throw new ValidationException("Mật khẩu xác nhận không khớp.");
        }

        // Client không tạo UserDAO nữa; đăng ký cũng đi qua server API.
        ApiResponse response = apiClient.request(new ApiRequest(
                "REGISTER_BIDDER",
                gson.toJson(new RegisterPayload(normalizedUsername, password))
        ));

        if (!response.isSuccess()) {
            if ("DUPLICATE_USERNAME".equals(response.getMessage())) {
                throw new DuplicateUsernameException("Tên đăng nhập đã tồn tại.");
            }
            throw new ServiceOperationException(response.getMessage());
        }
    }

    public void logoutCurrentUser() {
        User currentUser = userSession.getCurrentUser();
        if (currentUser != null) {
            try {
                apiClient.request(new ApiRequest(
                        "LOGOUT",
                        gson.toJson(new LogoutPayload(currentUser.getId()))
                ));
            } catch (ServiceOperationException ignored) {
                // Logout local vẫn phải chạy kể cả khi server đã mất kết nối.
            }
        }
        userSession.cleanUserSession();
    }

    private User toUser(String json) throws ServiceOperationException {
        if (json == null || json.isBlank()) {
            throw new ServiceOperationException("Server không trả dữ liệu người dùng.");
        }

        JsonObject object = JsonParser.parseString(json).getAsJsonObject();
        String id = object.get("id").getAsString();
        String username = object.get("username").getAsString();
        String password = object.has("password") && !object.get("password").isJsonNull()
                ? object.get("password").getAsString()
                : "";
        String role = object.get("role").getAsString();
        long balance = object.get("balance").getAsLong();
        long unavailableBalance = object.has("unavailableBalance") && !object.get("unavailableBalance").isJsonNull()
                ? object.get("unavailableBalance").getAsLong()
                : 0;

        User user;
        if ("SELLER".equalsIgnoreCase(role)) {
            user = new Seller(id, username, password, balance, unavailableBalance);
        } else if ("ADMIN".equalsIgnoreCase(role)) {
            user = new Admin(id, username, password, balance, unavailableBalance);
        } else {
            user = new Bidder(id, username, password, balance, unavailableBalance);
        }
        user.markClean();
        return user;
    }

    private record LoginPayload(String username, String password) {}
    private record RegisterPayload(String username, String password) {}
    private record LogoutPayload(String userId) {}
}