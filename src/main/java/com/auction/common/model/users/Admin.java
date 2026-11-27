package com.auction.common.model.users;

public class Admin extends User {
    public Admin(String id, String username, String password, long balance){
        super(id, username, password, balance);
    }

    public Admin(String id, String username, String password, long balance, long unvailableBalance){
        super(id, username, password, balance, unvailableBalance);
    }

    @Override
    public Role getRoleDescription(){
        return Role.ADMIN;
    }

    public void banUser(String userId){
        System.out.println("Da khoa tai khoan nguoi dung co ID: "+userId);
    }

    public void forceCloseAuction(String auctionId){
        System.out.println("Admin da dong phien dau gia: "+auctionId);
    }

    public void deleteInappropriateItem(String itemId){
        System.out.println("Admin da xoa san pham vi pham co ID: "+itemId);
    }
}
