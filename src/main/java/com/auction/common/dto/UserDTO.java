package com.auction.common.dto;

public class UserDTO {
    private String id;
    private String username;
    private String role;
    private long balance;

    public UserDTO() {}

    public UserDTO(String id, String username, String role, long balance) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.balance = balance;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public long getBalance() { return balance; }
    public void setBalance(long balance) { this.balance = balance; }
}