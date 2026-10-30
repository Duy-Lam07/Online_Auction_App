package com.auction.common.moder.auctions;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import com.auction.common.moder.user.Bidder;
import com.auction.common.moder.items.Item;

public class Auction {
    private final Item item; //món hàng của phiên đấu giá
    private final LocalDateTime startTime; // thời điểm bắt đầu
    private final double startingPrice; // giá khởi điểm
    private final double stepPrice; //bước giá
    private final LocalDateTime endTime; // thời diểm kết thúc

    private AuctionStatus status; // trạng thái hiện tại của phiên
    private double currentHighestBid; // giá cao nhất hiện tại
    private Bidder leadingBidder; // người dẫn đầu về giá

    private final List<BidTransaction> bidHistory; //lịch sử các lần bid

    public Auction(Item item,double startingPrice, LocalDateTime startTime, LocalDateTime endTime) { // constructor tạo phiên
        this(item, startingPrice, 0, startTime, endTime); // mặc định stepPrice = 0
    }
    //constructor with stepPrice
    public Auction(Item item, double startingPrice, double stepPrice, LocalDateTime startTime, LocalDateTime endTime){
        if(item == null){  //Kiểm tra item không được null
            throw new IllegalArgumentException("Item Không Được Null.");//báo lỗi nếu item null
        }
        if(startingPrice < 0){  //Kiểm tra giá khởi điểm không âm
            throw new IllegalArgumentException("Giá Khởi Điểm Phải Lớn Hơn Hoặc Bằng 0.");//báo lỗi nếu giá khởi điểm âm
        }
        if(stepPrice < 0){
            throw new IllegalArgumentException("Bước Giá Phải Lớn Hơn Hoặc Bằng 0.");//báo lỗi nếu bước giá âm
        }
        if(startTime == null || endTime == null){//kiểm tra thời gian không được null
            throw new IllegalArgumentException("Thời Gian Bắt Đầu Và Kết Thúc Không Được Null.");//báo lỗi nếu thiếu thời gian
        }
        if(!endTime.isAfter(startTime)){ //kiểm tra endTime phải sau startTime
            throw new IllegalArgumentException("Thời Gian Kết Thúc Phải Sau Thời Gian Bắt Đầu.");
        }
        this.item = item;//gán món hàng cho phiên đấu giá
        this.startingPrice = startingPrice;//gián giá khởi điểm cho sản phẩm
        this.stepPrice = stepPrice; //gán bước giá
        this.startTime = startTime;// gán thời điểm bắt đầu
        this.endTime = endTime;//gán thời điểm kết thúc
        this.status = AuctionStatus.OPEN;//trạng thái ban đầu là OPEN
        this.currentHighestBid = startingPrice;//lúc đầu giá cao nhất bằng giá khởi điểm
        this.leadingBidder = null;//ban đầu chưa có ai dẫn đầu
        this.bidHistory = new ArrayList<>();//khởi tại lịch sự bid rỗng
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
            throw new IllegalArgumentException("Item Không Được Null.");
        }
        if(startingPrice < 0){
            throw new IllegalArgumentException("Giá Khởi Điểm Phải Lớn Hơn Hoặc Bằng 0.");
        }
        if(stepPrice < 0){
            throw new IllegalArgumentException("Bước Giá Phải Lớn Hơn Hoặc Bằng 0.");
        }
        if(startTime == null || endTime == null){
            throw new IllegalArgumentException("Thời Gian Bắt Đầu Và Thời Gian Kết Thúc Không Được Bằng Null.");
        }
        if(status == null){
            throw new IllegalArgumentException("Trạng Thái Không Được Bằng Null.");
        }
        if(currentHighestBid < startingPrice){
            throw new IllegalArgumentException("Giá Hiện Tại Phải Cao Hơn Hoặc Bằng Giá Khởi Điểm.");
        }
        if(status == AuctionStatus.PAID && leadingBidder == null){
            throw new IllegalArgumentException("Phiên Đã Thanh Toán Phải Có Người Thắng.");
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
    public Auction(
        Item item,
        double startingPrice,
        LocalDateTime startTime,
        LocalDateTime endTime,
        AuctionStatus status,
        double currentHighestBid,
        Bidder leadingBidder
    ){
        this(item, startingPrice, 0, startTime, endTime, status, currentHighestBid, leadingBidder);
    }
    public Item getItem(){
        return item;//lấy item của phiên
    }
    public double getStartingPrice(){
        return startingPrice;//lấy giá khởi điểm của phiên
    }
    public LocalDateTime getStartTime(){
        return startTime;//Lấy thời điểm bắt đầu của phiên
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
        return leadingBidder;//Lấy người đang dẫn đầu
    }
    public double getStepPrice(){
        return stepPrice;//lấy bước giá
    }
    public double getMinimunNextBid(){
        return currentHighestBid + stepPrice;
    }
    public List<BidTransaction> getBidHistory(){
        return Collections.unmodifiableList(bidHistory);//lấy lịch sử bid
    }
    public boolean hasWinner(){
        return leadingBidder != null;//kiểm tra có người dẫn đầu chưa
    }
    public boolean isStarted(LocalDateTime now){//kiểm tra phiên đã bắt đầu chưa
        if(now == null){
            throw new IllegalArgumentException("Thời Gian Kiểm Tra Không Được Null.");
        }
        return !now.isBefore(endTime);
    }
    public boolean isOpenForBidding(LocalDateTime now){//kiểm tra có thể nhận bid không
        if(now == null){
            throw new IllegalArgumentException("Thời Điểm Kiểm Tra Không Được Null.");
        }
        return (status == AuctionStatus.OPEN || status == AuctionStatus.RUNNING) && !now.isBefore(startTime) && now.isBefore(endTime);
    }
    public synchronized void startAuction(LocalDateTime now){//bắt đầu phiên đấu giá
        if(now == null){
            throw new IllegalArgumentException("Thời Điểm Kiểm Tra Không Được Null.");
        }
        if(status == AuctionStatus.CANCELED){
            throw new IllegalArgumentException("Không Thể Bắt Đầu Phiên Đấu Giá Đã Bị Hủy.");
        }
        if(status == AuctionStatus.FINISHED || status == AuctionStatus.PAID){
            throw new IllegalArgumentException("Không Thể Bắt Đầu Phiên Đấu Giá Đã Kết Thúc.");
        }
        if(status == AuctionStatus.RUNNING){
            return;
        }
        if(now.isBefore(startTime)){
            throw new IllegalArgumentException("Phiên Đấu Giá Chưa Đến Thời Gian Bắt Đầu.");
        }
        if(!now.isBefore(endTime)){
            throw new IllegalArgumentException("Không Thể Bắt Đầu Phiên Đấu Giá Vì Đã Quá Thời Gian kết Thúc.");
        }
        status = AuctionStatus.RUNNING;
    }
    public synchronized void placeBid(Bidder bidder, double amount, LocalDateTime bidTime){
        if(bidder == null){
            throw new IllegalArgumentException("Bidder Không Được Null.");
        }
        if(bidTime == null){
            throw new IllegalArgumentException("Thời Gian Bid Không Được Null.");
        }
        if(amount < 0){
            throw new IllegalArgumentException("Số Tiền Bid Phải Lớn Hơn 0.");
        }
        //kiểm tra trạng thái terminal - fail fast, rõ ràng
        if(status == AuctionStatus.CANCELED){
            
        }
    }
}
