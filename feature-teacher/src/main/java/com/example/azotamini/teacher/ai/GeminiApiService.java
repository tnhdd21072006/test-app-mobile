package com.example.azotamini.teacher.ai;

import com.google.gson.JsonObject;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Headers;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface GeminiApiService {
    @GET("v1beta/models")
    Call<JsonObject> getModels(
            @Header("x-goog-api-key") String apiKey,
            @Query("pageSize") Integer pageSize,
            @Query("pageToken") String pageToken
    );

    @POST("v1beta/models/{model}:generateContent")
    @Headers("Content-Type: application/json")
    Call<JsonObject> generateContent(
            @Path("model") String model,
            @Header("x-goog-api-key") String apiKey,
            @Body JsonObject request
    );
}

