package com.auction.common.moder.auctions;

import java.time.LocalDateTime;
import java .util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.auction.common.moder.users.Bidder;
import com.auction.common.moder.items.Item;


public class Auction {
    private final Item item;//món hàng của phiên
    private final LocalDateTime startTime;//thời điểm bắt đầu
    private final double startingPrice;//giá khởi điểm
    private final double stepPrice;//bước giá
    private LocalDateTime endTime;//thời điểm kết thúc, có thể gia hạn thêm

    private AuctionStatus status;//trạng thái hiện tại của phiên
    private double currentHighestBid;// giá cao nhất hiện tại
    private Bidder leadingBidder;//người đang dẫn đầu

    private final List<BidTransaction> bidHistory; //lịch sử các lần bid

    public Auction(Item item, double startingPrice, LocalDateTime startTime, LocalDateTime endTime){// constructor tạo phiên
        this(item, startingPrice, 0, startTime, endTime);//mặc định stepPrice = 0;
    }

    //constructor với stepPrice

    public Auction(Item item, double startingPrice, double stepPrice, LocalDateTime startTime, LocalDateTime endTime){
        if(item == null){ //Kiểm tra item không được null
            throw new IllegalArgumentException("Item không được null.");
        }
        if(startingPrice < 0){//kiểm tra giá khởi điểm không âm
            throw new IllegalArgumentException("Giá khởi điểm phải lớn hơn 0."); //báo lỗi nếu giá âm
        }
        if(stepPrice < 0){//kiểm tra bước giá không âm
            throw new IllegalArgumentException("Bước giá phải lớn hơn bằng 0.");//báo lỗi nếu bước giá âm
        }
        if(startTime == null || endTime == null){//kiểm tra thời gian không được null
            throw new IllegalArgumentException("Thời gian bắt đàu và kết thúc không được null.");//báo lỗi nếu thiếu thời gian
        }
        if(!endTime.isAfter(startTime)){//kiểm tra endTime phải sau startTime
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu.");//báo lỗi nếu thời gian sai
        }

        this.item = item;// gán món hàng cho phiên
        this.startingPrice = startingPrice;//gián giá khởi điểm
        this.stepPrice = stepPrice;//gán bước giá
        this.startTime = startTime;//gán thời gian bắt đầu
        this.endTime = endTime;//gán thời gian kết thúc
        this.status = AuctionStatus.OPEN;//trạng thái ban đầu là OPEN
        this.currentHighestBid = startingPrice;//lúc đầu giá cao nhất = giá khởi điểm
        this.leadingBidder = null;//ban đầu chưa có ai dẫn đầu
        this.bidHistory = new ArrayList<>();//khởi tạo lịch sử bid rỗng
    }
    public Auction(
        Item item,
        double startingPrice,
        double stepPrice,
        LocalDateTime startTime,
        LocalDateTime endTime,
        AuctionStatus status,
        double currentHighestBid,
        Bidder leadingBidder
    ){
        if(item == null){
            throw new IllegalArgumentException("Item không được null.");
        }
        if(startingPrice < 0){
            throw new IllegalArgumentException("Giá khởi điểm phải lớn hơn hoặc bằng 0.");
        }
        if(stepPrice < 0){
            throw new IllegalArgumentException("Bước giá phải lớn hơn hoặc bằng 0.");
        }
        if(startTime == null || endTime == null){
            throw new IllegalArgumentException("Thời gian bắt đầu và kết thúc không được null.");
        }
        if(!endTime.isAfter(startTime)){
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        }
        if(status == null){
            throw new IllegalArgumentException("Trạng thái không được null.");
        }
        if(currentHighestBid < startingPrice){
            throw new IllegalArgumentException("Giá cao nhất hiện tại phải lớn hơn hoặc bằng giá khởi điểm.");
        }
        if(status == AuctionStatus.PAID && leadingBidder == null){
            throw new IllegalArgumentException("Phiên đã thanh toán phải có người thắng.");
        }
        this.item = item;
        this.startingPrice = startingPrice;
        this.stepPrice = stepPrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.currentHighestBid = currentHighestBid;
        this.leadingBidder = leadingBidder;
        this.bidHistory = new ArrayList<>();
    }
    public Auction(Item item, double startingPrice, LocalDateTime startTime, LocalDateTime endTime, AuctionStatus status, double currentHighestBid, Bidder leadingBidder){
        this(item, startingPrice, 0, startTime, endTime, status, currentHighestBid, leadingBidder);
    }
    public Item getItem(){
        return item;//lấy item của phiên
    }
    public double getStartingPrice(){
        return startingPrice;//Lấy giá khởi điểm của phiên
    }
    public LocalDateTime getStartTime(){
        return startTime;//lấy thời điểm bắt đầu của phiên
    }
    public LocalDateTime getEndTime(){
        return endTime;//lấy thời điểm kết thúc của phiên
    }
    public AuctionStatus getStatus(){
        return status;//lấy trạng thái của phiên
    }
    public double getCurrentHighestBid(){
        return currentHighestBid;//lấy giá cao nhất hiện tại
    }
    public Bidder getLeadingBidder(){
        return leadingBidder;//lấy người đang dẫn đầu
    }
    public double getStepPrice(){
        return stepPrice;//lấy bước giá
    }
    public double getMinimumNextBid(){
        return currentHighestBid + stepPrice;//giá tối thiểu cho lần bid tiếp theo
    }
    public List<BidTransaction> getBidHistory(){
        return Collections.unmodifiableList(bidHistory);//lấy lịch sử bid
    }
    public boolean hasWinner(){
        return leadingBidder != null;//kiểm tra có người dẫn đầu chưa
    }
    public boolean isStarted(LocalDateTime now){//kiểm tra phiên đã bắt đầu chưa
        if(now == null){
            throw new IllegalArgumentException("Thời gian kiểm tra không được null.");
        }
        return !now.isBefore(startTime);
    }
    public boolean isEnded(LocalDateTime now){//kiểm tra phiên đã kết thúc chưa
        if(now == null){
            throw new IllegalArgumentException("thời gian kiểm tra không được null");
        }
        return !now.isBefore(endTime);
    }
    public Boolean isOpenForBidding(LocalDateTime now){//Kiểm tra có thể nhận bid không
        if(now == null){
            throw new IllegalArgumentException("Thời gian kiểm tra không được null.");
        }
        return (status == AuctionStatus.OPEN || status == AuctionStatus.RUNNING) && !now.isBefore(startTime) && now.isBefore(endTime);
    }
    public synchronized void startAuction(LocalDateTime now){//bắt đầu phiên đấu giá
        if(now == null){
            throw new IllegalArgumentException("Thời điểm kiểm tra không được null.");
        }
        if(status == AuctionStatus.CANCELED){
            throw new IllegalStateException("Không thể bắt đầu phiên đấu giá đã bị hủy.");
        }
        if(status == AuctionStatus.FINISHED || status == AuctionStatus.PAID){
            throw new IllegalStateException("Không thể bắt đầu phiên đấu giá đã kết thúc.");
        }
        if(status == AuctionStatus.RUNNING){
            return ;
        }
        if(now.isBefore(startTime)){
            throw new IllegalStateException("Phiên đấu giá chưa đến thời gian bắt đầu.");
        }
        if(!now.isBefore(endTime)){
            throw new IllegalStateException("Không thể bắt đầu phiên đấu giá đã quá thời gian kết thúc");
        }
        status = AuctionStatus.RUNNING;
    }
    public synchronized void placeBid(Bidder bidder, double amount, LocalDateTime bidTime){
        if(bidder == null){
            throw new IllegalArgumentException("Bidder Không được null.");
        }
        if(bidTime == null){
            throw new IllegalArgumentException("Thời gian không được null.");
        }
        if(amount <= 0){
            throw new IllegalArgumentException("Số tiền bid phải lớn hơn 0.");
        }

        //kiểm tra trạng thái terminal - fail fast, rõ ràng
        if(status == AuctionStatus.CANCELED){
            throw new IllegalStateException("Không thể bid trên phiên đấu giá đã bị hủy.");
        }
        if(status == AuctionStatus.PAID){
            throw new IllegalStateException("Không thể bid trên phiên đấu giá đã thanh toán.");
        }
        if(status == AuctionStatus.FINISHED){
            throw new IllegalStateException("Không thể bid trên phiên đấu giá đã kết thúc.");
        }

        //kiểm tra cửa sổ thời gian - tách biệt khởi kiểm tra status
        if(bidTime.isBefore(startTime)){
            throw new IllegalStateException("Không thể bid trước thời gian bắt đầu phiên đấu giá");
        }
        if(!bidTime.isBefore(endTime)){
            //Auction đã hết giờ nhưng status chưa được cập nhật (background chưa kịp chạy)
            // -> tự chuyển sang FINISHED ngay tại đây để tránh trôi
            status = AuctionStatus.FINISHED;
            throw new IllegalStateException("Không thể bid sau thời gian kết thúc phiên đấu giá.");
        }
        //kiểm tra bước giá tối thiểu
        double minimumBid = getMinimumNextBid();
        if(amount < minimumBid){
            throw new IllegalArgumentException(
                "Giá bid phải ít nhất là: "+minimumBid + " (Giá cao nhất hiện tại là: " + currentHighestBid + ", bước giá: " + stepPrice + ")"
            );
        }
        //OPEN -> RUNNING khi có bid đầu tiên (behaviour giữ nguyên theo thiết kế gốc)
        if(status == AuctionStatus.OPEN){
            status = AuctionStatus.RUNNING;
        }
        BidTransaction transaction = new BidTransaction(bidder, amount, bidTime);
        bidHistory.add(transaction);
        currentHighestBid = amount;
        leadingBidder = bidder;
    }
    public synchronized void closeAuction(LocalDateTime now){
        closeAuction(now, false);
    }
    
