package com.example.azotamini.core.network;

import com.example.azotamini.core.model.auth.AuthResponse;
import com.example.azotamini.core.model.auth.LoginRequest;
import com.example.azotamini.core.model.auth.SignUpRequest;

import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Header;
import retrofit2.http.PUT;
import retrofit2.http.Body;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface SupabaseAuthApi {
    @POST("auth/v1/recover")
    Call<Void> requestRecovery(@Body Map<String, String> body);

    @POST("auth/v1/verify")
    Call<AuthResponse> verifyRecovery(@Body Map<String, String> body);

    @PUT("auth/v1/user")
    Call<Void> updatePassword(@Header("Authorization") String authorization,
                              @Body Map<String, String> body);

    @POST("auth/v1/signup")
    Call<AuthResponse> signUp(@Body SignUpRequest request);

    @POST("auth/v1/token")
    Call<AuthResponse> login(@Query("grant_type") String grantType, @Body LoginRequest request);

    @POST("auth/v1/token")
    Call<AuthResponse> refreshToken(@Query("grant_type") String grantType, @Body java.util.Map<String, String> body);
}
