package com.auction.client.controller;

import com.auction.client.controller.temp.UserSession;
import com.auction.client.view.PriceLineChart;
import com.auction.common.dto.AuctionSummary;
import com.auction.common.dto.BidHistoryPoint;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.auction.server.network.ClientSocket;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.lang.reflect.Type;
import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class AuctionDetailController {

    // 2 Khung chuyển đổi qua lại giữa Chi tiết sản phẩm & Phòng đấu giá
    @FXML private Pane paneProductDetail;
    @FXML private Pane paneBiddingRoom;

    // --- THÀNH PHẦN CHI TIẾT SẢN PHẨM ---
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

    // --- THÀNH PHẦN PHÒNG ĐẤU GIÁ ---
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
    private LocalDateTime endDateTime;
    private String sellerUsername = "Hệ thống";
    private boolean auctionEnded = false;

    private Timeline countdownTimer;
    private PriceLineChart priceLineChart;
    private String defaultPlaceBidText = "Đặt giá";

    private boolean autoBidEnabled = false;
    private double autoMaxPrice = 0;
    private double autoStepPrice = 0;

    private final ObservableList<BidHistoryPoint> bidHistoryList = FXCollections.observableArrayList();
    private Consumer<String> socketListener;

    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final DateTimeFormatter logTimeFmt = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final Gson gson = new Gson();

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
    }

    private boolean isSeller() {
        String role = UserSession.getRole();
        return role != null && "Seller".equalsIgnoreCase(role.trim());
    }

    private boolean isOwnProduct() {
        String currentUser = getLoggedInUsername();
        return currentUser != null && sellerUsername != null && currentUser.equalsIgnoreCase(sellerUsername);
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

    public void setAuction(AuctionSummary auction) {
        cleanupSocketAndTimer();

        this.autoBidEnabled = false;
        this.autoMaxPrice = 0;
        this.autoStepPrice = 0;
        updateAutoBidStatusUI(false);

        this.currentAuction = auction;
        if (auction == null) return;

        this.endDateTime = parseDateTime(auction.getEndTime());
        String st = auction.getStatus() != null ? auction.getStatus() : "";
        this.auctionEnded = "FINISHED".equalsIgnoreCase(st)
                || "CLOSED".equalsIgnoreCase(st)
                || "Đã kết thúc".equalsIgnoreCase(st)
                || (endDateTime != null && LocalDateTime.now().isAfter(endDateTime));

        boolean readOnlyMode = isSeller() || isOwnProduct() || auctionEnded;
        setBiddingControlsDisabled(readOnlyMode);
        if (btnPlaceBid != null) {
            btnPlaceBid.setText((isSeller() || isOwnProduct()) ? "Chỉ chế độ xem" : defaultPlaceBidText);
        }

        updatePriceLabels();

        if (lblProductName != null) lblProductName.setText(auction.getItemName());
        if (lblRoomProductName != null) lblRoomProductName.setText(auction.getItemName());

        if (imgProduct != null) {
            String imagePath = auction.getImageUrl();
            if (imagePath != null && !imagePath.isEmpty()) {
                try {
                    imgProduct.setImage(new Image(imagePath));
                } catch (Exception e) {
                    imgProduct.setImage(null);
                }
            } else {
                imgProduct.setImage(null);
            }
        }

        if (txtDescription != null) {
            txtDescription.setText(auction.getDescription() != null ? auction.getDescription() : "");
            txtDescription.setEditable(false);
        }

        if (lblStartingPrice != null) lblStartingPrice.setText(formatter.format(auction.getStartingPrice()) + " VNĐ");
        if (lblStepPrice != null) lblStepPrice.setText(formatter.format(auction.getStepPrice()) + " VNĐ");
        if (lblCategory != null) lblCategory.setText(auction.getCategory() != null ? auction.getCategory() : "Khác");
        if (lblOrigin != null) lblOrigin.setText("Việt Nam");
        if (lblSeller != null) lblSeller.setText(sellerUsername);

        updateMinBidPrompt();

        if (txtThongBao != null) {
            txtThongBao.clear();
            appendLog("Đã kết nối vào phòng đấu giá sản phẩm: " + auction.getItemName());
            if (isSeller() || isOwnProduct()) {
                appendLog("Chế độ chỉ xem: Tài khoản Seller / Chủ sản phẩm không thể tham gia đặt giá.");
            }
        }

        registerSocketListener();
        joinAuctionRoomOnServer();
        loadBidHistoryAndDetailsFromServer();
        startCountdownTimer();
    }

    // ================= GIAO TIẾP SERVER (API & REALTIME SOCKET) =================

    private void joinAuctionRoomOnServer() {
        if (currentAuction == null) return;
        String itemId = currentAuction.getItemId();
        int userId = UserSession.getUserId();
        ClientSocket.getInstance().sendMessage("JOIN:" + itemId + ":" + userId);
    }

    private void registerSocketListener() {
        socketListener = this::handleRealtimeMessage;
        ClientSocket.getInstance().addMessageListener(socketListener);
    }

    private void handleRealtimeMessage(String message) {
        if (message == null || currentAuction == null) return;
        String currentItemId = String.valueOf(currentAuction.getItemId());
        String[] parts = message.split(":");

        if (parts.length >= 4 && "UPDATE_PRICE".equals(parts[0])) {
            String msgItemId = parts[1];
            if (!currentItemId.equals(msgItemId)) return;

            try {
                double newPrice = Double.parseDouble(parts[2]);
                String leaderUsername = parts[3];

                currentAuction.setCurrentHighestBid(newPrice);
                currentAuction.setLeadingBidderUsername(leaderUsername);
                updatePriceLabels();
                updateMinBidPrompt();

                String timeNow = LocalTime.now().format(logTimeFmt);
                if (!"NONE".equalsIgnoreCase(leaderUsername) && newPrice > currentAuction.getStartingPrice()) {
                    bidHistoryList.add(0, new BidHistoryPoint(newPrice, timeNow, leaderUsername));
                    if (tableLichSuDatGia != null) tableLichSuDatGia.refresh();
                    if (priceLineChart != null) priceLineChart.addPricePoint(timeNow, newPrice);
                    appendLog(leaderUsername + " đã đặt giá mới: " + formatter.format(newPrice) + " VNĐ");
                }

                String currentUser = getLoggedInUsername();
                if (autoBidEnabled && !currentUser.equalsIgnoreCase(leaderUsername) && newPrice >= autoMaxPrice) {
                    autoBidEnabled = false;
                    updateAutoBidStatusUI(false);
                    appendLog("Auto-Bid đã tự động tắt vì giá hiện tại đã chạm/vượt mức trần (" + formatter.format(autoMaxPrice) + " VNĐ).");
                }

                refreshUserBalanceAsync();
            } catch (NumberFormatException ignored) {
            }
        } else if (message.startsWith("AUTOBID_STOPPED:") || message.startsWith("AUTOBID_CANCELLED:")) {
            String[] p = message.split(":", 3);
            if (p.length >= 2 && currentItemId.equals(p[1])) {
                autoBidEnabled = false;
                updateAutoBidStatusUI(false);
                String reason = p.length == 3 ? p[2] : "Hệ thống đã dừng chế độ tự động đấu giá.";
                appendLog("Auto-Bid: " + reason);
            }
        } else if (parts.length >= 3 && "TIME_EXTENDED".equals(parts[0])) {
            String msgItemId = parts[1];
            if (!currentItemId.equals(msgItemId)) return;

            try {
                long secondsRemaining = Long.parseLong(parts[2]);
                this.endDateTime = LocalDateTime.now().plusSeconds(secondsRemaining);
                updateTimerLabels();
                appendLog("⚡ Anti-Sniping: Thời gian đấu giá được tự động gia hạn! Còn lại " + secondsRemaining + " giây.");
            } catch (NumberFormatException ignored) {
            }
        } else if (parts.length >= 4 && "AUCTION_ENDED".equals(parts[0])) {
            String msgItemId = parts[1];
            if (!currentItemId.equals(msgItemId)) return;

            try {
                double finalPrice = Double.parseDouble(parts[2]);
                String winner = parts[3];

                this.auctionEnded = true;
                this.autoBidEnabled = false;
                updateAutoBidStatusUI(false);
                currentAuction.setCurrentHighestBid(finalPrice);
                currentAuction.setLeadingBidderUsername(winner);

                setBiddingControlsDisabled(true);
                stopCountdownTimer();

                if (lblRemainingTime != null) lblRemainingTime.setText("Hết giờ");
                if (lblRoomTimer != null) lblRoomTimer.setText("00:00:00");
                if (lblStatus != null) lblStatus.setText("Đã kết thúc");
                updatePriceLabels();

                if ("NONE".equalsIgnoreCase(winner) || winner.isEmpty()) {
                    appendLog("Phiên đấu giá đã kết thúc! Không có người đặt giá.");
                } else {
                    appendLog("Phiên đấu giá đã kết thúc! Người chiến thắng: " + winner + " với mức giá " + formatter.format(finalPrice) + " VNĐ.");
                }

                refreshUserBalanceAsync();
            } catch (NumberFormatException ignored) {
            }
        } else if (message.startsWith("ERROR:") || message.startsWith("BID_ERROR:")) {
            String errText = message.substring(message.indexOf(':') + 1);
            appendLog("⚠ Server: " + errText);
        }
    }

    private void loadBidHistoryAndDetailsFromServer() {
        if (currentAuction == null) return;
        String auctionId = currentAuction.getAuctionId();
        String itemId = currentAuction.getItemId();
        double startingPrice = currentAuction.getStartingPrice();

        new Thread(() -> {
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

            try {
                JsonObject detailPayload = new JsonObject();
                detailPayload.addProperty("auctionId", auctionId);
                detailPayload.addProperty("itemId", itemId);

                ApiRequest detailReq = new ApiRequest("GET_AUCTION_DETAIL", gson.toJson(detailPayload));
                ApiResponse detailRes = ApiClient.getInstance().request(detailReq);
                if (detailRes != null && detailRes.isSuccess() && detailRes.getData() != null) {
                    JsonObject obj = gson.fromJson(detailRes.getData(), JsonObject.class);
                    if (obj != null && obj.has("sellerUsername") && !obj.get("sellerUsername").isJsonNull()) {
                        sellerUsername = obj.get("sellerUsername").getAsString();
                    }
                }
            } catch (Exception ignored) {
            }

            Platform.runLater(() -> {
                if (lblSeller != null) lblSeller.setText(sellerUsername);
                if (isOwnProduct()) {
                    setBiddingControlsDisabled(true);
                    if (btnPlaceBid != null) btnPlaceBid.setText("Chỉ chế độ xem");
                }

                bidHistoryList.setAll(history);
                if (tableLichSuDatGia != null) tableLichSuDatGia.refresh();

                if (priceLineChart != null) {
                    priceLineChart.clearData();
                    priceLineChart.addPricePoint("Khởi điểm", startingPrice);
                    for (int i = history.size() - 1; i >= 0; i--) {
                        BidHistoryPoint pt = history.get(i);
                        priceLineChart.addPricePoint(pt.getBidTime(), pt.getAmount());
                    }
                }
            });
        }).start();
    }

    private void refreshUserBalanceAsync() {
        new Thread(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("userId", UserSession.getUserId());
                payload.addProperty("username", getLoggedInUsername());

                ApiRequest req = new ApiRequest("GET_USER_PROFILE", gson.toJson(payload));
                ApiResponse res = ApiClient.getInstance().request(req);
                if (res != null && res.isSuccess() && res.getData() != null) {
                    JsonObject obj = gson.fromJson(res.getData(), JsonObject.class);
                    if (obj != null && obj.has("balance") && !obj.get("balance").isJsonNull()) {
                        UserSession.setBalance(obj.get("balance").getAsDouble());
                    }
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    // ================= CẬP NHẬT GIAO DIỆN & ĐẾM NGƯỢC =================

    private void updatePriceLabels() {
        if (currentAuction == null) return;
        String priceText = "Current Bid: " + formatter.format(currentAuction.getCurrentHighestBid()) + " VNĐ";
        if (lblCurrentBid != null) lblCurrentBid.setText(priceText);
        if (lblRoomCurrentBid != null) lblRoomCurrentBid.setText(priceText);
        if (lblStatus != null) {
            lblStatus.setText(auctionEnded ? "Đã kết thúc" : "Đang diễn ra");
        }
    }

    private void updateMinBidPrompt() {
        if (currentAuction == null || txtGiaThuCong == null) return;
        boolean readOnlyMode = isSeller() || isOwnProduct() || auctionEnded;
        if (readOnlyMode) {
            txtGiaThuCong.setPromptText("Seller chỉ xem diễn biến, không thể đặt giá");
        } else {
            double minNextBid = currentAuction.getCurrentHighestBid() + currentAuction.getStepPrice();
            txtGiaThuCong.setPromptText("Tối thiểu: " + formatter.format(minNextBid) + " VNĐ");
        }
    }

    private void startCountdownTimer() {
        stopCountdownTimer();
        updateTimerLabels();

        countdownTimer = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1), e -> updateTimerLabels()));
        countdownTimer.setCycleCount(Timeline.INDEFINITE);
        countdownTimer.play();
    }

    private void stopCountdownTimer() {
        if (countdownTimer != null) {
            countdownTimer.stop();
            countdownTimer = null;
        }
    }

    private void setBiddingControlsDisabled(boolean disabled) {
        if (btnPlaceBid != null) btnPlaceBid.setDisable(disabled);
        if (btnActivateAutoBid != null) btnActivateAutoBid.setDisable(disabled);
        if (btnAutoBidStatus != null) btnAutoBidStatus.setDisable(disabled);
        if (txtGiaThuCong != null) txtGiaThuCong.setDisable(disabled);
        if (txtAutoMaxPrice != null) txtAutoMaxPrice.setDisable(disabled);
        if (txtAutoStepPrice != null) txtAutoStepPrice.setDisable(disabled);
    }

    private void updateTimerLabels() {
        if (currentAuction == null) return;
        LocalDateTime now = LocalDateTime.now();

        if (auctionEnded || endDateTime == null || now.isAfter(endDateTime)) {
            auctionEnded = true;
            if (lblRemainingTime != null) lblRemainingTime.setText("Hết giờ");
            if (lblRoomTimer != null) lblRoomTimer.setText("00:00:00");
            if (lblStatus != null) lblStatus.setText("Đã kết thúc");
            setBiddingControlsDisabled(true);
            stopCountdownTimer();
            return;
        }

        Duration d = Duration.between(now, endDateTime);
        String formatted = String.format("%02d:%02d:%02d", d.toHours(), d.toMinutesPart(), d.toSecondsPart());
        if (lblRemainingTime != null) lblRemainingTime.setText(formatted);
        if (lblRoomTimer != null) lblRoomTimer.setText(formatted);
    }

    // ================= ĐẶT GIÁ THỦ CÔNG =================

    @FXML
    private void handlePlaceBid(ActionEvent event) {
        if (currentAuction == null) return;

        if (isSeller()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Tài khoản Seller chỉ được bán hàng, không thể tham gia đặt giá!");
            return;
        }

        if (auctionEnded) {
            showAlert(Alert.AlertType.WARNING, "Hết giờ", "Phiên đấu giá này đã kết thúc!");
            return;
        }

        String bidder = getLoggedInUsername();
        if (bidder.equalsIgnoreCase(sellerUsername)) {
            showAlert(Alert.AlertType.WARNING, "Không hợp lệ", "Bạn không thể tự đặt giá cho sản phẩm của chính mình!");
            return;
        }

        double bidAmount = parseAmount(txtGiaThuCong != null ? txtGiaThuCong.getText() : "");
        double minRequired = currentAuction.getCurrentHighestBid() + currentAuction.getStepPrice();

        if (bidAmount < minRequired) {
            showAlert(Alert.AlertType.WARNING, "Giá đặt quá thấp",
                    "Giá đặt phải lớn hơn hoặc bằng giá hiện tại + bước giá (" + formatter.format(minRequired) + " VNĐ)!");
            return;
        }

        double balance = UserSession.getBalance();
        if (balance < bidAmount) {
            showAlert(Alert.AlertType.ERROR, "Số dư không đủ",
                    "Số dư ví hiện tại của bạn (" + formatter.format(balance) + " VNĐ) không đủ để đặt mức giá này. Vui lòng nạp thêm tiền!");
            return;
        }

        String amountStr = (bidAmount == (long) bidAmount)
                ? String.valueOf((long) bidAmount)
                : String.valueOf(bidAmount);

        boolean sent = ClientSocket.getInstance().sendMessage(
                "BID:" + currentAuction.getItemId() + ":" + amountStr + ":" + UserSession.getUserId() + ":" + bidder
        );

        if (sent) {
            if (txtGiaThuCong != null) txtGiaThuCong.clear();
            appendLog("Đang gửi lệnh đặt giá " + formatter.format(bidAmount) + " VNĐ lên Server...");
        } else {
            showAlert(Alert.AlertType.ERROR, "Mất kết nối", "Không thể gửi lệnh đặt giá tới Server!");
        }
    }

    // ================= TỰ ĐỘNG ĐẤU GIÁ =================

    @FXML
    private void handleToggleAutoBid(ActionEvent event) {
        if (isSeller()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Tài khoản Seller không thể sử dụng tính năng đặt giá tự động!");
            return;
        }

        if (autoBidEnabled) {
            autoBidEnabled = false;
            updateAutoBidStatusUI(false);
            if (currentAuction != null) {
                ClientSocket.getInstance().sendMessage(
                        "CANCEL_AUTOBID:" + currentAuction.getItemId() + ":" + UserSession.getUserId()
                );
            }
            appendLog("Đã tắt chế độ tự động đấu giá.");
        } else {
            handleActivateAutoBid(event);
        }
    }

    @FXML
    private void handleActivateAutoBid(ActionEvent event) {
        if (currentAuction == null) return;

        if (isSeller()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Tài khoản Seller chỉ được bán hàng, không thể tham gia đặt giá!");
            return;
        }

        if (auctionEnded) {
            showAlert(Alert.AlertType.WARNING, "Hết giờ", "Phiên đấu giá đã kết thúc!");
            return;
        }

        String bidder = getLoggedInUsername();
        if (bidder.equalsIgnoreCase(sellerUsername)) {
            showAlert(Alert.AlertType.WARNING, "Không hợp lệ", "Bạn không thể tự đấu giá sản phẩm của mình!");
            return;
        }

        double maxPrice = parseAmount(txtAutoMaxPrice != null ? txtAutoMaxPrice.getText() : "");
        double step = parseAmount(txtAutoStepPrice != null ? txtAutoStepPrice.getText() : "");
        if (step <= 0) step = currentAuction.getStepPrice();

        double minRequired = currentAuction.getCurrentHighestBid() + step;
        if (step < currentAuction.getStepPrice()) {
            showAlert(Alert.AlertType.WARNING, "Bước giá nhỏ",
                    "Bước giá tự động không được nhỏ hơn bước giá tối thiểu (" + formatter.format(currentAuction.getStepPrice()) + " VNĐ)!");
            return;
        }
        if (maxPrice < minRequired) {
            showAlert(Alert.AlertType.WARNING, "Giá tối đa không đủ",
                    "Giá tối đa phải từ " + formatter.format(minRequired) + " VNĐ trở lên!");
            return;
        }

        double balance = UserSession.getBalance();
        if (balance < maxPrice) {
            showAlert(Alert.AlertType.ERROR, "Số dư không đủ",
                    "Ví của bạn cần có tối thiểu " + formatter.format(maxPrice) + " VNĐ để kích hoạt mức trần này!");
            return;
        }

        String maxStr = (maxPrice == (long) maxPrice) ? String.valueOf((long) maxPrice) : String.valueOf(maxPrice);
        String stepStr = (step == (long) step) ? String.valueOf((long) step) : String.valueOf(step);

        boolean sent = ClientSocket.getInstance().sendMessage(
                "AUTOBID:" + currentAuction.getItemId() + ":" + maxStr + ":" + stepStr + ":" + UserSession.getUserId() + ":" + bidder
        );

        if (sent) {
            this.autoBidEnabled = true;
            this.autoMaxPrice = maxPrice;
            this.autoStepPrice = step;
            updateAutoBidStatusUI(true);
            appendLog("Đã gửi yêu cầu kích hoạt Auto-Bid: Trần " + formatter.format(maxPrice) + " VNĐ, bước nhảy " + formatter.format(step) + " VNĐ.");
        } else {
            showAlert(Alert.AlertType.ERROR, "Mất kết nối", "Không thể gửi yêu cầu Auto-Bid tới Server!");
        }
    }

    private void updateAutoBidStatusUI(boolean active) {
        if (btnAutoBidStatus == null) return;
        if (active) {
            btnAutoBidStatus.setText("● ĐANG BẬT");
            btnAutoBidStatus.setStyle("-fx-background-color: #16a34a; -fx-text-fill: white; -fx-background-radius: 10; -fx-cursor: hand;");
        } else {
            btnAutoBidStatus.setText("● TẮT");
            btnAutoBidStatus.setStyle("-fx-background-color: #334155; -fx-text-fill: white; -fx-background-radius: 10; -fx-cursor: hand;");
        }
    }

    // ================= ĐIỀU HƯỚNG =================

    @FXML
    private void handleBack(ActionEvent event) {
        cleanupSocketAndTimer();
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/view/main.fxml"));
            Parent root = loader.load();
            Scene scene = ((Node) event.getSource()).getScene();
            scene.setRoot(root);
            ((Stage) scene.getWindow()).setTitle("AuctionUET - Khách Hàng");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể quay lại màn hình chính!");
        }
    }

    @FXML
    private void handleJoinBiddingRoom(ActionEvent event) {
        if (currentAuction == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Không tìm thấy thông tin sản phẩm!");
            return;
        }
        showBiddingRoomPane();
    }

    @FXML
    public void handleLeaveRoom(ActionEvent event) {
        showProductDetailPane();
    }

    private void cleanupSocketAndTimer() {
        stopCountdownTimer();
        if (currentAuction != null) {
            ClientSocket.getInstance().sendMessage("LEAVE:" + currentAuction.getItemId());
        }
        if (socketListener != null) {
            ClientSocket.getInstance().removeMessageListener(socketListener);
            socketListener = null;
        }
    }

    private String getLoggedInUsername() {
        if (UserSession.getUsername() != null && !UserSession.getUsername().isEmpty()) {
            return UserSession.getUsername();
        }
        return "Guest";
    }

    private LocalDateTime parseDateTime(String text) {
        if (text == null || text.isEmpty()) return null;
        try {
            return LocalDateTime.parse(text.trim().replace(" ", "T"));
        } catch (Exception e) {
            return null;
        }
    }

    private void appendLog(String msg) {
        if (txtThongBao != null) {
            String line = "[" + LocalTime.now().format(logTimeFmt) + "] " + msg + "\n";
            txtThongBao.appendText(line);
        }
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

    private void showAlert(Alert.AlertType alertType, String title, String content) {
        Alert alert = new Alert(alertType);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}