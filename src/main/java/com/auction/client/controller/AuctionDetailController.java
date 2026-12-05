package com.auction.client.controller;

import com.auction.client.session.UserSession;
import com.auction.client.view.PriceLineChart;
import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.BidHistoryPoint;
import com.auction.common.model.users.User;
import com.auction.common.util.ImageSyncUtil;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.auction.server.network.ClientSocket;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class AuctionDetailController implements AutoCloseable {

    @FXML private Pane paneProductDetail;
    @FXML private Pane paneBiddingRoom;

    @FXML private StackPane imageContainer;
    @FXML private ImageView imgProduct;
    @FXML private Label lblProductName;
    @FXML private Label lblCurrentBid;
    @FXML private Label lblRemainingTime;

    @FXML private TextArea txtDescription;
    @FXML private Label lblStartingPrice;
    @FXML private Label lblStepPrice;
    @FXML private Label lblStatus;
    @FXML private Label lblCategory;
    @FXML private Label lblOrigin;
    @FXML private Label lblSeller;

    @FXML private Label lblRoomProductName;
    @FXML private Label lblRoomTimer;
    @FXML private Label lblRoomCurrentBid;
    @FXML private TextField txtGiaThuCong;
    @FXML private Button btnPlaceBid;

    @FXML private Button btnAutoBidStatus;
    @FXML private TextField txtAutoMaxPrice;
    @FXML private TextField txtAutoStepPrice;
    @FXML private Button btnActivateAutoBid;

    @FXML private AnchorPane chartContainer;
    @FXML private TableView<BidHistoryPoint> tableLichSuDatGia;
    @FXML private TableColumn<BidHistoryPoint, String> colTime;
    @FXML private TableColumn<BidHistoryPoint, String> colUser;
    @FXML private TableColumn<BidHistoryPoint, String> colAmount;
    @FXML private TextArea txtThongBao;

    private AuctionSummary currentAuction;
    private String currentAuctionId;
    private String currentItemId;
    private LocalDateTime auctionStartTime;
    private long targetEndTimeMillis;
    private String sellerUsername = "Hệ thống";
    private boolean auctionEnded = false;

    private Timeline countdownTimer;
    private PriceLineChart priceLineChart;
    private String defaultPlaceBidText = "Đặt giá";

    private boolean autoBidEnabled = false;
    private boolean autoBidRequestInFlight = false;
    private double autoMaxPrice = 0;
    private double autoStepPrice = 0;

    private final ObservableList<BidHistoryPoint> bidHistoryList = FXCollections.observableArrayList();
    private Consumer<String> socketListener;

    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final DateTimeFormatter logTimeFmt = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final Gson gson = new Gson();

    @Override
    public void close() {
        disposeAuctionResources();
    }

    @FXML
    public void initialize() {
        if (paneProductDetail != null) paneProductDetail.managedProperty().bind(paneProductDetail.visibleProperty());
        if (paneBiddingRoom != null) paneBiddingRoom.managedProperty().bind(paneBiddingRoom.visibleProperty());

        if (imgProduct != null && imageContainer != null) {
            imgProduct.fitWidthProperty().bind(imageContainer.widthProperty().subtract(20));
            imgProduct.fitHeightProperty().bind(imageContainer.heightProperty().subtract(20));
        }

        if (btnPlaceBid != null && btnPlaceBid.getText() != null && !btnPlaceBid.getText().isEmpty()) {
            defaultPlaceBidText = btnPlaceBid.getText();
        }

        setupBidHistoryTable();
        setupPriceChart();
        showProductDetailPane();

        SceneNavigator.bindEscapeAction(paneProductDetail, () -> {
            if (paneBiddingRoom != null && paneBiddingRoom.isVisible()) {
                handleLeaveRoom(null);
            } else {
                handleBack(null);
            }
        });
    }

    private User getCurrentUser() {
        return UserSession.getInstance().getCurrentUser();
    }

    private String getCurrentUserIdString() {
        User u = getCurrentUser();
        if (u != null && u.getId() != null && !u.getId().isBlank()) {
            return u.getId();
        }
        return String.valueOf(UserSession.getInstance().getUserId());
    }

    private String getLoggedInUsername() {
        User currentUser = getCurrentUser();
        if (currentUser != null && currentUser.getUsername() != null && !currentUser.getUsername().isBlank()) {
            return currentUser.getUsername();
        }
        return "Guest";
    }

    private String getCurrentRole() {
        User currentUser = getCurrentUser();
        if (currentUser != null && currentUser.getRoleDescription() != null) {
            return currentUser.getRoleDescription().name();
        }
        return null;
    }

    private boolean isAdmin() {
        String role = getCurrentRole();
        return role != null && "ADMIN".equalsIgnoreCase(role.trim());
    }

    private long getAvailableBalance() {
        User currentUser = getCurrentUser();
        return currentUser != null ? currentUser.getBalance() : 0L;
    }

    private boolean isCurrentUserLeading() {
        if (currentAuction == null) return false;
        String leader = currentAuction.getLeadingBidderUsername();
        return leader != null && !leader.isBlank() && leader.equalsIgnoreCase(getLoggedInUsername());
    }

    private long getEffectivePurchasingPower() {
        long available = getAvailableBalance();
        if (currentAuction != null && isCurrentUserLeading()) {
            return available + Math.round(currentAuction.getCurrentHighestBid());
        }
        return available;
    }

    private boolean isOwnProduct() {
        String currentUser = getLoggedInUsername();
        return currentUser != null && sellerUsername != null && currentUser.equalsIgnoreCase(sellerUsername);
    }

    private boolean isReadOnlyUser() {
        return isAdmin() || isOwnProduct();
    }

    private boolean isUpcoming() {
        return !auctionEnded && auctionStartTime != null && LocalDateTime.now().isBefore(auctionStartTime);
    }

    private long getSecondsRemaining() {
        if (auctionEnded || targetEndTimeMillis <= 0) return 0;
        return Math.max(0, (targetEndTimeMillis - System.currentTimeMillis()) / 1000L);
    }

    private void setupBidHistoryTable() {
        if (tableLichSuDatGia == null) return;
        colTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getBidTime()));
        colUser.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getBidderUsername()));
        colAmount.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getAmount()) + " VNĐ"));
        tableLichSuDatGia.setItems(bidHistoryList);
    }

    private void setupPriceChart() {
        if (chartContainer == null) return;
        priceLineChart = new PriceLineChart();
        LineChart<String, Number> chart = priceLineChart.getChart();

        AnchorPane.setTopAnchor(chart, 4.0);
        AnchorPane.setBottomAnchor(chart, 4.0);
        AnchorPane.setLeftAnchor(chart, 4.0);
        AnchorPane.setRightAnchor(chart, 4.0);
        chartContainer.getChildren().setAll(chart);
    }

    private void showProductDetailPane() {
        if (paneProductDetail != null) paneProductDetail.setVisible(true);
        if (paneBiddingRoom != null) paneBiddingRoom.setVisible(false);
    }

    private void showBiddingRoomPane() {
        if (paneProductDetail != null) paneProductDetail.setVisible(false);
        if (paneBiddingRoom != null) paneBiddingRoom.setVisible(true);
    }

    public void initData(AuctionSummary auction) {
        setAuction(auction);
    }

    public void setAuction(AuctionSummary auction) {
        disposeAuctionResources();

        this.autoBidEnabled = false;
        this.autoBidRequestInFlight = false;
        this.autoMaxPrice = 0;
        this.autoStepPrice = 0;
        this.sellerUsername = "Hệ thống";
        updateAutoBidStatusUI(false);

        this.currentAuction = auction;
        if (auction == null) {
            this.currentAuctionId = null;
            this.currentItemId = null;
            this.targetEndTimeMillis = 0;
            return;
        }

        this.currentAuctionId = auction.getAuctionId();
        this.currentItemId = auction.getItemId();
        this.auctionStartTime = parseDateTimeSafe(auction.getStartTime());
        this.targetEndTimeMillis = calculateEndTimeMillis(auction.getEndTime());

        String st = auction.getStatus() != null ? auction.getStatus() : "";
        this.auctionEnded = "FINISHED".equalsIgnoreCase(st)
                || "CLOSED".equalsIgnoreCase(st)
                || "PAID".equalsIgnoreCase(st)
                || "Đã kết thúc".equalsIgnoreCase(st);

        boolean readOnlyMode = isReadOnlyUser() || auctionEnded || isUpcoming();
        setBiddingControlsDisabled(readOnlyMode);
        if (btnPlaceBid != null) {
            btnPlaceBid.setText(isReadOnlyUser() ? "Chỉ chế độ xem" : defaultPlaceBidText);
        }

        updatePriceLabels();

        if (lblProductName != null) lblProductName.setText(auction.getItemName());
        if (lblRoomProductName != null) lblRoomProductName.setText(auction.getItemName());

        loadProductImage(auction.getImageUrl());

        if (txtDescription != null) {
            txtDescription.setText(auction.getDescription() != null ? auction.getDescription() : "Không có mô tả.");
            txtDescription.setEditable(false);
        }

        if (lblStartingPrice != null) lblStartingPrice.setText(formatter.format(auction.getStartingPrice()) + " VNĐ");
        if (lblStepPrice != null) lblStepPrice.setText(formatter.format(auction.getStepPrice()) + " VNĐ");
        if (lblCategory != null) lblCategory.setText(auction.getCategory() != null ? auction.getCategory() : "Khác");
        if (lblOrigin != null) lblOrigin.setText("Việt Nam");
        if (lblSeller != null) lblSeller.setText(sellerUsername);
        if (txtAutoStepPrice != null) {
            txtAutoStepPrice.setPromptText("Bước nâng (>= " + formatter.format(auction.getStepPrice()) + ")");
        }

        updateMinBidPrompt();

        if (txtThongBao != null) {
            txtThongBao.clear();
            appendLog("Đã kết nối vào phòng đấu giá sản phẩm: " + auction.getItemName());
            if (isAdmin()) {
                appendLog("Chế độ chỉ xem: Quản trị viên không được phép tham gia đấu giá.");
            } else if (isOwnProduct()) {
                appendLog("Chế độ chỉ xem: Chủ sản phẩm không thể tham gia đặt giá.");
            }
        }

        wireSocketListener();
        joinAuctionRoomOnServer();
        loadBidHistoryAndDetailsFromServer();
        loadAutoBidStateFromServer();
        refreshUserBalanceAsync();
        startCountdownTimer();
    }

    private void joinAuctionRoomOnServer() {
        if (currentItemId == null || currentItemId.isBlank()) return;
        ClientSocket.getInstance().sendMessage("JOIN:" + currentItemId);
    }

    private void wireSocketListener() {
        socketListener = message -> {
            try {
                if (message == null) return;

                if (message.startsWith("WALLET_UPDATED:")) {
                    handleWalletUpdated(message.substring("WALLET_UPDATED:".length()));
                    return;
                }

                if (currentAuction == null || currentItemId == null) return;

                if (message.startsWith("SYNC_TIME:") || message.startsWith("TIME_EXTENDED:")) {
                    String[] parts = message.split(":");
                    if (parts.length >= 3 && parts[1].equals(currentItemId)) {
                        long newServerSeconds = Math.max(0, Long.parseLong(parts[2]));
                        long newTargetMillis = System.currentTimeMillis() + newServerSeconds * 1000L;
                        Platform.runLater(() -> {
                            this.targetEndTimeMillis = newTargetMillis;
                            if (message.startsWith("TIME_EXTENDED:")) {
                                appendLog("⚡ Anti-Sniping: Phiên đấu giá đã được gia hạn thêm! Còn lại " + newServerSeconds + " giây.");
                                showAlert(Alert.AlertType.INFORMATION, "Thông báo", "Phiên đấu giá đã được gia hạn thêm!");
                            }
                        });
                    }
                } else if (message.startsWith("BID_OK:")) {
                    String[] parts = message.split(":", 3);
                    if (parts.length >= 2) {
                        double confirmedPrice = Double.parseDouble(parts[1]);
                        Platform.runLater(() -> appendLog("✔ Đặt giá thành công: " + formatter.format(confirmedPrice) + " VNĐ"));
                    }
                    refreshUserBalanceAsync();
                } else if (message.startsWith("UPDATE_PRICE:")) {
                    handleUpdatePriceMessage(message);
                } else if (message.startsWith("AUTOBID_OK:") || message.startsWith("AUTOBID_SUCCESS:")) {
                    handleAutoBidSuccess(message);
                } else if (message.startsWith("AUTOBID_CANCELLED") || message.startsWith("AUTOBID_STOPPED:")) {
                    handleAutoBidCancelled(message);
                } else if (message.startsWith("BID_ERROR:")) {
                    String[] parts = message.split(":", 3);
                    String errorMsg = parts[parts.length - 1];
                    Platform.runLater(() -> appendLog("⚠ Lỗi đấu giá: " + errorMsg));
                    showAlert(Alert.AlertType.ERROR, "Lỗi đấu giá", errorMsg);
                } else if (message.startsWith("AUTOBID_ERROR:")) {
                    String[] parts = message.split(":", 3);
                    String errorMsg = parts[parts.length - 1];
                    Platform.runLater(() -> {
                        autoBidRequestInFlight = false;
                        autoBidEnabled = false;
                        updateAutoBidStatusUI(false);
                        appendLog("⚠ Lỗi tự động đấu giá: " + errorMsg);
                    });
                    showAlert(Alert.AlertType.ERROR, "Lỗi đặt giá tự động", errorMsg);
                } else if (message.startsWith("ERROR:")) {
                    String errText = message.substring(message.indexOf(':') + 1);
                    Platform.runLater(() -> {
                        autoBidRequestInFlight = false;
                        appendLog("⚠ Server: " + errText);
                    });
                    showAlert(Alert.AlertType.ERROR, "Lỗi", errText);
                } else if (message.startsWith("AUCTION_ENDED")) {
                    handleAuctionEndedMessage(message);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        };
        ClientSocket.getInstance().addMessageListener(socketListener);
    }

    private void handleWalletUpdated(String walletJson) {
        try {
            WalletPayload wallet = gson.fromJson(walletJson, WalletPayload.class);
            User currentUser = getCurrentUser();
            if (wallet != null && currentUser != null && wallet.availableBalance() >= 0) {
                currentUser.loadWallet(wallet.availableBalance(), wallet.unavailableBalance());
            }
        } catch (Exception ignored) {
        }
    }

    private void handleUpdatePriceMessage(String message) {
        String[] parts = message.split(":", 5);
        if (parts.length < 4 || !parts[1].equals(currentItemId)) return;

        double newPrice = Double.parseDouble(parts[2]);
        String leaderUsername = parts[3];

        Platform.runLater(() -> {
            if (currentAuction == null) return;

            currentAuction.setCurrentHighestBid(newPrice);
            currentAuction.setLeadingBidderUsername(leaderUsername);
            updatePriceLabels();
            updateMinBidPrompt();

            String timeNow = LocalTime.now().format(logTimeFmt);
            if (leaderUsername != null && !leaderUsername.isBlank() && !"NONE".equalsIgnoreCase(leaderUsername)) {
                bidHistoryList.add(0, new BidHistoryPoint(newPrice, timeNow, leaderUsername));
                if (tableLichSuDatGia != null) tableLichSuDatGia.refresh();
                if (priceLineChart != null) priceLineChart.addPricePoint(timeNow, newPrice);
                appendLog(leaderUsername + " đã đặt giá mới: " + formatter.format(newPrice) + " VNĐ");
            }

            if (autoBidEnabled) {
                double sessionStep = Math.max(1.0, currentAuction.getStepPrice());
                boolean reachedCeilingAsLeader = getLoggedInUsername().equalsIgnoreCase(leaderUsername)
                        && newPrice >= autoMaxPrice;
                boolean outbidBeyondReach = !getLoggedInUsername().equalsIgnoreCase(leaderUsername)
                        && (newPrice + sessionStep > autoMaxPrice);

                if (reachedCeilingAsLeader || outbidBeyondReach) {
                    autoBidEnabled = false;
                    autoBidRequestInFlight = false;
                    updateAutoBidStatusUI(false);
                    appendLog("Auto-Bid đã tự động dừng do đã đạt ngưỡng tối đa (" + formatter.format(autoMaxPrice) + " VNĐ).");
                }
            }

            refreshUserBalanceAsync();
        });
    }

    private void handleAutoBidSuccess(String message) {
        String[] parts = message.split(":");
        if (parts.length < 3) return;

        try {
            double maxBid;
            double step;

            if (parts[1].equals(currentItemId) && parts.length >= 4) {
                maxBid = Double.parseDouble(parts[2]);
                step = Double.parseDouble(parts[3]);
            } else {
                maxBid = Double.parseDouble(parts[1]);
                try {
                    step = Double.parseDouble(parts[2]);
                } catch (NumberFormatException e) {
                    step = 0;
                }
            }

            double finalStep = step;
            Platform.runLater(() -> {
                this.autoBidRequestInFlight = false;
                this.autoMaxPrice = maxBid;
                this.autoStepPrice = finalStep;
                this.autoBidEnabled = true;
                updateAutoBidStatusUI(true);
                appendLog("Đã kích hoạt Auto-Bid: Trần " + formatter.format(maxBid) + " VNĐ"
                        + (finalStep > 0 ? ", bước nâng " + formatter.format(finalStep) + " VNĐ." : "."));
            });
            showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã kích hoạt và lưu cấu hình tự động đấu giá!");
        } catch (NumberFormatException e) {
            Platform.runLater(() -> this.autoBidRequestInFlight = false);
            System.err.println("Lỗi Parse AutoBid: Dữ liệu không hợp lệ -> " + message);
            showAlert(Alert.AlertType.ERROR, "Lỗi cấu hình", "Không thể xử lý dữ liệu phản hồi AutoBid từ hệ thống!");
        }
    }

    private void handleAutoBidCancelled(String message) {
        String reason = "Đấu giá tự động đã dừng.";
        if (message.contains(":")) {
            String[] parts = message.split(":", 3);
            if (parts.length >= 2 && !parts[1].isBlank() && !parts[1].equals(currentItemId) && parts[1].matches("\\d+")) {
                return;
            }
            if (parts.length == 3 && !parts[2].isBlank()) {
                reason = parts[2];
            }
        }

        String finalReason = reason;
        Platform.runLater(() -> {
            this.autoBidRequestInFlight = false;
            this.autoBidEnabled = false;
            this.autoStepPrice = 0;
            updateAutoBidStatusUI(false);
            appendLog("Auto-Bid: " + finalReason);
        });
        showAlert(Alert.AlertType.INFORMATION, "Auto-Bid", finalReason);
    }

    private void handleAuctionEndedMessage(String message) {
        String[] parts = message.split(":", 5);
        if (parts.length >= 4) {
            if (!parts[1].equals(currentItemId)) return;
            double finalPrice = Double.parseDouble(parts[2]);
            String winner = parts[3];
            Platform.runLater(() -> handleAuctionEndedUI(finalPrice, winner));
        } else {
            Platform.runLater(() -> {
                double fallbackPrice = currentAuction != null ? currentAuction.getCurrentHighestBid() : 0;
                String fallbackWinner = currentAuction != null ? currentAuction.getLeadingBidderUsername() : "";
                handleAuctionEndedUI(fallbackPrice, fallbackWinner);
            });
        }
    }

    private void handleAuctionEndedUI(double finalPrice, String winnerUsername) {
        this.auctionEnded = true;
        this.autoBidEnabled = false;
        this.autoBidRequestInFlight = false;
        this.targetEndTimeMillis = 0;
        updateAutoBidStatusUI(false);

        if (currentAuction != null) {
            currentAuction.setCurrentHighestBid(finalPrice);
            currentAuction.setLeadingBidderUsername(winnerUsername);
        }

        setBiddingControlsDisabled(true);
        stopCountdownTimer();

        if (lblRemainingTime != null) {
            lblRemainingTime.setText("PHIÊN ĐÃ KẾT THÚC");
            lblRemainingTime.setStyle("-fx-text-fill: gray;");
        }
        if (lblRoomTimer != null) {
            lblRoomTimer.setText("PHIÊN ĐÃ KẾT THÚC");
            lblRoomTimer.setStyle("-fx-text-fill: gray;");
        }
        if (lblStatus != null) lblStatus.setText("Đã kết thúc");
        updatePriceLabels();

        if (winnerUsername == null || winnerUsername.isBlank() || "NONE".equalsIgnoreCase(winnerUsername)) {
            appendLog("Phiên đấu giá đã kết thúc! Không có người đặt giá.");
        } else {
            appendLog("Phiên đấu giá đã kết thúc! Người chiến thắng: " + winnerUsername
                    + " với mức giá " + formatter.format(finalPrice) + " VNĐ.");
        }

        refreshUserBalanceAsync();
    }

    private void loadBidHistoryAndDetailsFromServer() {
        if (currentAuction == null) return;
        String auctionId = currentAuction.getAuctionId();
        String itemId = currentAuction.getItemId();
        double startingPrice = currentAuction.getStartingPrice();

        CompletableFuture.runAsync(() -> {
            List<BidHistoryPoint> history = new ArrayList<>();
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("auctionId", auctionId);
                payload.addProperty("itemId", itemId);

                ApiRequest req = new ApiRequest("GET_BID_HISTORY", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);
                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isEmpty()) {
                    Type listType = new TypeToken<List<BidHistoryPoint>>() {}.getType();
                    List<BidHistoryPoint> parsed = gson.fromJson(res.getData(), listType);
                    if (parsed != null) history.addAll(parsed);
                }
            } catch (Exception e) {
                System.err.println("Không tải được lịch sử đặt giá phiên: " + e.getMessage());
            }

            Platform.runLater(() -> {
                if (currentAuctionId == null || !currentAuctionId.equals(auctionId)) return;

                if (lblSeller != null) lblSeller.setText(sellerUsername);
                if (isReadOnlyUser()) {
                    setBiddingControlsDisabled(true);
                    if (btnPlaceBid != null) btnPlaceBid.setText("Chỉ chế độ xem");
                    updateMinBidPrompt();
                }

                bidHistoryList.setAll(history);
                if (tableLichSuDatGia != null) tableLichSuDatGia.refresh();

                if (priceLineChart != null) {
                    priceLineChart.clearData();
                    if (history.isEmpty()) {
                        priceLineChart.addPricePoint("Khởi điểm", startingPrice);
                    } else {
                        int startIdx = Math.max(0, history.size() - 40);
                        priceLineChart.addPricePoint("Khởi điểm", startingPrice);
                        for (int i = startIdx; i < history.size(); i++) {
                            BidHistoryPoint pt = history.get(i);
                            priceLineChart.addPricePoint(formatBidTimeForChart(pt.getBidTime()), pt.getAmount());
                        }
                    }
                }
            });
        });
    }

    private void loadAutoBidStateFromServer() {
        if (currentAuction == null || isReadOnlyUser() || auctionEnded) return;
        String itemId = currentItemId;
        String auctionId = currentAuctionId;
        String userId = getCurrentUserIdString();

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("itemId", itemId);
                payload.addProperty("auctionId", auctionId);
                payload.addProperty("bidderId", userId);
                payload.addProperty("username", getLoggedInUsername());

                ApiRequest req = new ApiRequest("GET_AUTOBID", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);
                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isBlank()) {
                    JsonObject obj = gson.fromJson(res.getData(), JsonObject.class);
                    if (obj != null && obj.has("active") && obj.get("active").getAsBoolean()) {
                        double maxBid = obj.has("maxBid") ? obj.get("maxBid").getAsDouble() : 0;
                        double stepPrice = obj.has("stepPrice") ? obj.get("stepPrice").getAsDouble() : 0;

                        Platform.runLater(() -> {
                            if (currentItemId == null || !currentItemId.equals(itemId) || maxBid <= 0) return;
                            this.autoMaxPrice = maxBid;
                            this.autoStepPrice = stepPrice;
                            this.autoBidEnabled = true;
                            this.autoBidRequestInFlight = false;
                            updateAutoBidStatusUI(true);

                            if (txtAutoMaxPrice != null) {
                                txtAutoMaxPrice.setText(formatNumberForProtocol(maxBid));
                            }
                            if (txtAutoStepPrice != null && stepPrice > 0) {
                                txtAutoStepPrice.setText(formatNumberForProtocol(stepPrice));
                            }
                            appendLog("Đã khôi phục cấu hình Auto-Bid: Trần " + formatter.format(maxBid)
                                    + " VNĐ" + (stepPrice > 0 ? ", bước nâng " + formatter.format(stepPrice) + " VNĐ." : "."));
                        });
                    }
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void refreshUserBalanceAsync() {
        User currentUser = getCurrentUser();
        if (currentUser == null) return;

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("userId", getCurrentUserIdString());
                payload.addProperty("username", getLoggedInUsername());

                ApiRequest req = new ApiRequest("GET_WALLET", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);
                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isBlank()) {
                    WalletPayload wallet = gson.fromJson(res.getData(), WalletPayload.class);
                    if (wallet != null && wallet.availableBalance() >= 0) {
                        currentUser.loadWallet(wallet.availableBalance(), wallet.unavailableBalance());
                    }
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void loadProductImage(String imagePath) {
        ImageSyncUtil.loadIntoImageView(imagePath, imgProduct);
    }

    private void updatePriceLabels() {
        if (currentAuction == null) return;
        String priceText = "Current Bid: " + formatter.format(currentAuction.getCurrentHighestBid()) + " VNĐ";
        if (lblCurrentBid != null) lblCurrentBid.setText(priceText);
        if (lblRoomCurrentBid != null) lblRoomCurrentBid.setText(priceText);
        if (lblStatus != null) {
            if (auctionEnded) {
                lblStatus.setText("Đã kết thúc");
            } else if (isUpcoming()) {
                lblStatus.setText("Sắp diễn ra");
            } else {
                lblStatus.setText("Đang diễn ra");
            }
        }
    }

    private void updateMinBidPrompt() {
        if (currentAuction == null || txtGiaThuCong == null) return;
        if (isAdmin()) {
            txtGiaThuCong.setPromptText("Quản trị viên chỉ xem diễn biến, không thể đặt giá");
        } else if (isOwnProduct()) {
            txtGiaThuCong.setPromptText("Chủ sản phẩm chỉ xem diễn biến, không thể đặt giá");
        } else if (auctionEnded) {
            txtGiaThuCong.setPromptText("Phiên đấu giá đã kết thúc");
        } else {
            double minNextBid = currentAuction.getCurrentHighestBid() + currentAuction.getStepPrice();
            txtGiaThuCong.setPromptText("Tối thiểu: " + formatter.format(minNextBid) + " VNĐ");
        }
    }

    private void startCountdownTimer() {
        stopCountdownTimer();
        tickCountdown();

        countdownTimer = new Timeline(new KeyFrame(Duration.seconds(1), e -> tickCountdown()));
        countdownTimer.setCycleCount(Animation.INDEFINITE);
        countdownTimer.play();
    }

    private void tickCountdown() {
        if (currentAuction == null) return;

        if (auctionEnded) {
            setTimerLabels("PHIÊN ĐÃ KẾT THÚC", "-fx-text-fill: gray;");
            if (lblStatus != null) lblStatus.setText("Đã kết thúc");
            setBiddingControlsDisabled(true);
            stopCountdownTimer();
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        if (auctionStartTime != null && now.isBefore(auctionStartTime)) {
            setBiddingControlsDisabled(true);
            long secsToStart = ChronoUnit.SECONDS.between(now, auctionStartTime);
            String text = String.format("BẮT ĐẦU SAU: %02d:%02d:%02d",
                    secsToStart / 3600, (secsToStart % 3600) / 60, secsToStart % 60);
            setTimerLabels(text, "-fx-text-fill: #f59e0b;");
            if (lblStatus != null) lblStatus.setText("Sắp diễn ra");
            return;
        }

        long remaining = getSecondsRemaining();
        if (remaining > 0) {
            setBiddingControlsDisabled(isReadOnlyUser());
            String text = String.format("%02d:%02d:%02d",
                    remaining / 3600, (remaining % 3600) / 60, remaining % 60);
            String style = remaining <= 30
                    ? "-fx-text-fill: #ef4444; -fx-font-weight: bold;"
                    : "-fx-text-fill: #22c55e; -fx-font-weight: bold;";
            setTimerLabels(text, style);
            if (lblStatus != null) lblStatus.setText("Đang diễn ra");
        } else {
            double finalPrice = currentAuction.getCurrentHighestBid();
            String winner = currentAuction.getLeadingBidderUsername();
            handleAuctionEndedUI(finalPrice, winner);
        }
    }

    private void setTimerLabels(String text, String style) {
        if (lblRemainingTime != null) {
            lblRemainingTime.setText(text);
            if (style != null) lblRemainingTime.setStyle(style);
        }
        if (lblRoomTimer != null) {
            lblRoomTimer.setText(text);
            if (style != null) lblRoomTimer.setStyle(style);
        }
    }

    private void stopCountdownTimer() {
        if (countdownTimer != null) {
            countdownTimer.stop();
            countdownTimer = null;
        }
    }

    private void setBiddingControlsDisabled(boolean disabled) {
        boolean effectiveDisabled = disabled || isReadOnlyUser();
        if (txtGiaThuCong != null) txtGiaThuCong.setDisable(effectiveDisabled);
        if (btnPlaceBid != null) btnPlaceBid.setDisable(effectiveDisabled);
        if (txtAutoMaxPrice != null) txtAutoMaxPrice.setDisable(effectiveDisabled || autoBidEnabled);
        if (txtAutoStepPrice != null) txtAutoStepPrice.setDisable(effectiveDisabled || autoBidEnabled);
        if (btnActivateAutoBid != null) btnActivateAutoBid.setDisable(effectiveDisabled);
        if (btnAutoBidStatus != null) btnAutoBidStatus.setDisable(effectiveDisabled);
    }

    private void updateAutoBidStatusUI(boolean active) {
        boolean lockInputs = active || isReadOnlyUser() || auctionEnded || isUpcoming();
        if (txtAutoMaxPrice != null) {
            txtAutoMaxPrice.setDisable(lockInputs);
        }
        if (txtAutoStepPrice != null) {
            txtAutoStepPrice.setDisable(lockInputs);
        }
        if (btnAutoBidStatus != null) {
            btnAutoBidStatus.setText(active ? "Auto-Bid: BẬT" : "Auto-Bid: TẮT");
            btnAutoBidStatus.setStyle(active
                    ? "-fx-background-color: #16a34a; -fx-text-fill: white; -fx-font-weight: bold;"
                    : "-fx-background-color: #475569; -fx-text-fill: white;");
        }
        if (btnActivateAutoBid != null) {
            btnActivateAutoBid.setText(active ? "Dừng Auto-Bid" : "Kích hoạt Auto-Bid");
        }
    }

    private void appendLog(String msg) {
        if (txtThongBao == null) return;
        String line = "[" + LocalTime.now().format(logTimeFmt) + "] " + msg + "\n";
        txtThongBao.appendText(line);
    }

    // ================= XỬ LÝ SỰ KIỆN GIAO DIỆN =================

    @FXML
    public void handleEnterRoom(ActionEvent event) {
        showBiddingRoomPane();
        setBiddingControlsDisabled(isReadOnlyUser() || auctionEnded || isUpcoming());
    }

    @FXML
    public void handleJoinRoom(ActionEvent event) {
        handleEnterRoom(event);
    }

    @FXML
    public void handleJoinBiddingRoom(ActionEvent event) {
        handleEnterRoom(event);
    }

    @FXML
    public void handleOpenBiddingRoom(ActionEvent event) {
        handleEnterRoom(event);
    }

    @FXML
    public void handleLeaveRoom(ActionEvent event) {
        showProductDetailPane();
    }

    @FXML
    public void handleBack(ActionEvent event) {
        disposeAuctionResources();
        if (event != null) {
            SceneNavigator.switchToFullScreen(
                    event,
                    SceneNavigator.VIEW_MAIN,
                    SceneNavigator.APP_NAME + " - Danh sách đấu giá"
            );
        } else if (paneProductDetail != null && paneProductDetail.getScene() != null
                && paneProductDetail.getScene().getWindow() instanceof Stage stage) {
            SceneNavigator.switchToFullScreen(
                    stage,
                    SceneNavigator.VIEW_MAIN,
                    SceneNavigator.APP_NAME + " - Danh sách đấu giá",
                    null
            );
        }
    }

    @FXML
    public void handlePlaceBid(ActionEvent event) {
        if (getCurrentUser() == null) {
            showAlert(Alert.AlertType.WARNING, "Chưa đăng nhập", "Vui lòng đăng nhập trước khi đặt giá!");
            return;
        }
        if (isAdmin()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Quản trị viên (Admin) không được phép tham gia đấu giá!");
            return;
        }
        if (isOwnProduct()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Chủ sản phẩm không thể tự đặt giá sản phẩm của mình!");
            return;
        }
        if (currentAuction == null || currentItemId == null || auctionEnded || isUpcoming()) {
            showAlert(Alert.AlertType.WARNING, "Không thể đặt giá", "Phiên đấu giá hiện không mở đặt giá!");
            return;
        }

        double bidAmount = parseAmount(txtGiaThuCong != null ? txtGiaThuCong.getText() : "");
        double minNextBid = currentAuction.getCurrentHighestBid() + currentAuction.getStepPrice();

        if (bidAmount < minNextBid) {
            showAlert(Alert.AlertType.WARNING, "Giá đặt chưa hợp lệ",
                    "Giá đặt tối thiểu phải từ " + formatter.format(minNextBid) + " VNĐ trở lên!");
            return;
        }

        if (bidAmount > getEffectivePurchasingPower()) {
            showAlert(Alert.AlertType.ERROR, "Không đủ số dư",
                    "Số dư khả dụng của bạn không đủ để đặt mức giá " + formatter.format(bidAmount) + " VNĐ!");
            return;
        }

        ClientSocket.getInstance().sendMessage(
                "BID:" + currentItemId + ":" + formatNumberForProtocol(bidAmount) + ":" + getLoggedInUsername()
        );
        if (txtGiaThuCong != null) txtGiaThuCong.clear();
    }

    @FXML
    public void handleToggleAutoBid(ActionEvent event) {
        if (getCurrentUser() == null) {
            showAlert(Alert.AlertType.WARNING, "Chưa đăng nhập", "Vui lòng đăng nhập để sử dụng đấu giá tự động!");
            return;
        }
        if (isAdmin()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Quản trị viên (Admin) không được phép sử dụng đấu giá tự động!");
            return;
        }
        if (isOwnProduct()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Chủ sản phẩm không thể đặt giá tự động cho sản phẩm của mình!");
            return;
        }
        if (currentAuction == null || currentItemId == null || auctionEnded || isUpcoming()) {
            showAlert(Alert.AlertType.WARNING, "Không thể thao tác", "Phiên đấu giá hiện không mở!");
            return;
        }
        if (autoBidRequestInFlight) {
            return;
        }

        String username = getLoggedInUsername();

        if (autoBidEnabled) {
            autoBidRequestInFlight = true;
            ClientSocket.getInstance().sendMessage("CANCEL_AUTOBID:" + currentItemId + ":" + username);
            return;
        }

        double maxPrice = parseAmount(txtAutoMaxPrice != null ? txtAutoMaxPrice.getText() : "");
        double stepPrice = parseAmount(txtAutoStepPrice != null ? txtAutoStepPrice.getText() : "");
        if (stepPrice <= 0) {
            stepPrice = currentAuction.getStepPrice();
        }

        if (stepPrice < currentAuction.getStepPrice()) {
            showAlert(Alert.AlertType.WARNING, "Bước nâng chưa hợp lệ",
                    "Bước nâng tối thiểu là " + formatter.format(currentAuction.getStepPrice()) + " VNĐ!");
            return;
        }
        if (stepPrice >= maxPrice) {
            showAlert(Alert.AlertType.WARNING, "Bước nâng chưa hợp lệ",
                    "Bước nâng phải nhỏ hơn mức giá trần tối đa!");
            return;
        }

        double currentBid = currentAuction.getCurrentHighestBid();
        double minRequiredMax = isCurrentUserLeading()
                ? currentBid + currentAuction.getStepPrice()
                : currentBid + stepPrice;

        if (maxPrice < minRequiredMax) {
            showAlert(Alert.AlertType.WARNING, "Giá trần chưa hợp lệ",
                    "Giá trần Auto-Bid phải từ " + formatter.format(minRequiredMax) + " VNĐ trở lên!");
            return;
        }
        if (maxPrice > getEffectivePurchasingPower()) {
            showAlert(Alert.AlertType.ERROR, "Không đủ số dư",
                    "Số dư khả dụng của bạn không đủ cho mức trần " + formatter.format(maxPrice) + " VNĐ!");
            return;
        }

        autoBidRequestInFlight = true;
        ClientSocket.getInstance().sendMessage(
                "AUTOBID:" + currentItemId + ":" + formatNumberForProtocol(maxPrice) + ":" + formatNumberForProtocol(stepPrice) + ":" + username
        );
    }

    @FXML
    public void handleActivateAutoBid(ActionEvent event) {
        handleToggleAutoBid(event);
    }

    @FXML
    public void handleCancelAutoBid(ActionEvent event) {
        if (getCurrentUser() == null || isAdmin() || isOwnProduct() || currentItemId == null || autoBidRequestInFlight) {
            return;
        }
        autoBidRequestInFlight = true;
        ClientSocket.getInstance().sendMessage("CANCEL_AUTOBID:" + currentItemId + ":" + getLoggedInUsername());
    }

    // ================= HÀM TIỆN ÍCH =================

    private void disposeAuctionResources() {
        stopCountdownTimer();
        autoBidRequestInFlight = false;
        if (socketListener != null) {
            ClientSocket.getInstance().removeMessageListener(socketListener);
            socketListener = null;
        }
        if (currentItemId != null && !currentItemId.isBlank()) {
            try {
                ClientSocket.getInstance().sendMessage("LEAVE:" + currentItemId);
            } catch (Exception ignored) {
            }
        }
    }

    private LocalDateTime parseDateTimeSafe(String text) {
        if (text == null || text.isBlank()) return null;
        String trimmed = text.trim();
        try {
            return LocalDateTime.parse(trimmed);
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(trimmed.replace(" ", "T"));
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        } catch (Exception ignored) {
        }
        return null;
    }

    private long calculateEndTimeMillis(String endTimeText) {
        LocalDateTime end = parseDateTimeSafe(endTimeText);
        if (end == null) return 0L;
        return end.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private String formatBidTimeForChart(String bidTime) {
        if (bidTime == null || bidTime.isBlank()) return "";
        String trimmed = bidTime.trim();
        int spaceIdx = trimmed.indexOf(' ');
        if (spaceIdx > 0 && spaceIdx + 1 < trimmed.length()) {
            return trimmed.substring(spaceIdx + 1);
        }
        int tIdx = trimmed.indexOf('T');
        if (tIdx > 0 && tIdx + 1 < trimmed.length()) {
            return trimmed.substring(tIdx + 1);
        }
        return trimmed;
    }

    private String formatNumberForProtocol(double value) {
        return BigDecimal.valueOf(Math.round(value)).toPlainString();
    }

    private double parseAmount(String text) {
        if (text == null || text.isBlank()) return 0;
        String cleaned = text.trim().replaceAll("(?i)vnđ|vnd|\\s+", "");
        if (cleaned.isEmpty() || cleaned.startsWith("-")) return 0;
        try {
            if (cleaned.matches("^\\d+\\.\\d{1,2}$")) {
                return Double.parseDouble(cleaned);
            }
            String digitsOnly = cleaned.replace(",", "").replace(".", "");
            return Double.parseDouble(digitsOnly);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(type);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);

            Pane activePane = (paneBiddingRoom != null && paneBiddingRoom.isVisible()) ? paneBiddingRoom : paneProductDetail;
            if (activePane != null && activePane.getScene() != null) {
                Window owner = activePane.getScene().getWindow();
                alert.initOwner(owner);
                alert.initModality(Modality.WINDOW_MODAL);
            }
            alert.showAndWait();
        });
    }

    private record WalletPayload(long availableBalance, long unavailableBalance) {}
}