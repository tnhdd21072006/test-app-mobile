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

/**
 * Interface Retrofit giao tiếp với Google Gemini REST API.
 * Hỗ trợ lấy danh sách các mô hình khả dụng và tạo nội dung trích xuất câu hỏi từ văn bản/PDF.
 */
public interface GeminiApiService {
    /** Lấy danh sách các model Gemini hiện có của tài khoản */
    @GET("v1beta/models")
    Call<JsonObject> getModels(
            @Header("x-goog-api-key") String apiKey,
            @Query("pageSize") Integer pageSize,
            @Query("pageToken") String pageToken
    );

    /** Gọi API generateContent để phân tích văn bản thành danh sách câu hỏi trắc nghiệm */
    @POST("v1beta/models/{model}:generateContent")
    @Headers("Content-Type: application/json")
    Call<JsonObject> generateContent(
            @Path("model") String model,
            @Header("x-goog-api-key") String apiKey,
            @Body JsonObject request
    );
}

