package com.example.azotamini.core.network;

import android.content.Context;

import com.example.azotamini.core.BuildConfig;
import com.example.azotamini.core.session.SessionManager;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {
    private static RetrofitClient instance;
    private final SupabaseAuthApi authApi;
    private final SupabaseRestApi restApi;

    private RetrofitClient(Context context) {
        SessionManager sessionManager = new SessionManager(context.getApplicationContext());
        
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(BuildConfig.DEBUG ? HttpLoggingInterceptor.Level.BASIC : HttpLoggingInterceptor.Level.NONE);
        logging.redactHeader("Authorization");
        logging.redactHeader("apikey");

        // Separate client for Auth (no authenticator) to prevent infinite loops during refresh
        OkHttpClient authClient = new OkHttpClient.Builder()
                .addInterceptor(logging)
                .addInterceptor(new SupabaseInterceptor(sessionManager))
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();

        Retrofit authRetrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .client(authClient)
                .build();

        authApi = authRetrofit.create(SupabaseAuthApi.class);

        // Main client with Authenticator
        OkHttpClient restClient = authClient.newBuilder()
                .authenticator(new SupabaseTokenAuthenticator(sessionManager, authApi))
                .build();

        Retrofit restRetrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .client(restClient)
                .build();

        restApi = restRetrofit.create(SupabaseRestApi.class);
    }

    public static synchronized RetrofitClient getInstance(Context context) {
        if (instance == null) {
            instance = new RetrofitClient(context);
        }
        return instance;
    }

    public SupabaseAuthApi getAuthApi() {
        return authApi;
    }

    public SupabaseRestApi getRestApi() {
        return restApi;
    }
}
