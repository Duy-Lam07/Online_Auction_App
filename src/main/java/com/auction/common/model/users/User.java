package com.auction.common.model.users;

import com.auction.common.model.Entity;

public abstract class User extends Entity {
    private String username;
    private String password;
    private long balance;
    private long unvailableBalance;
    private boolean dirty;

    public User(String id, String username, String password, long balance){
        this(id, username, password,balance,0);
    }

    public User(String id, String username, String password, long balance, long unvailableBalance){
        super(id);
        this.username = username;
        this.password = password;
        this.balance = balance;
        this.unvailableBalance = Math.max(0,unvailableBalance);
        this.dirty = false;
    }

    public synchronized String getUsername(){
        //synchronized:đảm bảo an toàn khi có nhiều luồng cùng truy cập vào phương thức
        // khi luồng đang chạy hàm getUsername() thì nó sẽ khóa lại, các luồng khác muốn chạy 
        // phải chờ cho luồng đầu tiên thực thư xong 
        return username;
    }

    public synchronized String getPassword(){
        return password;
    }

    public synchronized long getBalance(){
        return balance;
    }

    public synchronized long getUnvailableBalance(){
        return unvailableBalance;
    }

    public synchronized void setUsername(String username){
        this.username = username;
        this.dirty = true;
    }

    public synchronized void setPassword(String password){
        this.password = password;
        this.dirty = true;
    }

    public synchronized void setBalance(long balance){
        this.balance = balance;
        this.dirty = true;
    }

    public synchronized void setUnvailableBalance(long unvailableBalance){
        this.unvailableBalance = Math.max(0, unvailableBalance);
        this.dirty = true;
    }

    public synchronized void loadBalance(long balance){
        this.balance = balance;
    }

    public synchronized void loadWallet(long balance, long unvailableBalance){
        this.balance = balance;
        this.unvailableBalance = Math.max(0, unvailableBalance);
    }

    public synchronized boolean isDirty(){
        return dirty;
    }

    public synchronized void markClean(){
        this.dirty = false;
    }

    public String getRole(){
        return getRoleDescription().name();
    }

    public abstract Role getRoleDescription();
}
