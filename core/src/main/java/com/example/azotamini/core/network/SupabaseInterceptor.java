package com.example.azotamini.core.network;

import com.example.azotamini.core.BuildConfig;
import com.example.azotamini.core.session.SessionManager;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

public class SupabaseInterceptor implements Interceptor {
    private final SessionManager sessionManager;

    public SupabaseInterceptor(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request original = chain.request();
        Request.Builder requestBuilder = original.newBuilder()
                .header("apikey", BuildConfig.SUPABASE_KEY);

        String token = sessionManager.getAccessToken();
        if (original.header("Authorization") == null && token != null && !token.isEmpty()) {
            requestBuilder.header("Authorization", "Bearer " + token);
        }

        return chain.proceed(requestBuilder.build());
    }
}
