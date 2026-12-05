package com.auction.client.microservice;

import com.auction.client.session.UserSession;
import com.auction.common.dto.UserDTO;
import com.auction.common.dto.UserProfileDTO;
import com.auction.common.model.users.User;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.List;

public class UserService {
    private final ApiClient apiClient;
    private final UserSession userSession;
    private final Gson gson = new Gson();

    public UserService() {
        this(ApiClient.getInstance(), UserSession.getInstance());
    }

    UserService(ApiClient apiClient, UserSession userSession) {
        this.apiClient = apiClient;
        this.userSession = userSession;
    }

    public User getCurrentUser() {
        return userSession.getCurrentUser();
    }

    public long refreshCurrentUserBalance() {
        User currentUser = userSession.getCurrentUser();
        if (currentUser == null) {
            return -1;
        }

        try {
            ApiResponse response = apiClient.request(new ApiRequest(
                    "GET_BALANCE",
                    gson.toJson(new BalancePayload(currentUser.getId()))
            ));
            if (!response.isSuccess()) {
                return -1;
            }

            long latestBalance = Long.parseLong(response.getData());
            if (latestBalance >= 0 && latestBalance != currentUser.getBalance()) {
                currentUser.loadBalance(latestBalance);
            }
            return latestBalance;
        } catch (Exception e) {
            return -1;
        }
    }

    public WalletBalance refreshCurrentUserWallet() {
        User currentUser = userSession.getCurrentUser();
        if (currentUser == null) {
            return new WalletBalance(-1, -1);
        }

        try {
            ApiResponse response = apiClient.request(new ApiRequest(
                    "GET_WALLET",
                    gson.toJson(new BalancePayload(currentUser.getId()))
            ));
            if (!response.isSuccess()) {
                return new WalletBalance(-1, -1);
            }

            WalletBalance wallet = gson.fromJson(response.getData(), WalletBalance.class);
            if (wallet != null && wallet.availableBalance() >= 0) {
                currentUser.loadWallet(wallet.availableBalance(), wallet.unavailableBalance());
                return wallet;
            }
        } catch (Exception ignored) {
        }

        return new WalletBalance(-1, -1);
    }

    public boolean deposit(long amount) {
        User currentUser = userSession.getCurrentUser();
        if (currentUser == null || amount <=  0) {
            return false;
        }

        try {
            ApiResponse response = apiClient.request(new ApiRequest(
                    "DEPOSIT",
                    gson.toJson(new DepositPayload(currentUser.getId(), amount))
            ));
            if (response.isSuccess()) {
                return true;
            }
        } catch (Exception ignored) {
        }

        return false;
    }


    // các hàm cho admin

    public List<UserDTO> getAllUsers() {
        try {
            ApiResponse response = apiClient.request(new ApiRequest("GET_ALL_USERS", ""));
            if (response.isSuccess()) {
                // Đổi List<User> thành List<UserDTO>
                Type listType = new TypeToken<List<UserDTO>>() {}.getType();
                return gson.fromJson(response.getData(), listType);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return Collections.emptyList();
    }

    public List<UserDTO> getPendingSellerRequests() {
        try {
            ApiResponse response = apiClient.request(new ApiRequest("GET_PENDING_SELLER_REQUESTS", ""));
            if (response.isSuccess()) {
                // Đổi List<User> thành List<UserDTO>
                Type listType = new TypeToken<List<UserDTO>>() {}.getType();
                return gson.fromJson(response.getData(), listType);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return Collections.emptyList();
    }

    public boolean approveSeller(String userId) {
        try {
            ApiResponse response = apiClient.request(new ApiRequest("APPROVE_SELLER", "{\"userId\":\"" + userId + "\"}"));
            return response.isSuccess();
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
    public boolean sendSellerRequest() {
        User currentUser = getCurrentUser();
        if (currentUser == null) return false;

        try {
            // Gửi API với userId của người dùng hiện tại đang đăng nhập
            ApiResponse response = apiClient.request(new ApiRequest("SEND_SELLER_REQUEST", "{\"userId\":\"" + currentUser.getId() + "\"}"));
            return response.isSuccess();
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public record WalletBalance(long availableBalance, long unavailableBalance) {}
    private record BalancePayload(String userId) {}
    private record DepositPayload(String userId, long amount) {}


    // hàm cho profile

    public UserProfileDTO getProfile(String userId) {
        try {
            ApiResponse response = apiClient.request(new ApiRequest(
                    "GET_PROFILE", "{\"userId\":\"" + userId + "\"}"
            ));
            if (response.isSuccess()) {
                return gson.fromJson(response.getData(), UserProfileDTO.class);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public boolean updateProfile(UserProfileDTO dto) {
        try {
            ApiResponse response = apiClient.request(new ApiRequest("UPDATE_PROFILE", gson.toJson(dto)));
            return response.isSuccess();
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}