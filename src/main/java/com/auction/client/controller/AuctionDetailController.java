package com.auction.client.controller;

import com.auction.client.controller.temp.Product;
import com.auction.client.controller.temp.Product.BidEntry;
import com.auction.client.controller.temp.ProductManager;
import com.auction.client.controller.temp.UserManager;
import com.auction.client.controller.temp.UserSession;
import com.auction.client.controller.temp.WalletManager;
import com.auction.client.view.PriceLineChart;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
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

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
    @FXML private TableView<BidEntry> tableLichSuDatGia;
    @FXML private TableColumn<BidEntry, String> colTime;
    @FXML private TableColumn<BidEntry, String> colUser;
    @FXML private TableColumn<BidEntry, String> colAmount;
    @FXML private TextArea txtThongBao;

    private Product currentProduct;
    private Timeline countdownTimer;
    private PriceLineChart priceLineChart;
    private String defaultPlaceBidText = "Đặt giá";

    private boolean autoBidEnabled = false;
    private double autoMaxPrice = 0;
    private double autoStepPrice = 0;

    // Lưu các phiên đã trừ tiền thắng để không trừ trùng
    private static final Set<String> settledAuctions = new HashSet<>();

    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final DateTimeFormatter logTimeFmt = DateTimeFormatter.ofPattern("HH:mm:ss");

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

    private boolean isOwnProduct(Product product) {
        if (product == null) return false;
        String currentUser = getLoggedInUsername();
        return currentUser != null && currentUser.equalsIgnoreCase(product.getOwnerUsername());
    }

    private void setupBidHistoryTable() {
        if (tableLichSuDatGia == null) return;
        colTime.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getTime()));
        colUser.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getUsername()));
        colAmount.setCellValueFactory(cell -> new SimpleStringProperty(formatter.format(cell.getValue().getAmount()) + " VNĐ"));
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

    public void setProduct(Product product) {
        this.currentProduct = product;
        if (product == null) return;

        boolean readOnlyMode = isSeller() || isOwnProduct(product);
        setBiddingControlsDisabled(readOnlyMode);
        if (btnPlaceBid != null) {
            btnPlaceBid.setText(readOnlyMode ? "Chỉ chế độ xem" : defaultPlaceBidText);
        }

        updatePriceLabels();

        if (lblProductName != null) lblProductName.setText(product.getName());
        if (lblRoomProductName != null) lblRoomProductName.setText(product.getName());

        if (imgProduct != null) {
            String imagePath = product.getImagePath();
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
            txtDescription.setText(product.getDescription() != null ? product.getDescription() : "");
            txtDescription.setEditable(false);
        }

        if (lblStartingPrice != null) lblStartingPrice.setText(formatter.format(product.getStartingPrice()) + " VNĐ");
        if (lblStepPrice != null) lblStepPrice.setText(formatter.format(product.getStepPrice()) + " VNĐ");
        if (lblStatus != null) lblStatus.setText(product.getStatus());
        if (lblCategory != null) lblCategory.setText(product.getCategory() != null ? product.getCategory() : "Khác");
        if (lblOrigin != null) lblOrigin.setText("Việt Nam");
        if (lblSeller != null) {
            String seller = product.getOwnerUsername();
            lblSeller.setText((seller != null && !seller.isEmpty()) ? seller : "Hệ thống");
        }

        double minNextBid = product.getCurrentPrice() + product.getStepPrice();
        if (txtGiaThuCong != null) {
            if (readOnlyMode) {
                txtGiaThuCong.setPromptText("Seller chỉ xem diễn biến, không thể đặt giá");
            } else {
                txtGiaThuCong.setPromptText("Tối thiểu: " + formatter.format(minNextBid) + " VNĐ");
            }
        }

        refreshBidHistoryAndChart();

        if (txtThongBao != null) {
            txtThongBao.clear();
            appendLog("Đã kết nối vào phòng đấu giá sản phẩm: " + product.getName());
            if (readOnlyMode) {
                appendLog("Chế độ chỉ xem: Tài khoản Seller / Chủ sản phẩm không thể tham gia đặt giá.");
            }
        }

        startCountdownTimer();
    }

    private void updatePriceLabels() {
        if (currentProduct == null) return;
        String priceText = "Current Bid: " + formatter.format(currentProduct.getCurrentPrice()) + " VNĐ";
        if (lblCurrentBid != null) lblCurrentBid.setText(priceText);
        if (lblRoomCurrentBid != null) lblRoomCurrentBid.setText(priceText);
        if (lblStatus != null) lblStatus.setText(currentProduct.getStatus());
    }

    private void refreshBidHistoryAndChart() {
        if (currentProduct == null) return;
        List<BidEntry> history = currentProduct.getBidHistory();

        if (tableLichSuDatGia != null) {
            tableLichSuDatGia.setItems(FXCollections.observableArrayList(history));
            tableLichSuDatGia.refresh();
        }

        if (priceLineChart != null) {
            priceLineChart.clearData();
            priceLineChart.addPricePoint("Khởi điểm", currentProduct.getStartingPrice());
            for (int i = history.size() - 1; i >= 0; i--) {
                BidEntry entry = history.get(i);
                priceLineChart.addPricePoint(entry.getTime(), entry.getAmount());
            }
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
        if (currentProduct == null) return;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime end = currentProduct.getEndDateTime();

        if (end == null || now.isAfter(end)) {
            if (lblRemainingTime != null) lblRemainingTime.setText("Hết giờ");
            if (lblRoomTimer != null) lblRoomTimer.setText("00:00:00");
            if (lblStatus != null) lblStatus.setText("Đã kết thúc");
            setBiddingControlsDisabled(true);
            stopCountdownTimer();
            settleAuctionWinnerIfNeeded();
            return;
        }

        Duration d = Duration.between(now, end);
        String formatted = String.format("%02d:%02d:%02d", d.toHours(), d.toMinutesPart(), d.toSecondsPart());
        if (lblRemainingTime != null) lblRemainingTime.setText(formatted);
        if (lblRoomTimer != null) lblRoomTimer.setText(formatted);
    }

    private void settleAuctionWinnerIfNeeded() {
        if (currentProduct == null) return;
        String highestBidder = currentProduct.getHighestBidder();
        if (highestBidder == null || highestBidder.isEmpty()) return;

        String auctionKey = currentProduct.getName() + "|" + currentProduct.getEndDateTime() + "|" + highestBidder;
        if (settledAuctions.contains(auctionKey)) return;

        double winningAmount = currentProduct.getCurrentPrice();
        if (winningAmount > 0) {
            boolean charged = WalletManager.getInstance().withdraw(highestBidder, winningAmount);
            settledAuctions.add(auctionKey);
            if (charged) {
                String seller = currentProduct.getOwnerUsername();
                if (seller != null && !seller.isEmpty()) {
                    WalletManager.getInstance().deposit(seller, winningAmount);
                }
                appendLog("Phiên kết thúc! Người thắng " + highestBidder + " đã thanh toán " + formatter.format(winningAmount) + " VNĐ.");
            } else {
                appendLog("Phiên kết thúc! Người thắng " + highestBidder + " cần thanh toán " + formatter.format(winningAmount) + " VNĐ (số dư ví không đủ).");
            }
        }
    }

    // ================= ĐẶT GIÁ THỦ CÔNG =================

    @FXML
    private void handlePlaceBid(ActionEvent event) {
        if (currentProduct == null) return;

        if (isSeller()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Tài khoản Seller chỉ được bán hàng, không thể tham gia đặt giá!");
            return;
        }

        if ("Đã kết thúc".equals(currentProduct.getStatus())) {
            showAlert(Alert.AlertType.WARNING, "Hết giờ", "Phiên đấu giá này đã kết thúc!");
            return;
        }

        String bidder = getLoggedInUsername();
        if (bidder.equalsIgnoreCase(currentProduct.getOwnerUsername())) {
            showAlert(Alert.AlertType.WARNING, "Không hợp lệ", "Bạn không thể tự đặt giá cho sản phẩm của chính mình!");
            return;
        }

        double bidAmount = parseAmount(txtGiaThuCong != null ? txtGiaThuCong.getText() : "");
        double minRequired = currentProduct.getCurrentPrice() + currentProduct.getStepPrice();

        if (bidAmount < minRequired) {
            showAlert(Alert.AlertType.WARNING, "Giá đặt quá thấp",
                    "Giá đặt phải lớn hơn hoặc bằng giá hiện tại + bước giá (" + formatter.format(minRequired) + " VNĐ)!");
            return;
        }

        double balance = WalletManager.getInstance().getBalance(bidder);
        if (balance < bidAmount) {
            showAlert(Alert.AlertType.ERROR, "Số dư không đủ",
                    "Số dư ví hiện tại của bạn (" + formatter.format(balance) + " VNĐ) không đủ để đặt mức giá này. Vui lòng nạp thêm tiền!");
            return;
        }

        executeBid(bidder, bidAmount);
        if (txtGiaThuCong != null) {
            txtGiaThuCong.clear();
            txtGiaThuCong.setPromptText("Tối thiểu: " + formatter.format(currentProduct.getCurrentPrice() + currentProduct.getStepPrice()) + " VNĐ");
        }
    }

    private void executeBid(String bidder, double amount) {
        currentProduct.recordBid(bidder, amount);
        ProductManager.getInstance().saveProductsToFile();

        updatePriceLabels();

        if (tableLichSuDatGia != null) {
            tableLichSuDatGia.setItems(FXCollections.observableArrayList(currentProduct.getBidHistory()));
            tableLichSuDatGia.refresh();
        }
        if (priceLineChart != null) {
            priceLineChart.addPricePoint(amount);
        }

        appendLog(bidder + " đã đặt giá mới: " + formatter.format(amount) + " VNĐ");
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
            appendLog("Đã tắt chế độ tự động đấu giá.");
        } else {
            handleActivateAutoBid(event);
        }
    }

    @FXML
    private void handleActivateAutoBid(ActionEvent event) {
        if (currentProduct == null) return;

        if (isSeller()) {
            showAlert(Alert.AlertType.WARNING, "Không có quyền", "Tài khoản Seller chỉ được bán hàng, không thể tham gia đặt giá!");
            return;
        }

        if ("Đã kết thúc".equals(currentProduct.getStatus())) {
            showAlert(Alert.AlertType.WARNING, "Hết giờ", "Phiên đấu giá đã kết thúc!");
            return;
        }

        String bidder = getLoggedInUsername();
        if (bidder.equalsIgnoreCase(currentProduct.getOwnerUsername())) {
            showAlert(Alert.AlertType.WARNING, "Không hợp lệ", "Bạn không thể tự đấu giá sản phẩm của mình!");
            return;
        }

        double maxPrice = parseAmount(txtAutoMaxPrice != null ? txtAutoMaxPrice.getText() : "");
        double step = parseAmount(txtAutoStepPrice != null ? txtAutoStepPrice.getText() : "");
        if (step <= 0) step = currentProduct.getStepPrice();

        double minRequired = currentProduct.getCurrentPrice() + step;
        if (step < currentProduct.getStepPrice()) {
            showAlert(Alert.AlertType.WARNING, "Bước giá nhỏ",
                    "Bước giá tự động không được nhỏ hơn bước giá tối thiểu (" + formatter.format(currentProduct.getStepPrice()) + " VNĐ)!");
            return;
        }
        if (maxPrice < minRequired) {
            showAlert(Alert.AlertType.WARNING, "Giá tối đa không đủ",
                    "Giá tối đa phải từ " + formatter.format(minRequired) + " VNĐ trở lên!");
            return;
        }

        double balance = WalletManager.getInstance().getBalance(bidder);
        if (balance < maxPrice) {
            showAlert(Alert.AlertType.ERROR, "Số dư không đủ",
                    "Ví của bạn cần có tối thiểu " + formatter.format(maxPrice) + " VNĐ để kích hoạt mức trần này!");
            return;
        }

        this.autoBidEnabled = true;
        this.autoMaxPrice = maxPrice;
        this.autoStepPrice = step;
        updateAutoBidStatusUI(true);
        appendLog("Kích hoạt Auto-Bid: Trần " + formatter.format(maxPrice) + " VNĐ, bước nhảy " + formatter.format(step) + " VNĐ.");

        if (!bidder.equalsIgnoreCase(currentProduct.getHighestBidder())) {
            double nextBid = currentProduct.getCurrentPrice() + autoStepPrice;
            if (nextBid <= autoMaxPrice) {
                executeBid(bidder, nextBid);
            }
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
        stopCountdownTimer();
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
        if (currentProduct == null) {
            showAlert(Alert.AlertType.WARNING, "Cảnh báo", "Không tìm thấy thông tin sản phẩm!");
            return;
        }
        showBiddingRoomPane();
    }

    @FXML
    public void handleLeaveRoom(ActionEvent event) {
        showProductDetailPane();
    }

    private String getLoggedInUsername() {
        if (UserSession.getUsername() != null && !UserSession.getUsername().isEmpty()) {
            return UserSession.getUsername();
        }
        String current = UserManager.getCurrentUser();
        return (current != null && !current.isEmpty()) ? current : "Guest";
    }

    private void appendLog(String msg) {
        if (txtThongBao != null) {
            String line = "[" + LocalTime.now().format(logTimeFmt) + "] " + msg + "\n";
            txtThongBao.appendText(line);
        }
    }

    private double parseAmount(String text) {
        if (text == null || text.isEmpty()) return 0;
        try {
            return Double.parseDouble(text.replaceAll(",", "").replaceAll("\\.", "").trim());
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