    public synchronized void closeAuction(LocalDateTime now, boolean force){
        if(now == null){
            throw new IllegalArgumentException("Thời gian kiểm tra không được null.");
        }
        if(status == AuctionStatus.CANCELED){
            throw new IllegalStateException("Phiên đấu giá đã bị hủy nên không thể đóng.");
        }
        if(status == AuctionStatus.PAID){
            throw new IllegalStateException("Phiên đấu giá đã được thanh toán.");
        }
        if(status == AuctionStatus.FINISHED){
            return;//lũy đẳng
        }
        if(!force && now.isBefore(endTime)){
            //chỉ throw khi không phải force-close
            //force=true dùng cho backgroundSync (DB đã FINISHED) và admin emergency close.
            throw new IllegalStateException("Không thể đóng phiên đấu giá trước thời gian kết thúc.");
        }

        status = AuctionStatus.FINISHED;
    }
    public synchronized void cancelAuction(){//hủy phiên đấu giá
        if(status == AuctionStatus.FINISHED || status == AuctionStatus.PAID){
            throw new IllegalStateException("Không thể hủy phiên đấu giá đã kết thúc.");
        }
        if(status == AuctionStatus.CANCELED){
            return;
        }

        status = AuctionStatus.CANCELED;
    }
    public synchronized boolean finishIfExpired(LocalDateTime now){
        if(now == null){
            throw new IllegalArgumentException("Thời điểm kiểm tra không được null.");
        }
        if((status == AuctionStatus.OPEN || status == AuctionStatus.RUNNING) && !now.isBefore(endTime)){
            status = AuctionStatus.FINISHED;
            return true;
        }
        return false;
    }
    public synchronized void markAsPaid(){//đánh dấu phiên đã thanh toán
        if(status != AuctionStatus.FINISHED){
            throw new IllegalStateException("Phiên đấu giá phải ở trạng thái FINISHED trước khi đánh dấu PAID");
        }
        if(!hasWinner()){
            throw new IllegalStateException("Không thể đánh dấu PAID vì phiên đấu giá không có người chiến thắng.");
        }

        status = AuctionStatus.PAID;
    }
    public synchronized void extendEndTime(LocalDateTime newEndTime){//gia hạn thời gian kết thúc
        if(newEndTime == null){
            throw new IllegalArgumentException("Thời gian kết thúc không được null.");
        }
        if(status == AuctionStatus.FINISHED || status == AuctionStatus.PAID || status == AuctionStatus.CANCELED){
            throw new IllegalStateException("Không thể gia hạn phiên đấu giá đã đóng.");
        }
        if(!newEndTime.isAfter(endTime)){
            throw new IllegalArgumentException("Thời gian kết thúc mới phải sau thời gian kết thúc hiện tại.");
        }

        this.endTime = newEndTime;
    }
    @Override 
    public String toString(){
        return "Auction{" +
                "item=" + item.getName() +
                ", startingPrice=" + startingPrice +
                ", startTime=" + startTime +
                ", endTime=" + endTime +
                ", status=" + status +
                ", currentHighestBid=" + currentHighestBid +
                ", leadingBidder=" + (leadingBidder != null ? leadingBidder.getUsername() : "none") +
                ", bidCount=" + bidHistory.size() +
                '}';
    }
}