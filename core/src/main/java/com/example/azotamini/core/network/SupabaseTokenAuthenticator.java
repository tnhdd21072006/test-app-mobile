package com.example.azotamini.core.network;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.azotamini.core.BuildConfig;
import com.example.azotamini.core.model.auth.AuthResponse;
import com.example.azotamini.core.session.SessionManager;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import okhttp3.Authenticator;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;
import retrofit2.Call;

public class SupabaseTokenAuthenticator implements Authenticator {

    private final SessionManager sessionManager;
    private final SupabaseAuthApi authApi;
    private static final Object LOCK = new Object();
    private static final String TAG = "TokenRefresh";

    public SupabaseTokenAuthenticator(SessionManager sessionManager, SupabaseAuthApi authApi) {
        this.sessionManager = sessionManager;
        this.authApi = authApi;
    }

    @Nullable
    @Override
    public Request authenticate(@Nullable Route route, @NonNull Response response) throws IOException {
        String urlString = response.request().url().toString();
        if (urlString.contains("/auth/v1/")) {
            return null; // Don't refresh on auth routes
        }

        if (responseCount(response) >= 2) {
            return null; // Stop looping
        }

        String failedToken = getAuthorizationToken(response.request());

        synchronized (LOCK) {
            String currentToken = sessionManager.getAccessToken();
            if (currentToken != null && !currentToken.isEmpty() && !currentToken.equals(failedToken)) {
                // Token was already refreshed by another thread
                return response.request().newBuilder()
                        .header("Authorization", "Bearer " + currentToken)
                        .build();
            }

            String refreshToken = sessionManager.getRefreshToken();
            if (refreshToken == null || refreshToken.isEmpty()) {
                sessionManager.clearSession();
                return null;
            }

            Map<String, String> body = new HashMap<>();
            body.put("refresh_token", refreshToken);

            Call<AuthResponse> refreshCall = authApi.refreshToken("refresh_token", body);
            retrofit2.Response<AuthResponse> refreshResponse;
            try {
                refreshResponse = refreshCall.execute();
            } catch (IOException e) {
                Log.w(TAG, "Lỗi mạng khi refresh token", e);
                return null; // Temporary network error, don't clear session
            }

            if (refreshResponse.isSuccessful() && refreshResponse.body() != null && refreshResponse.body().accessToken != null) {
                Log.d(TAG, "Refresh token thành công");
                AuthResponse authResponse = refreshResponse.body();
                String newRefresh = authResponse.refreshToken != null ? authResponse.refreshToken : refreshToken;
                
                // We don't have user info in refresh token response, so we need to just update tokens.
                // But SessionManager.saveSession requires all info. Let's add updateTokens to SessionManager.
                sessionManager.updateTokens(authResponse.accessToken, newRefresh);

                return response.request().newBuilder()
                        .header("Authorization", "Bearer " + authResponse.accessToken)
                        .build();
            } else {
                Log.w(TAG, "Refresh thất bại HTTP " + refreshResponse.code());
                sessionManager.clearSession();
                return null;
            }
        }
    }

    private int responseCount(Response response) {
        int result = 1;
        while ((response = response.priorResponse()) != null) {
            result++;
        }
        return result;
    }

    private String getAuthorizationToken(Request request) {
        String header = request.header("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
