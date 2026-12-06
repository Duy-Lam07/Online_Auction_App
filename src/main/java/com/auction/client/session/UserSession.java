package com.auction.client.session;

import com.auction.common.model.users.User;

public class UserSession {

    //  Biến tĩnh (static) lưu trữ thể hiện duy nhất của class này
    private static UserSession instance;

    //  Dữ liệu cốt lõi cần lưu trữ: Đối tượng User đang đăng nhập
    private User currentUser;
    private Boolean productApprovalEnabled;

    //  Constructor được đặt là private
    // Ngăn chặn các class khác khởi tạo đối tượng bằng từ khóa 'new UserSession()'
    private UserSession() {
        // Có thể để trống
    }

    //  Cung cấp điểm truy cập toàn cục (Global Access Point)
    public static UserSession getInstance() {
        // Khởi tạo lười : Chỉ tạo mới khi được gọi lần đầu tiên
        if (instance == null) {
            instance = new UserSession();
        }
        return instance;
    }

    // CÁC HÀM THAO TÁC VỚI DỮ LIỆU NGƯỜI DÙNG

    public User getCurrentUser() {
        return this.currentUser;
    }

    public void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
    }

    public Boolean getProductApprovalEnabled() {
        return this.productApprovalEnabled;
    }

    public void setProductApprovalEnabled(Boolean enabled) {
        this.productApprovalEnabled = enabled;
    }

    //  Xóa thông tin khi Đăng xuất
    public void cleanUserSession() {
        this.currentUser = null;
        this.productApprovalEnabled = null;
    }

    //  Kiểm tra trạng thái đã đăng nhập hay chưa
    public boolean isLoggedIn() {
        return this.currentUser != null;
    }

    public int getUserId() {
        if (this.currentUser != null && this.currentUser.getId() != null) {
            try {
                return Integer.parseInt(this.currentUser.getId());
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return -1;
    }
}