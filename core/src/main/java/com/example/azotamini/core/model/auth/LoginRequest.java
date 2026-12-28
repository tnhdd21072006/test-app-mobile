package com.example.azotamini.core.model.auth;

import com.google.gson.annotations.SerializedName;

/**
 * Model dữ liệu yêu cầu đăng nhập gửi tới API Supabase Auth.
 */
public class LoginRequest {
    /** Email đăng nhập */
    @SerializedName("email")
    public String email;
    
    /** Mật khẩu tài khoản */
    @SerializedName("password")
    public String password;
    
    public LoginRequest(String email, String password) {
        this.email = email;
        this.password = password;
    }
}
