package com.example.azotamini.core.model.auth;

import com.google.gson.annotations.SerializedName;

/**
 * Model dữ liệu yêu cầu đăng ký tài khoản mới gửi tới API Supabase Auth.
 */
public class SignUpRequest {
    /** Email đăng ký */
    @SerializedName("email")
    public String email;
    
    /** Mật khẩu tài khoản */
    @SerializedName("password")
    public String password;
    
    /** Metadata đi kèm đăng ký (họ tên, vai trò) */
    @SerializedName("data")
    public UserData data;
    
    public SignUpRequest(String email, String password, String fullName, String role) {
        this.email = email;
        this.password = password;
        this.data = new UserData(fullName, role);
    }
    
    /** Đóng gói thông tin metadata của người dùng khi đăng ký */
    public static class UserData {
        /** Họ và tên đầy đủ */
        @SerializedName("full_name")
        public String fullName;
        
        /** Vai trò khởi tạo (TEACHER / STUDENT) */
        @SerializedName("role")
        public String role;
        
        public UserData(String fullName, String role) {
            this.fullName = fullName;
            this.role = role;
        }
    }
}
