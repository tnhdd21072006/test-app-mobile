package com.example.azotamini.core.model.auth;

import com.google.gson.annotations.SerializedName;

public class SignUpRequest {
    @SerializedName("email")
    public String email;
    
    @SerializedName("password")
    public String password;
    
    @SerializedName("data")
    public UserData data;
    
    public SignUpRequest(String email, String password, String fullName, String role) {
        this.email = email;
        this.password = password;
        this.data = new UserData(fullName, role);
    }
    
    public static class UserData {
        @SerializedName("full_name")
        public String fullName;
        
        @SerializedName("role")
        public String role;
        
        public UserData(String fullName, String role) {
            this.fullName = fullName;
            this.role = role;
        }
    }
}
