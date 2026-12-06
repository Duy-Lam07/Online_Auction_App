package com.auction.client.controller;

import com.auction.client.session.UserSession;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.lang.reflect.Type;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public class PheDuyetSanPhamController {

    private static final ExecutorService APPROVAL_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "approval-mode-worker");
        t.setDaemon(false);
        return t;
    });

    @FXML private StackPane switchTrack;
    @FXML private Circle switchThumb;
    @FXML private Label lblProductCount;
    @FXML private FlowPane cardsContainer;

    private boolean approvalEnabled = true;
    private final AtomicLong toggleEpoch = new AtomicLong(0);
    private TranslateTransition activeTransition;
    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final DateTimeFormatter inputFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final DateTimeFormatter displayFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final Gson gson = new Gson();

    public static class ApprovalProductItem {
        private String auctionId;
        private String itemId;
        private String itemName;
        private String description;
        private String category;
        private String imageUrl;
        private double startingPrice;
        private double currentHighestBid;
        private double stepPrice;
        private String startTime;
        private String endTime;
        private String createdAt;
        private String status;
        private String sellerUsername;

        public String getAuctionId() { return auctionId; }
        public String getItemId() { return itemId; }
        public String getItemName() { return itemName != null ? itemName : "Sản phẩm"; }
        public String getDescription() { return description; }
        public String getCategory() { return category != null ? category.toUpperCase() : "OTHER"; }
        public String getImageUrl() { return imageUrl; }
        public double getStartingPrice() { return startingPrice; }
        public double getCurrentHighestBid() { return currentHighestBid; }
        public double getStepPrice() { return stepPrice; }
        public String getStartTime() { return startTime; }
        public String getEndTime() { return endTime; }
        public String getCreatedAt() { return createdAt; }
        public String getStatus() { return status; }
        public String getSellerUsername() {
            return (sellerUsername != null && !sellerUsername.isBlank()) ? sellerUsername : "Seller";
        }
    }

    @FXML
    public void initialize() {
        Boolean cachedMode = UserSession.getInstance().getProductApprovalEnabled();
        if (cachedMode != null) {
            approvalEnabled = cachedMode;
        }
        updateSwitchUI(approvalEnabled, false);
        loadApprovalModeFromServer();
        loadProductsFromServer();
    }

    @FXML
    private void handleToggleApprovalMode() {
        final boolean previousState = approvalEnabled;
        final boolean nextState = !previousState;
        final long opEpoch = toggleEpoch.incrementAndGet();

        approvalEnabled = nextState;
        UserSession.getInstance().setProductApprovalEnabled(nextState);
        updateSwitchUI(nextState, true);

        APPROVAL_EXECUTOR.submit(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("enabled", nextState);

                ApiRequest req = new ApiRequest("SET_APPROVAL_MODE", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                if (res != null && res.isSuccess()) {
                    boolean persisted = nextState;
                    if (res.getData() != null && !res.getData().isBlank()) {
                        JsonObject dataObj = gson.fromJson(res.getData(), JsonObject.class);
                        if (dataObj != null && dataObj.has("enabled")) {
                            persisted = dataObj.get("enabled").getAsBoolean();
                        }
                    }
                    final boolean finalPersisted = persisted;
                    Platform.runLater(() -> {
                        if (toggleEpoch.get() == opEpoch) {
                            approvalEnabled = finalPersisted;
                            UserSession.getInstance().setProductApprovalEnabled(finalPersisted);
                            updateSwitchUI(finalPersisted, false);
                        }
                    });
                } else {
                    String err = res != null ? res.getMessage() : "Server chưa hỗ trợ API SET_APPROVAL_MODE!";
                    rollbackToggleOnFailure(opEpoch, previousState, "Lỗi", err);
                }
            } catch (Exception e) {
                rollbackToggleOnFailure(opEpoch, previousState, "Lỗi kết nối", e.getMessage());
            }
        });
    }

    private void rollbackToggleOnFailure(long opEpoch, boolean previousState, String title, String message) {
        Platform.runLater(() -> {
            if (toggleEpoch.get() == opEpoch) {
                approvalEnabled = previousState;
                UserSession.getInstance().setProductApprovalEnabled(previousState);
                updateSwitchUI(previousState, true);
            }
            showAlert(Alert.AlertType.ERROR, title, message);
        });
    }

    private void loadApprovalModeFromServer() {
        final long loadEpoch = toggleEpoch.get();
        APPROVAL_EXECUTOR.submit(() -> {
            try {
                ApiRequest req = new ApiRequest("GET_APPROVAL_MODE", "{}");
                ApiResponse res = ApiClient.getInstance().request(req);
                if (res != null && res.isSuccess() && res.getData() != null) {
                    JsonObject obj = gson.fromJson(res.getData(), JsonObject.class);
                    if (obj != null && obj.has("enabled")) {
                        boolean serverState = obj.get("enabled").getAsBoolean();
                        Platform.runLater(() -> {
                            if (toggleEpoch.get() == loadEpoch) {
                                approvalEnabled = serverState;
                                UserSession.getInstance().setProductApprovalEnabled(serverState);
                                updateSwitchUI(serverState, false);
                            }
                        });
                    }
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void updateSwitchUI(boolean enabled, boolean animate) {
        if (switchTrack == null || switchThumb == null) return;

        if (activeTransition != null) {
            activeTransition.stop();
            activeTransition = null;
        }

        switchTrack.setStyle(enabled
                ? "-fx-background-color: #22c55e; -fx-background-radius: 12; -fx-cursor: hand;"
                : "-fx-background-color: #cbd5e1; -fx-background-radius: 12; -fx-cursor: hand;");

        double targetX = enabled ? 10.0 : -10.0;
        if (animate) {
            activeTransition = new TranslateTransition(Duration.millis(150), switchThumb);
            activeTransition.setToX(targetX);
            activeTransition.play();
        } else {
            switchThumb.setTranslateX(targetX);
        }
    }

    @FXML
    private void handleRefresh() {
        loadApprovalModeFromServer();
        loadProductsFromServer();
    }

    private void loadProductsFromServer() {
        new Thread(() -> {
            try {
                ApiRequest req = new ApiRequest("GET_ALL_AUCTIONS", "{}");
                ApiResponse res = ApiClient.getInstance().request(req);

                if (res != null && res.isSuccess() && res.getData() != null) {
                    Type listType = new TypeToken<List<ApprovalProductItem>>() {}.getType();
                    List<ApprovalProductItem> list = gson.fromJson(res.getData(), listType);
                    if (list == null) list = new ArrayList<>();

                    final List<ApprovalProductItem> finalList = list;
                    Platform.runLater(() -> renderCards(finalList));
                }
            } catch (Exception e) {
                Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi tải dữ liệu", e.getMessage()));
            }
        }).start();
    }

    private void renderCards(List<ApprovalProductItem> items) {
        if (lblProductCount != null) {
            lblProductCount.setText("Có " + items.size() + " sản phẩm.");
        }
        if (cardsContainer == null) return;

        cardsContainer.getChildren().clear();
        for (ApprovalProductItem item : items) {
            cardsContainer.getChildren().add(buildProductCard(item));
        }
    }

    private VBox buildProductCard(ApprovalProductItem item) {
        VBox card = new VBox(8);
        card.setPrefWidth(262);
        card.setMinWidth(262);
        card.setMaxWidth(262);
        card.setStyle(
                "-fx-background-color: white;" +
                        "-fx-background-radius: 12;" +
                        "-fx-border-color: #e2e8f0;" +
                        "-fx-border-radius: 12;" +
                        "-fx-padding: 16 18 16 18;" +
                        "-fx-effect: dropshadow(three-pass-box, rgba(15, 23, 42, 0.06), 10, 0, 0, 3);"
        );

        Label lblName = new Label(item.getItemName());
        lblName.setWrapText(true);
        lblName.setStyle("-fx-text-fill: #1e293b; -fx-font-size: 16px; -fx-font-weight: bold;");

        Label lblPrice = new Label(formatter.format(item.getStartingPrice()) + " VND");
        lblPrice.setStyle("-fx-text-fill: #0284c7; -fx-font-size: 14px; -fx-font-weight: bold;");

        boolean isPending = isPendingStatus(item.getStatus());
        boolean isRejected = isRejectedStatus(item.getStatus());

        Label lblBadge = new Label(isPending ? "Chờ duyệt" : (isRejected ? "Từ chối" : "Đã duyệt"));
        String badgeBg = isPending ? "#f59e0b" : (isRejected ? "#ef4444" : "#22c55e");
        lblBadge.setStyle(
                "-fx-background-color: " + badgeBg + ";" +
                        "-fx-text-fill: white;" +
                        "-fx-font-size: 11px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-background-radius: 12;" +
                        "-fx-padding: 3 10 3 10;"
        );

        VBox metaBox = new VBox(3);
        metaBox.setPadding(new Insets(2, 0, 4, 0));

        Label lblSeller = new Label("Seller: " + item.getSellerUsername());
        lblSeller.setStyle("-fx-text-fill: #64748b; -fx-font-size: 11.5px;");

        Label lblCategory = new Label("Loại: " + item.getCategory());
        lblCategory.setStyle("-fx-text-fill: #64748b; -fx-font-size: 11.5px;");

        String rawTime = (item.getCreatedAt() != null && !item.getCreatedAt().isBlank())
                ? item.getCreatedAt() : item.getStartTime();
        Label lblTime = new Label("Tạo lúc: " + formatDisplayTime(rawTime));
        lblTime.setStyle("-fx-text-fill: #64748b; -fx-font-size: 11.5px;");

        metaBox.getChildren().addAll(lblSeller, lblCategory, lblTime);

        HBox actionBox = new HBox(8);
        actionBox.setAlignment(Pos.CENTER_LEFT);
        actionBox.setPadding(new Insets(4, 0, 0, 0));

        Button btnDetail = createActionButton("Chi tiết", "#0284c7");
        btnDetail.setOnAction(e -> showDetailDialog(item));
        actionBox.getChildren().add(btnDetail);

        if (isPending) {
            Button btnApprove = createActionButton("Duyệt", "#0284c7");
            btnApprove.setOnAction(e -> handleApprove(item));

            Button btnReject = createActionButton("Từ chối", "#ef4444");
            btnReject.setOnAction(e -> handleReject(item));

            actionBox.getChildren().addAll(btnApprove, btnReject);
        }

        card.getChildren().addAll(lblName, lblPrice, lblBadge, metaBox, actionBox);
        return card;
    }

    private Button createActionButton(String text, String bgColor) {
        Button btn = new Button(text);
        btn.setStyle(
                "-fx-background-color: " + bgColor + ";" +
                        "-fx-text-fill: white;" +
                        "-fx-font-size: 12px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-background-radius: 6;" +
                        "-fx-padding: 6 12 6 12;" +
                        "-fx-cursor: hand;"
        );
        return btn;
    }

    private void handleApprove(ApprovalProductItem item) {
        sendApprovalDecision("APPROVE_AUCTION", item, "Đã duyệt sản phẩm \"" + item.getItemName() + "\"!");
    }

    private void handleReject(ApprovalProductItem item) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận từ chối");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc chắn muốn từ chối sản phẩm \"" + item.getItemName() + "\" không?");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            sendApprovalDecision("REJECT_AUCTION", item, "Đã từ chối sản phẩm \"" + item.getItemName() + "\"!");
        }
    }

    private void sendApprovalDecision(String action, ApprovalProductItem item, String successMsg) {
        new Thread(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("auctionId", item.getAuctionId());
                payload.addProperty("itemId", item.getItemId());

                ApiRequest req = new ApiRequest(action, gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);

                Platform.runLater(() -> {
                    if (res != null && res.isSuccess()) {
                        showAlert(Alert.AlertType.INFORMATION, "Thành công", successMsg);
                        loadProductsFromServer();
                    } else {
                        showAlert(Alert.AlertType.ERROR, "Thất bại",
                                res != null ? res.getMessage() : "Server chưa hỗ trợ lệnh " + action);
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", e.getMessage()));
            }
        }).start();
    }

    private void showDetailDialog(ApprovalProductItem item) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Chi tiết sản phẩm");
        dialog.setHeaderText(item.getItemName());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox content = new VBox(12);
        content.setPadding(new Insets(12));
        content.setPrefWidth(450);

        if (item.getImageUrl() != null && !item.getImageUrl().isBlank()) {
            try {
                ImageView imageView = new ImageView(new Image(item.getImageUrl(), 420, 200, true, true));
                content.getChildren().add(imageView);
            } catch (Exception ignored) {
            }
        }

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(8);
        grid.addRow(0, new Label("Người bán:"), new Label(item.getSellerUsername()));
        grid.addRow(1, new Label("Danh mục:"), new Label(item.getCategory()));
        grid.addRow(2, new Label("Giá khởi điểm:"), new Label(formatter.format(item.getStartingPrice()) + " VND"));
        grid.addRow(3, new Label("Bước giá:"), new Label(formatter.format(item.getStepPrice()) + " VND"));
        grid.addRow(4, new Label("Bắt đầu:"), new Label(formatDisplayTime(item.getStartTime())));
        grid.addRow(5, new Label("Kết thúc:"), new Label(formatDisplayTime(item.getEndTime())));

        TextArea txtDesc = new TextArea(
                item.getDescription() != null && !item.getDescription().isBlank()
                        ? item.getDescription() : "Không có mô tả."
        );
        txtDesc.setEditable(false);
        txtDesc.setWrapText(true);
        txtDesc.setPrefHeight(90);

        content.getChildren().addAll(grid, new Label("Mô tả sản phẩm:"), txtDesc);
        dialog.getDialogPane().setContent(content);
        dialog.showAndWait();
    }

    private boolean isPendingStatus(String status) {
        return status != null && ("PENDING".equalsIgnoreCase(status) || "Chờ duyệt".equalsIgnoreCase(status));
    }

    private boolean isRejectedStatus(String status) {
        return status != null && ("REJECTED".equalsIgnoreCase(status) || "CANCELED".equalsIgnoreCase(status) || "Từ chối".equalsIgnoreCase(status));
    }

    private String formatDisplayTime(String raw) {
        if (raw == null || raw.isBlank() || "null".equalsIgnoreCase(raw)) return "--";
        try {
            String normalized = raw.trim().replace("T", " ");
            if (normalized.length() > 19) normalized = normalized.substring(0, 19);
            LocalDateTime dt = LocalDateTime.parse(normalized, inputFmt);
            return dt.format(displayFmt);
        } catch (Exception e) {
            return raw;
        }
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}