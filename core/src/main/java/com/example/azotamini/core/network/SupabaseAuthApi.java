package com.example.azotamini.core.network;

import com.example.azotamini.core.model.auth.AuthResponse;
import com.example.azotamini.core.model.auth.LoginRequest;
import com.example.azotamini.core.model.auth.SignUpRequest;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface SupabaseAuthApi {
    @POST("auth/v1/signup")
    Call<AuthResponse> signUp(@Body SignUpRequest request);

    @POST("auth/v1/token")
    Call<AuthResponse> login(@Query("grant_type") String grantType, @Body LoginRequest request);

    @POST("auth/v1/token")
    Call<AuthResponse> refreshToken(@Query("grant_type") String grantType, @Body java.util.Map<String, String> body);
}
