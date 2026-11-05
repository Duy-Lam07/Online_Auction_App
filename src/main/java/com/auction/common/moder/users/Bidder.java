package com.auction.common.moder.users;

public class Bidder extends User {
    public Bidder(String id, String username, String password, long balance){
        super(id, username, password, balance);
    }

    public Bidder(String id, String username, String password, long balance, long unvailableBalance){
        super(id, username, password, balance, unvailableBalance);
    }

    @Override 
    public Role getRoleDescription(){
        return Role.BIDDER;
    }
}
