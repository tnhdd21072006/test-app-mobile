package com.example.azotamini;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import com.example.azotamini.teacher.ai.GeminiApiService;
import com.google.gson.JsonObject;

import org.junit.Test;

import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class GeminiApiServiceTest {
    @Test
    public void modelListAndPdfRequestsKeepKeyOutOfUrl() {
        GeminiApiService service = new Retrofit.Builder()
                .baseUrl("https://example.invalid/")
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(GeminiApiService.class);
        String key = "sample-key-for-request-test";
        Request models = service.getModels(key, 100, null).request();
        Request generate = service.generateContent("gemini-flash", key, new JsonObject()).request();
        for (Request request : new Request[]{models, generate}) {
            assertEquals(key, request.header("x-goog-api-key"));
            assertNull(request.url().queryParameter("key"));
            assertFalse(request.url().toString().contains(key));
        }
    }
}
