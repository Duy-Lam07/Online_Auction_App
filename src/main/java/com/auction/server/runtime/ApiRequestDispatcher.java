package com.auction.server.runtime;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.auction.common.model.auctions.Auction;
import com.auction.common.model.auctions.AuctionStatus;
import com.auction.common.model.items.Item;
import com.auction.common.model.items.ItemFactory;
import com.auction.common.model.users.User;
import com.auction.server.dao.AuctionDAO;
import com.auction.server.dao.ItemDAO;
import com.auction.server.dao.TransactionDAO;
import com.auction.server.dao.UserDAO;
import com.auction.server.database.DatabaseConnection;
import com.auction.server.engine.AutoBidManager;
import com.auction.server.engine.ClientHandler;
import com.auction.server.service.AuctionService;
import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.DashboardStatsDTO;
import com.auction.common.dto.ProductAuctionInfo;
import com.auction.common.dto.Transaction;
import com.auction.common.dto.UserBidHistoryDTO;
import com.auction.common.dto.UserDTO;
import com.auction.common.dto.UserProfileDTO;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class ApiRequestDispatcher {
    private static final java.time.format.DateTimeFormatter DT_FMT =
            java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final long MAX_ALLOWED_PRICE = 10_000_000_000_000L;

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
    private final AtomicBoolean productApprovalEnabled = new AtomicBoolean(true);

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
        initApprovalSetting();
        initImageStorageTable();
    }

    private void initApprovalSetting() {
        loadApprovalModeFromDatabase();
    }

    private void ensureSystemSettingsTable(Connection conn) throws SQLException {
        String createTableSql = """
                CREATE TABLE IF NOT EXISTS system_settings (
                    setting_key VARCHAR(64) PRIMARY KEY,
                    setting_value VARCHAR(255) NOT NULL
                )
                """;
        try (PreparedStatement psCreate = conn.prepareStatement(createTableSql)) {
            psCreate.executeUpdate();
        }
    }

    private boolean loadApprovalModeFromDatabase() {
        String selectSql = "SELECT setting_value FROM system_settings WHERE setting_key = 'product_approval_enabled'";
        try (Connection conn = DatabaseConnection.getConnection()) {
            ensureSystemSettingsTable(conn);
            try (PreparedStatement psSelect = conn.prepareStatement(selectSql);
                 ResultSet rs = psSelect.executeQuery()) {
                if (rs.next()) {
                    boolean enabled = Boolean.parseBoolean(rs.getString("setting_value"));
                    productApprovalEnabled.set(enabled);
                    return enabled;
                }
            }
        } catch (SQLException e) {
            System.err.println("Không tải được cấu hình phê duyệt từ DB, dùng giá trị hiện tại: " + e.getMessage());
        }
        return productApprovalEnabled.get();
    }

    private void initImageStorageTable() {
        String createTableSql = """
                CREATE TABLE IF NOT EXISTS item_images (
                    image_path VARCHAR(255) PRIMARY KEY,
                    image_base64 LONGTEXT NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(createTableSql)) {
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Không khởi tạo được bảng item_images: " + e.getMessage());
        }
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
            case "WITHDRAW"                   -> withdraw(request, handler);
            case "GET_OPEN_AUCTIONS"          -> send(handler, request.getRequestId(), true, "OK",
                    gson.toJson(auctionService.getOpenAuctionSummaries()));
            case "GET_ALL_AUCTIONS"           -> send(handler, request.getRequestId(), true, "OK",
                    gson.toJson(auctionService.getAllAuctionSummaries()));
            case "GET_DASHBOARD_STATS"        -> getDashboardStats(request, handler);
            case "GET_TRANSACTION_HISTORY"    -> getTransactionHistory(request, handler);
            case "GET_BID_HISTORY"            -> getBidHistory(request, handler);
            case "GET_USER_BID_HISTORY"       -> getUserBidHistory(request, handler);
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
            case "GET_APPROVAL_MODE"          -> getApprovalMode(request, handler);
            case "SET_APPROVAL_MODE"          -> setApprovalMode(request, handler);
            case "APPROVE_AUCTION"            -> approveAuction(request, handler);
            case "REJECT_AUCTION"             -> rejectAuction(request, handler);
            case "CANCEL_AUCTION"             -> cancelAuction(request, handler);
            case "DELETE_AUCTION"             -> deleteAuction(request, handler);
            case "GET_IMAGE"                  -> getImage(request, handler);
            case "GET_AUTOBID"                -> getAutoBid(request, handler);
            default -> send(handler, request.getRequestId(), false,
                    "API action không được hỗ trợ: " + request.getAction(), null);
        }
    }

    private void getAutoBid(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        int itemId = 0;
        int bidderId = 0;
        try {
            if (json.has("itemId") && !json.get("itemId").isJsonNull()) {
                itemId = Integer.parseInt(json.get("itemId").getAsString().trim());
            }
            if (json.has("bidderId") && !json.get("bidderId").isJsonNull()) {
                bidderId = Integer.parseInt(json.get("bidderId").getAsString().trim());
            }
        } catch (NumberFormatException ignored) {
        }

        var cfg = AutoBidManager.getInstance().getAutoBidConfig(itemId, bidderId);
        JsonObject data = new JsonObject();
        if (cfg != null) {
            data.addProperty("active", true);
            data.addProperty("maxBid", cfg.maxBid());
            data.addProperty("stepPrice", cfg.stepPrice());
        } else {
            data.addProperty("active", false);
        }
        send(handler, request.getRequestId(), true, "OK", gson.toJson(data));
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
        if (p == null || p.sellerId == null || p.name == null || p.name.isBlank()) {
            send(handler, request.getRequestId(), false, "Thiếu thông tin sản phẩm.", null);
            return;
        }

        int sellerIdInt;
        try {
            sellerIdInt = Integer.parseInt(p.sellerId.trim());
        } catch (NumberFormatException e) {
            send(handler, request.getRequestId(), false, "Mã người bán không hợp lệ.", null);
            return;
        }

        if (p.startPrice <= 0 || p.stepPrice <= 0
                || p.startPrice > MAX_ALLOWED_PRICE || p.stepPrice > MAX_ALLOWED_PRICE) {
            send(handler, request.getRequestId(), false,
                    "Giá khởi điểm và bước giá phải lớn hơn 0 và không vượt quá 10.000 tỷ VNĐ.", null);
            return;
        }

        LocalDateTime startTime;
        LocalDateTime endTime;
        try {
            startTime = LocalDateTime.parse(p.startTime);
            endTime = LocalDateTime.parse(p.endTime);
        } catch (Exception e) {
            send(handler, request.getRequestId(), false,
                    "Định dạng thời gian bắt đầu hoặc kết thúc không hợp lệ.", null);
            return;
        }

        if (!endTime.isAfter(startTime) || !endTime.isAfter(LocalDateTime.now())) {
            send(handler, request.getRequestId(), false,
                    "Thời gian kết thúc phải sau thời gian bắt đầu và lớn hơn hiện tại.", null);
            return;
        }

        String finalImagePath = saveBase64ImageIfPresent(p.imageBase64, p.imageExt, p.imageUrl);
        String normalizedCategory = normalizeCategory(p.category);

        Item item = ItemFactory.createNewItem(normalizedCategory, p.name, p.description);
        item.setName(p.name);
        item.setDescription(p.description);
        item.setImagePath(finalImagePath);
        item.setImageUrl(finalImagePath);

        boolean saved = itemDAO.save(item, normalizedCategory, finalImagePath, sellerIdInt);
        if (!saved) {
            send(handler, request.getRequestId(), false,
                    "Không thể lưu sản phẩm vào cơ sở dữ liệu.", null);
            return;
        }

        boolean requireApproval = loadApprovalModeFromDatabase();

        AuctionStatus initialStatus = requireApproval
                ? AuctionStatus.PENDING
                : (startTime.isAfter(LocalDateTime.now())
                ? AuctionStatus.OPEN
                : AuctionStatus.RUNNING);

        Auction auction = new Auction(
                item,
                p.startPrice,
                p.stepPrice,
                startTime,
                endTime,
                initialStatus,
                p.startPrice,
                null
        );

        auctionDAO.createAuction(auction, p.sellerId, p.stepPrice);

        JsonObject result = new JsonObject();
        result.addProperty("requiresApproval", requireApproval);
        result.addProperty("status", initialStatus.name());
        send(handler, request.getRequestId(), true,
                requireApproval ? "PENDING_APPROVAL" : "AUTO_APPROVED",
                gson.toJson(result));
    }

    private void getApprovalMode(ApiRequest request, ClientHandler handler) {
        boolean enabled = loadApprovalModeFromDatabase();
        JsonObject data = new JsonObject();
        data.addProperty("enabled", enabled);
        send(handler, request.getRequestId(), true, "OK", gson.toJson(data));
    }

    private void setApprovalMode(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        boolean enabled = json.has("enabled") && !json.get("enabled").isJsonNull()
                && json.get("enabled").getAsBoolean();

        String upsertSql = """
                INSERT INTO system_settings (setting_key, setting_value)
                VALUES ('product_approval_enabled', ?)
                ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)
                """;
        try (Connection conn = DatabaseConnection.getConnection()) {
            ensureSystemSettingsTable(conn);
            try (PreparedStatement ps = conn.prepareStatement(upsertSql)) {
                ps.setString(1, String.valueOf(enabled));
                ps.executeUpdate();
            }
            productApprovalEnabled.set(enabled);

            JsonObject data = new JsonObject();
            data.addProperty("enabled", enabled);
            send(handler, request.getRequestId(), true, "OK", gson.toJson(data));
        } catch (SQLException e) {
            System.err.println("Lỗi lưu cấu hình phê duyệt: " + e.getMessage());
            send(handler, request.getRequestId(), false,
                    "Không thể lưu cấu hình phê duyệt vào cơ sở dữ liệu: " + e.getMessage(), null);
        }
    }

    private void approveAuction(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        String auctionId = json.has("auctionId") && !json.get("auctionId").isJsonNull()
                ? json.get("auctionId").getAsString() : null;
        String itemId = json.has("itemId") && !json.get("itemId").isJsonNull()
                ? json.get("itemId").getAsString() : null;

        boolean ok = auctionDAO.approvePendingAuction(auctionId, itemId);
        send(handler, request.getRequestId(), ok,
                ok ? "OK" : "Không thể duyệt sản phẩm (có thể sản phẩm đã được xử lý trước đó).", null);
    }

    private void rejectAuction(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        String auctionId = json.has("auctionId") && !json.get("auctionId").isJsonNull()
                ? json.get("auctionId").getAsString() : null;
        String itemId = json.has("itemId") && !json.get("itemId").isJsonNull()
                ? json.get("itemId").getAsString() : null;

        boolean ok = auctionDAO.rejectPendingAuction(auctionId, itemId);
        send(handler, request.getRequestId(), ok,
                ok ? "OK" : "Không thể từ chối sản phẩm (có thể sản phẩm đã được xử lý trước đó).", null);
    }

    private void cancelAuction(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        String auctionId = json.has("auctionId") && !json.get("auctionId").isJsonNull()
                ? json.get("auctionId").getAsString().trim() : null;
        String itemId = json.has("itemId") && !json.get("itemId").isJsonNull()
                ? json.get("itemId").getAsString().trim() : null;

        if ((auctionId == null || auctionId.isBlank()) && itemId != null && !itemId.isBlank()) {
            try {
                auctionId = auctionDAO.findAuctionIdByItemId(Integer.parseInt(itemId));
            } catch (NumberFormatException ignored) {
            }
        }

        if (auctionId == null || auctionId.isBlank()) {
            send(handler, request.getRequestId(), false, "Không tìm thấy mã phiên đấu giá cần hủy.", null);
            return;
        }

        try {
            String leadingBidderId = auctionDAO.findById(auctionId)
                    .map(a -> a.getLeadingBidder() != null ? a.getLeadingBidder().getId() : null)
                    .orElse(null);

            auctionService.cancelAuction(auctionId);

            if (leadingBidderId != null && !leadingBidderId.isBlank()) {
                notifier.notifyWalletChanged(leadingBidderId);
            }

            send(handler, request.getRequestId(), true, "OK", null);
        } catch (IllegalArgumentException | IllegalStateException e) {
            send(handler, request.getRequestId(), false, e.getMessage(), null);
        }
    }

    private void deleteAuction(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        String itemId = json.has("itemId") && !json.get("itemId").isJsonNull()
                ? json.get("itemId").getAsString() : null;
        boolean ok = itemId != null && itemDAO.deleteItem(itemId);
        send(handler, request.getRequestId(), ok, ok ? "OK" : "Không thể xóa sản phẩm.", null);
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
                    "VALIDATION:Chỉ được sửa sản phẩm khi phiên đấu giá đang OPEN hoặc PENDING.", null);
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
        if (p == null || p.itemId == null || p.sellerId == null) {
            send(handler, request.getRequestId(), false, "Dữ liệu cập nhật không hợp lệ.", null);
            return;
        }

        int sellerIdInt;
        try {
            sellerIdInt = Integer.parseInt(p.sellerId.trim());
        } catch (NumberFormatException e) {
            send(handler, request.getRequestId(), false, "Mã người bán không hợp lệ.", null);
            return;
        }

        if (!itemDAO.isOwnedBySeller(p.itemId, sellerIdInt)) {
            send(handler, request.getRequestId(), false,
                    "Bạn không có quyền chỉnh sửa sản phẩm này.", null);
            return;
        }

        if (p.startPrice <= 0 || p.stepPrice <= 0
                || p.startPrice > MAX_ALLOWED_PRICE || p.stepPrice > MAX_ALLOWED_PRICE) {
            send(handler, request.getRequestId(), false,
                    "Giá khởi điểm và bước giá phải lớn hơn 0 và không vượt quá 10.000 tỷ VNĐ.", null);
            return;
        }

        LocalDateTime startTime;
        LocalDateTime endTime;
        try {
            startTime = LocalDateTime.parse(p.startTime);
            endTime = LocalDateTime.parse(p.endTime);
        } catch (Exception e) {
            send(handler, request.getRequestId(), false,
                    "Định dạng thời gian bắt đầu hoặc kết thúc không hợp lệ.", null);
            return;
        }

        if (!endTime.isAfter(startTime) || !endTime.isAfter(LocalDateTime.now())) {
            send(handler, request.getRequestId(), false,
                    "Thời gian kết thúc phải sau thời gian bắt đầu và lớn hơn hiện tại.", null);
            return;
        }

        String imageUrl = saveBase64ImageIfPresent(p.imageBase64, p.imageExt, p.imageUrl);
        if (imageUrl == null) {
            Item existing = itemDAO.findById(p.itemId);
            if (existing != null) imageUrl = existing.getImageUrl();
        }

        boolean auctionUpdated = auctionDAO.updateOpenAuctionByItemId(
                p.itemId, p.startPrice, p.stepPrice, startTime, endTime);

        if (!auctionUpdated) {
            send(handler, request.getRequestId(), false,
                    "VALIDATION:Chỉ được sửa sản phẩm khi phiên đấu giá đang OPEN hoặc PENDING.", null);
            return;
        }

        String normalizedCategory = normalizeCategory(p.category);
        boolean itemUpdated = itemDAO.updateItem(
                p.itemId, p.name, p.description, normalizedCategory, imageUrl, sellerIdInt);

        if (!itemUpdated) {
            send(handler, request.getRequestId(), false, "Không thể cập nhật sản phẩm.", null);
            return;
        }

        send(handler, request.getRequestId(), true, "OK", null);
    }

    private void deleteItems(ApiRequest request, ClientHandler handler) {
        DeleteItemsPayload p = gson.fromJson(request.getData(), DeleteItemsPayload.class);
        if (p == null || p.sellerId == null || p.itemIds == null || p.itemIds.isEmpty()) {
            send(handler, request.getRequestId(), false, "Danh sách sản phẩm cần xóa không hợp lệ.", null);
            return;
        }

        int sellerIdInt;
        try {
            sellerIdInt = Integer.parseInt(p.sellerId.trim());
        } catch (NumberFormatException e) {
            send(handler, request.getRequestId(), false, "Mã người bán không hợp lệ.", null);
            return;
        }

        int count = 0;
        for (String id : p.itemIds) {
            if (id == null || id.isBlank()) continue;
            if (!itemDAO.isOwnedBySeller(id, sellerIdInt)) continue;
            if (auctionDAO.findOpenByItemId(id).isEmpty()) continue;

            if (itemDAO.deleteItem(id)) {
                count++;
            }
        }

        if (count == 0) {
            send(handler, request.getRequestId(), false,
                    "Không thể xóa sản phẩm (chỉ được xóa khi phiên đang OPEN hoặc PENDING).", "0");
            return;
        }

        send(handler, request.getRequestId(), true, "OK", String.valueOf(count));
    }

    private String saveBase64ImageIfPresent(String base64Data, String ext, String fallbackPath) {
        if (base64Data == null || base64Data.isBlank()) {
            return fallbackPath;
        }
        try {
            Path uploadDir = Paths.get("server_uploads");
            Files.createDirectories(uploadDir);

            String safeExt = (ext != null && ext.matches("^[a-zA-Z0-9]{2,5}$")) ? ext.toLowerCase() : "png";
            String fileName = "item_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 6) + "." + safeExt;
            String relativePath = "server_uploads/" + fileName;
            Path targetFile = uploadDir.resolve(fileName);

            byte[] imageBytes = Base64.getDecoder().decode(base64Data);
            Files.write(targetFile, imageBytes);

            saveImageToDatabase(relativePath, base64Data);
            return relativePath;
        } catch (Exception e) {
            System.err.println("[Server] Lỗi lưu file ảnh upload: " + e.getMessage());
            return fallbackPath;
        }
    }

    private void saveImageToDatabase(String imagePath, String base64Data) {
        String upsertSql = """
                INSERT INTO item_images (image_path, image_base64)
                VALUES (?, ?)
                ON DUPLICATE KEY UPDATE image_base64 = VALUES(image_base64)
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(upsertSql)) {
            ps.setString(1, imagePath);
            ps.setString(2, base64Data);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[Server] Lỗi lưu ảnh vào DB: " + e.getMessage());
        }
    }

    private String loadImageFromDatabase(String imagePath) {
        String selectSql = "SELECT image_base64 FROM item_images WHERE image_path = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(selectSql)) {
            ps.setString(1, imagePath);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("image_base64");
                }
            }
        } catch (SQLException e) {
            System.err.println("[Server] Lỗi đọc ảnh từ DB: " + e.getMessage());
        }
        return null;
    }

    private void getImage(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        String imagePath = json.has("imagePath") && !json.get("imagePath").isJsonNull()
                ? json.get("imagePath").getAsString() : "";

        if (imagePath.isBlank() || imagePath.contains("..")) {
            send(handler, request.getRequestId(), false, "Đường dẫn ảnh không hợp lệ.", null);
            return;
        }

        try {
            String base64 = null;
            Path filePath = Paths.get(imagePath);
            if (Files.exists(filePath)) {
                byte[] bytes = Files.readAllBytes(filePath);
                base64 = Base64.getEncoder().encodeToString(bytes);
            } else {
                base64 = loadImageFromDatabase(imagePath);
                if (base64 != null && !base64.isBlank()) {
                    try {
                        if (filePath.getParent() != null) {
                            Files.createDirectories(filePath.getParent());
                        }
                        Files.write(filePath, Base64.getDecoder().decode(base64));
                    } catch (Exception ignored) {
                    }
                }
            }

            if (base64 == null || base64.isBlank()) {
                send(handler, request.getRequestId(), false, "Không tìm thấy file ảnh trên server.", null);
                return;
            }

            JsonObject data = new JsonObject();
            data.addProperty("base64", base64);
            send(handler, request.getRequestId(), true, "OK", gson.toJson(data));
        } catch (Exception e) {
            send(handler, request.getRequestId(), false, "Lỗi đọc ảnh: " + e.getMessage(), null);
        }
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

    private void withdraw(ApiRequest request, ClientHandler handler) {
        JsonObject payload = jsonObject(request);
        String userId = payload.get("userId").getAsString();
        long amount   = payload.get("amount").getAsLong();
        boolean success = userDAO.withdraw(userId, amount);
        if (success) notifier.notifyWalletChanged(userId);
        send(handler, request.getRequestId(), success,
                success ? "OK" : "Số dư không đủ hoặc rút tiền thất bại", null);
    }

    private void getDashboardStats(ApiRequest request, ClientHandler handler) {
        DashboardStatsDTO stats = auctionService.getDashboardStats();
        JsonObject payload = stats != null
                ? gson.toJsonTree(stats).getAsJsonObject()
                : new JsonObject();

        long currentProducts = getLongField(payload, "totalProducts", "totalItems");
        if (currentProducts <= 0) {
            try {
                currentProducts = auctionService.getAllAuctionSummaries().size();
            } catch (Exception ignored) {
            }
            payload.addProperty("totalProducts", currentProducts);
        }

        long currentAuctions = getLongField(payload, "activeAuctions", "activeAuction", "totalAuctions");
        if (currentAuctions <= 0) {
            try {
                long openCount = auctionService.getOpenAuctionSummaries().size();
                currentAuctions = openCount > 0 ? openCount : auctionService.getAllAuctionSummaries().size();
            } catch (Exception ignored) {
            }
            payload.addProperty("activeAuctions", currentAuctions);
            payload.addProperty("totalAuctions", currentAuctions);
        }

        long currentUsers = getLongField(payload, "totalUsers", "userCount", "totalBidders");
        if (currentUsers <= 0) {
            try {
                currentUsers = userDAO.getAllUsers().size();
            } catch (Exception ignored) {
            }
            payload.addProperty("totalUsers", currentUsers);
        }

        send(handler, request.getRequestId(), true, "OK", gson.toJson(payload));
    }

    private long getLongField(JsonObject obj, String... keys) {
        if (obj == null) return 0;
        for (String key : keys) {
            if (obj.has(key) && !obj.get(key).isJsonNull()) {
                try {
                    return obj.get(key).getAsLong();
                } catch (Exception ignored) {
                }
            }
        }
        return 0;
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

    private void getUserBidHistory(ApiRequest request, ClientHandler handler) {
        JsonObject json = jsonObject(request);
        String userId = json.has("userId") && !json.get("userId").isJsonNull()
                ? json.get("userId").getAsString().trim() : null;

        if ((userId == null || userId.isBlank() || "-1".equals(userId) || "0".equals(userId))
                && json.has("username") && !json.get("username").isJsonNull()) {
            userId = userDAO.findUserIdByUsername(json.get("username").getAsString());
        }

        List<UserBidHistoryDTO> history = (userId != null && !userId.isBlank())
                ? auctionDAO.findUserBidHistory(userId)
                : List.of();

        send(handler, request.getRequestId(), true, "OK", gson.toJson(history));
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
        JsonObject json = jsonObject(request);
        String userId = json.has("userId") && !json.get("userId").isJsonNull()
                ? json.get("userId").getAsString() : null;
        if ((userId == null || userId.isBlank() || "-1".equals(userId))
                && json.has("username") && !json.get("username").isJsonNull()) {
            userId = userDAO.findUserIdByUsername(json.get("username").getAsString());
        }
        UserProfileDTO profile = userId != null ? userDAO.getProfile(userId) : null;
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
        String sellerId, name, category, description, imageUrl, imageBase64, imageExt, startTime, endTime;
        double startPrice, stepPrice;
    }

    private static class UpdateProductPayload {
        String itemId, sellerId, name, category, description, imageUrl, imageBase64, imageExt, startTime, endTime;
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