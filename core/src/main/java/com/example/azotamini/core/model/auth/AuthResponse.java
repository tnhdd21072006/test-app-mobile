package com.example.azotamini.core.model.auth;

import com.google.gson.annotations.SerializedName;

public class AuthResponse {
    @SerializedName("access_token")
    public String accessToken;
    
    @SerializedName("refresh_token")
    public String refreshToken;
    
    @SerializedName("user")
    public User user;
    
    public static class User {
        @SerializedName("id")
        public String id;
        
        @SerializedName("email")
        public String email;
        
        @SerializedName("user_metadata")
        public UserMetadata userMetadata;
    }
    
    public static class UserMetadata {
        @SerializedName("full_name")
        public String fullName;
        
        @SerializedName("role")
        public String role;
    }
}
