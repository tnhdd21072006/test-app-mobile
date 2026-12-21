package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class UserProfile {
    @SerializedName("id")
    public String id;
    
    @SerializedName("full_name")
    public String fullName;
    
    @SerializedName("email")
    public String email;
    
    @SerializedName("role")
    public String role;

    @SerializedName("avatar_url")
    public String avatarUrl;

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
