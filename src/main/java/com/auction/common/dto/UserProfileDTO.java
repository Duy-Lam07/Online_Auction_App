package com.auction.common.dto;

public class UserProfileDTO {
    private String userId;
    private String username;
    private String displayName;
    private String gender; 
    private String fullName;
    private String phone;
    private String email;
    private String address;

    public UserProfileDTO() {}

    public UserProfileDTO(String userId, String username, String displayName,
                          String gender, String fullName, String phone,
                          String email, String address) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.gender = gender;
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.address = address;
    }

    public String getUserId()       { return userId; }
    public void setUserId(String v) { this.userId = v; }

    public String getUsername()       { return username; }
    public void setUsername(String v) { this.username = v; }

    public String getDisplayName()       { return displayName; }
    public void setDisplayName(String v) { this.displayName = v; }

    public String getGender()       { return gender; }
    public void setGender(String v) { this.gender = v; }

    public String getFullName()       { return fullName; }
    public void setFullName(String v) { this.fullName = v; }

    public String getPhone()       { return phone; }
    public void setPhone(String v) { this.phone = v; }

    public String getEmail()       { return email; }
    public void setEmail(String v) { this.email = v; }

    public String getAddress()       { return address; }
    public void setAddress(String v) { this.address = v; }
}