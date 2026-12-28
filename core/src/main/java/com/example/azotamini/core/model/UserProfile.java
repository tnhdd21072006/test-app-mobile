package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho thông tin hồ sơ người dùng trong hệ thống (bảng `profiles`).
 */
public class UserProfile {
    /** ID duy nhất của người dùng (khớp với UUID của Supabase Auth) */
    @SerializedName("id")
    public String id;
    
    /** Họ và tên hiển thị */
    @SerializedName("full_name")
    public String fullName;
    
    /** Địa chỉ email */
    @SerializedName("email")
    public String email;
    
    /** Vai trò của người dùng: TEACHER (Giáo viên) hoặc STUDENT (Sinh viên) */
    @SerializedName("role")
    public String role;

    /** Đường dẫn URL đến ảnh đại diện trên Supabase Storage */
    @SerializedName("avatar_url")
    public String avatarUrl;

    /** Mốc thời gian tạo tài khoản */
    @SerializedName("created_at")
    public String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
