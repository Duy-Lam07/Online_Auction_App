package com.auction.server.runtime;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.auction.common.model.auctions.Auction;
import com.auction.common.model.items.Item;
import com.auction.common.model.items.ItemFactory;
import com.auction.common.model.users.User;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.ItemDAO;
import com.auction.server.dao.TransactionDAO;
import com.auction.server.dao.UserDAO;
import com.auction.server.engine.ClientHandler;
import com.auction.server.service.AuctionService;
import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.DashboardStatsDTO;
import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.dto.Transaction;
import com.auction.common.dto.UserDTO;
import com.auction.common.dto.UserProfileDTO;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class ApiRequestDispatcher {
    private static final java.time.format.DateTimeFormatter DT_FMT =
            java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final Gson gson = new com.google.gson.GsonBuilder()
            .registerTypeAdapter(java.time.LocalDateTime.class,
                    (com.google.gson.JsonSerializer<java.time.LocalDateTime>)
                            (src, type, ctx) -> new com.google.gson.JsonPrimitive(src.format(DT_FMT)))
            .registerTypeAdapter(java.time.LocalDateTime.class,
                    (com.google.gson.JsonDeserializer<java.time.LocalDateTime>)
                            (json, type, ctx) -> {
                                try { return java.time.LocalDateTime.parse(json.getAsString(), DT_FMT); }
                                catch (Exception e) { return null; }
                            })
            .create();
    private final UserDAO userDAO;
    private final AuctionDAO auctionDAO;
    private final TransactionDAO transactionDAO;
    private final AuctionService auctionService;
    private final ServerNotifier notifier;

    private final ItemDAO itemDAO;

    public ApiRequestDispatcher(
            UserDAO userDAO,
            AuctionDAO auctionDAO,
            TransactionDAO transactionDAO,
            AuctionService auctionService,
            ServerNotifier notifier
    ) {
        this.userDAO = userDAO;
        this.auctionDAO = auctionDAO;
        this.transactionDAO = transactionDAO;
        this.auctionService = auctionService;
        this.notifier = notifier;
        this.itemDAO = new ItemDAO();
    }

    public void handle(String json, ClientHandler handler) {
        ApiRequest request = null;
        String requestId = "unknown";

        try {
            request = gson.fromJson(json, ApiRequest.class);
            if (request != null && request.getRequestId() != null) {
                requestId = request.getRequestId();
            }

            dispatch(request, handler);

        } catch (Exception e) {
            System.err.println("API Error: " + e.getMessage());
            send(handler, requestId, false,
                    "JSON lỗi cú pháp hoặc request không hợp lệ: " + e.getMessage(),
                    null);
        }
    }

    private void dispatch(ApiRequest request, ClientHandler handler) throws Exception {
        switch (request.getAction()) {
            case "LOGIN"                      -> login(request, handler);
            case "REGISTER", "REGISTER_BIDDER"-> registerBidder(request, handler);
            case "LOGOUT"                     -> logout(request, handler);
            case "GET_BALANCE"                -> getBalance(request, handler);
            case "GET_WALLET"                 -> getWallet(request, handler);
            case "DEPOSIT"                    -> deposit(request, handler);
            case "GET_OPEN_AUCTIONS"          -> send(handler, request.getRequestId(), true, "OK",
                    gson.toJson(auctionService.getOpenAuctionSummaries()));
            case "GET_ALL_AUCTIONS"           -> send(handler, request.getRequestId(), true, "OK",
                    gson.toJson(auctionService.getAllAuctionSummaries()));
            case "GET_DASHBOARD_STATS"        -> getDashboardStats(request, handler);
            case "GET_TRANSACTION_HISTORY"    -> getTransactionHistory(request, handler);
            case "GET_BID_HISTORY"            -> getBidHistory(request, handler);
            case "GET_ALL_USERS"              -> getAllUsers(request, handler);
            case "GET_PENDING_SELLER_REQUESTS"-> getPendingSellerRequests(request, handler);
            case "APPROVE_SELLER"             -> approveSeller(request, handler);
            case "GET_ALL_TRANSACTIONS"       -> getAllTransactions(request, handler);
            case "SEND_SELLER_REQUEST"        -> sendSellerRequest(request, handler);
            case "GET_PROFILE"                -> getProfile(request, handler);
            case "UPDATE_PROFILE"             -> updateProfile(request, handler);
            case "GET_RECENT_SOLD_AUCTIONS"   -> getRecentSoldAuctions(request, handler);
            case "GET_MY_PRODUCTS"            -> getMyProducts(request, handler);
            case "CREATE_PRODUCT"             -> createProduct(request, handler);
            case "GET_EDITABLE_PRODUCT"       -> getEditableProduct(request, handler);
            case "UPDATE_PRODUCT"             -> updateProduct(request, handler);
            case "DELETE_ITEMS"               -> deleteItems(request, handler);
            default -> send(handler, request.getRequestId(), false,
                    "API action không được hỗ trợ: " + request.getAction(), null);
        }
    }

    private void getMyProducts(ApiRequest request, ClientHandler handler) {
        String sellerId = jsonObject(request).get("userId").getAsString();
        List<Item> items = itemDAO.getItemsBySeller(Integer.parseInt(sellerId));
        List<String> itemIds = items.stream().map(Item::getId).collect(Collectors.toList());
        Map<String, ProductAuctionInfo> auctionMap = auctionDAO.findLatestAuctionInfoByItemIds(itemIds);

        List<SellerProductDTO> dtos = items.stream().map(item -> {
            ProductAuctionInfo info = auctionMap.get(item.getId());
            return new SellerProductDTO(
                    item.getId(), item.getName(), item.getDescription(),
                    item.getCategory(), item.getImageUrl(),
                    info == null ? 0 : info.getCurrentPrice(),
                    info == null ? null : (info.getStartTime() == null ? null : info.getStartTime().toString()),
                    info == null ? null : (info.getEndTime()   == null ? null : info.getEndTime().toString()),
                    info == null ? null : info.getStatus()
            );
        }).collect(Collectors.toList());

        send(handler, request.getRequestId(), true, "OK", gson.toJson(dtos));
    }

    private void createProduct(ApiRequest request, ClientHandler handler) {
        CreateProductPayload p = gson.fromJson(request.getData(), CreateProductPayload.class);

        String normalizedCategory = normalizeCategory(p.category);

        Item item = ItemFactory.createNewItem(normalizedCategory, p.name, p.description);
        item.setImagePath(p.imageUrl);
        item.setImageUrl(p.imageUrl);

        boolean saved = itemDAO.save(item, normalizedCategory, p.imageUrl, Integer.parseInt(p.sellerId));
        if (!saved) {
            send(handler, request.getRequestId(), false,
                    "Không thể lưu sản phẩm vào cơ sở dữ liệu.", null);
            return;
        }

        Auction auction = new Auction(item, p.startPrice,
                LocalDateTime.parse(p.startTime), LocalDateTime.parse(p.endTime));

        auctionDAO.createAuction(auction, p.sellerId, p.stepPrice);
        send(handler, request.getRequestId(), true, "OK", null);
    }

    private void getEditableProduct(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        String itemId   = json.get("itemId").getAsString();
        String sellerId = json.get("sellerId").getAsString();

        if (!itemDAO.isOwnedBySeller(itemId, Integer.parseInt(sellerId))) {
            send(handler, request.getRequestId(), false,
                    "VALIDATION:Không tìm thấy sản phẩm của seller hiện tại.", null);
            return;
        }

        Optional<Auction> auctionOpt = auctionDAO.findOpenByItemId(itemId);
        if (auctionOpt.isEmpty()) {
            send(handler, request.getRequestId(), false,
                    "VALIDATION:Chỉ được sửa sản phẩm khi phiên đấu giá đang OPEN.", null);
            return;
        }

        Auction auction = auctionOpt.get();
        Item item = auction.getItem();

        ProductEditDataDTO dto = new ProductEditDataDTO(
                item.getId(), item.getName(), item.getCategory(),
                item.getDescription(), item.getImageUrl(),
                auction.getStartingPrice(), auction.getStepPrice(),
                auction.getStartTime(), auction.getEndTime()
        );
        send(handler, request.getRequestId(), true, "OK", gson.toJson(dto));
    }

    private void updateProduct(ApiRequest request, ClientHandler handler) {
        UpdateProductPayload p = gson.fromJson(request.getData(), UpdateProductPayload.class);

        String imageUrl = p.imageUrl;
        if (imageUrl == null) {
            Item existing = itemDAO.findById(p.itemId);
            if (existing != null) imageUrl = existing.getImageUrl();
        }

        boolean auctionUpdated = auctionDAO.updateOpenAuctionByItemId(
                p.itemId, p.startPrice, p.stepPrice,
                LocalDateTime.parse(p.startTime), LocalDateTime.parse(p.endTime));

        if (!auctionUpdated) {
            send(handler, request.getRequestId(), false,
                    "VALIDATION:Chỉ được sửa sản phẩm khi phiên đấu giá đang OPEN.", null);
            return;
        }

        String normalizedCategory = normalizeCategory(p.category);
        boolean itemUpdated = itemDAO.updateItem(
                p.itemId, p.name, p.description, normalizedCategory, imageUrl,
                Integer.parseInt(p.sellerId));

        if (!itemUpdated) {
            send(handler, request.getRequestId(), false, "Không thể cập nhật sản phẩm.", null);
            return;
        }

        send(handler, request.getRequestId(), true, "OK", null);
    }

    private void deleteItems(ApiRequest request, ClientHandler handler) {
        DeleteItemsPayload p = gson.fromJson(request.getData(), DeleteItemsPayload.class);
        int count = 0;
        for (String id : p.itemIds) {
            if (itemDAO.deleteItem(id)) count++;
        }
        send(handler, request.getRequestId(), true, "OK", String.valueOf(count));
    }

    private void login(ApiRequest request, ClientHandler handler) {
        LoginPayload payload = gson.fromJson(request.getData(), LoginPayload.class);
        User user = userDAO.authenticate(payload.username(), payload.password());
        if (user == null) {
            send(handler, request.getRequestId(), false, "sai tài khoản hoặc mật khẩu", null);
            return;
        }
        notifier.registerUser(user);
        notifier.registerClientHandler(handler, user.getId());
        send(handler, request.getRequestId(), true, "OK", gson.toJson(toLoginUserPayload(user)));
    }

    private void registerBidder(ApiRequest request, ClientHandler handler) throws SQLException {
        RegisterPayload payload = gson.fromJson(request.getData(), RegisterPayload.class);
        try {
            userDAO.createUser(payload.username(), payload.password(), payload.role(), payload.email());
            send(handler, request.getRequestId(), true, "OK", null);
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) {
                send(handler, request.getRequestId(), false, "DUPLICATE_USERNAME", null);
                return;
            }
            throw e;
        }
    }

    private void logout(ApiRequest request, ClientHandler handler) {
        JsonObject payload = jsonObject(request);
        if (payload.has("userId") && !payload.get("userId").isJsonNull())
            notifier.unregisterUser(payload.get("userId").getAsString());
        send(handler, request.getRequestId(), true, "OK", null);
    }

    private void getBalance(ApiRequest request, ClientHandler handler) {
        String userId = jsonObject(request).get("userId").getAsString();
        long balance = userDAO.getLatestBalance(userId);
        send(handler, request.getRequestId(), balance >= 0, "OK", String.valueOf(balance));
    }

    private void getWallet(ApiRequest request, ClientHandler handler) {
        String userId = jsonObject(request).get("userId").getAsString();
        UserDAO.WalletBalance wallet = userDAO.getWalletBalance(userId);
        send(handler, request.getRequestId(), wallet.availableBalance() >= 0, "OK", gson.toJson(wallet));
    }

    private void deposit(ApiRequest request, ClientHandler handler) {
        JsonObject payload = jsonObject(request);
        String userId = payload.get("userId").getAsString();
        long amount   = payload.get("amount").getAsLong();
        boolean success = userDAO.deposit(userId, amount);
        if (success) notifier.notifyWalletChanged(userId);
        send(handler, request.getRequestId(), success, success ? "OK" : "Nạp tiền thất bại", null);
    }

    private void getDashboardStats(ApiRequest request, ClientHandler handler) {
        DashboardStatsDTO stats = auctionService.getDashboardStats();
        send(handler, request.getRequestId(), true, "OK", gson.toJson(stats));
    }

    private void getTransactionHistory(ApiRequest request, ClientHandler handler) {
        String userId = jsonObject(request).get("userId").getAsString();
        List<Transaction> transactions = transactionDAO.getTransactionsByUser(userId);
        send(handler, request.getRequestId(), true, "OK", gson.toJson(transactions));
    }

    private void getBidHistory(ApiRequest request, ClientHandler handler) {
        String auctionId = jsonObject(request).get("auctionId").getAsString();
        send(handler, request.getRequestId(), true, "OK",
                gson.toJson(auctionDAO.findBidHistoryByAuctionId(auctionId)));
    }

    private void getAllUsers(ApiRequest request, ClientHandler handler) {
        List<UserDTO> dtos = userDAO.getAllUsers().stream().map(this::toUserDTO).toList();
        send(handler, request.getRequestId(), true, "OK", gson.toJson(dtos));
    }

    private void getPendingSellerRequests(ApiRequest request, ClientHandler handler) {
        List<UserDTO> dtos = userDAO.getPendingSellerRequests().stream().map(this::toUserDTO).toList();
        send(handler, request.getRequestId(), true, "OK", gson.toJson(dtos));
    }

    private void approveSeller(ApiRequest request, ClientHandler handler) {
        String userId = jsonObject(request).get("userId").getAsString();
        userDAO.approveSeller(userId);
        send(handler, request.getRequestId(), true, "OK", null);
    }

    private void getAllTransactions(ApiRequest request, ClientHandler handler) {
        send(handler, request.getRequestId(), true, "OK",
                gson.toJson(transactionDAO.getAllTransactions()));
    }

    private void sendSellerRequest(ApiRequest request, ClientHandler handler) {
        String userId = jsonObject(request).get("userId").getAsString();
        userDAO.createSellerRequest(userId);
        send(handler, request.getRequestId(), true, "OK", null);
    }

    private void getProfile(ApiRequest request, ClientHandler handler) {
        String userId = jsonObject(request).get("userId").getAsString();
        UserProfileDTO profile = userDAO.getProfile(userId);
        if (profile == null) {
            send(handler, request.getRequestId(), false, "không tìm thấy profile.", null);
            return;
        }
        send(handler, request.getRequestId(), true, "OK", gson.toJson(profile));
    }

    private void updateProfile(ApiRequest request, ClientHandler handler) {
        UserProfileDTO dto = gson.fromJson(request.getData(), UserProfileDTO.class);
        boolean success = userDAO.updateProfile(dto);
        send(handler, request.getRequestId(), success, success ? "OK" : "Cập nhật thất bại", null);
    }

    private void getRecentSoldAuctions(ApiRequest request, ClientHandler handler) {
        List<AuctionSummary> recentSold = auctionService.getRecentSoldAuctions();
        send(handler, request.getRequestId(), true, "OK", gson.toJson(recentSold));
    }

    private String normalizeCategory(String category) {
        if (category == null) return "";
        String upper = category.trim().toUpperCase();
        if ("ELECTRONIC".equals(upper)) return "ELECTRONICS";
        return upper;
    }

    private JsonObject jsonObject(ApiRequest request) {
        return JsonParser.parseString(request.getData()).getAsJsonObject();
    }

    private UserDTO toUserDTO(User user) {
        return new UserDTO(user.getId(), user.getUsername(), user.getRole(), user.getBalance());
    }

    private LoginUserPayload toLoginUserPayload(User user) {
        return new LoginUserPayload(user.getId(), user.getUsername(), user.getRole(),
                user.getBalance(), user.getUnvailableBalance());
    }

    private void send(ClientHandler handler, String requestId, boolean success, String message, String data) {
        ApiResponse response = new ApiResponse(requestId, success, message, data);
        handler.sendMessage("API_RESPONSE:" + gson.toJson(response));
    }

    private record LoginPayload(String username, String password) {}
    private record RegisterPayload(String username, String password, String role, String email) {}
    private record LoginUserPayload(String id, String username, String role,
                                    long balance, long unavailableBalance) {}
    private record DeleteItemsPayload(String sellerId, List<String> itemIds) {}

    private static class CreateProductPayload {
        String sellerId, name, category, description, imageUrl, startTime, endTime;
        double startPrice, stepPrice;
    }

    private static class UpdateProductPayload {
        String itemId, sellerId, name, category, description, imageUrl, startTime, endTime;
        double startPrice, stepPrice;
    }

    private static class SellerProductDTO {
        final String itemId, name, description, category, imageUrl;
        final double currentHighestBid;
        final String startTime, endTime, status;

        SellerProductDTO(String itemId, String name, String description, String category,
                         String imageUrl, double currentHighestBid,
                         String startTime, String endTime, String status) {
            this.itemId = itemId; this.name = name; this.description = description;
            this.category = category; this.imageUrl = imageUrl;
            this.currentHighestBid = currentHighestBid;
            this.startTime = startTime; this.endTime = endTime; this.status = status;
        }
    }

    private static class ProductEditDataDTO {
        final String itemId, name, category, description, imagePath;
        final double startingPrice, stepPrice;
        final LocalDateTime startTime, endTime;

        ProductEditDataDTO(String itemId, String name, String category, String description,
                           String imagePath, double startingPrice, double stepPrice,
                           LocalDateTime startTime, LocalDateTime endTime) {
            this.itemId = itemId; this.name = name; this.category = category;
            this.description = description; this.imagePath = imagePath;
            this.startingPrice = startingPrice; this.stepPrice = stepPrice;
            this.startTime = startTime; this.endTime = endTime;
        }
    }
}