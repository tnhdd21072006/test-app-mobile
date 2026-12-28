package com.example.azotamini.core.model.auth;

import com.google.gson.annotations.SerializedName;

/**
 * Model phản hồi kết quả xác thực từ API Supabase Auth (Đăng nhập / Đăng ký / Token Refresh).
 */
public class AuthResponse {
    /** Token dùng cho việc xác thực chuỗi yêu cầu API */
    @SerializedName("access_token")
    public String accessToken;
    
    /** Token làm mới Access Token khi hết hạn */
    @SerializedName("refresh_token")
    public String refreshToken;
    
    /** Đối tượng chứa thông tin tài khoản người dùng */
    @SerializedName("user")
    public User user;
    
    /** Thông tin chi tiết user */
    public static class User {
        /** ID người dùng */
        @SerializedName("id")
        public String id;
        
        /** Email người dùng */
        @SerializedName("email")
        public String email;
        
        /** Metadata đính kèm theo tài khoản */
        @SerializedName("user_metadata")
        public UserMetadata userMetadata;
    }
    
    /** Metadata của người dùng như họ tên, vai trò */
    public static class UserMetadata {
        /** Họ tên người dùng */
        @SerializedName("full_name")
        public String fullName;
        
        /** Vai trò (TEACHER / STUDENT) */
        @SerializedName("role")
        public String role;
    }
}
