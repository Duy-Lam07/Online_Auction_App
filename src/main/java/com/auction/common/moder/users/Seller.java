package com.auction.common.moder.users;

public class Seller extends User {
    public Seller(String id, String username, String password, long balance){
        super(id, username, password, balance);
    }

    public Seller(String id, String username, String password, long balance, long unvailableBalance){
        super(id, username, password, balance, unvailableBalance);
    }

    @Override 
    public Role getRoleDescription(){
        return Role.SELLER;
    }
}
