package com.example.azotamini.teacher.ai;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import java.io.InterruptedIOException;
import java.lang.reflect.Type;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Client xử lý kết nối AI Google Gemini để trích xuất tự động câu hỏi từ đề thi PDF/văn bản.
 * Hỗ trợ chuyển đổi linh hoạt (fallback) giữa các model Gemini (Flash 3.5, 2.5, 2.0, 1.5) khi bị giới hạn hạn ngạch (Rate Limit 429).
 */
public class GeminiClient {
    private static GeminiClient instance;
    private final GeminiApiService apiService;

    private static final String[] PRIMARY_MODELS = {
            "gemini-3.5-flash-lite",
            "gemini-3.5-flash"
    };

    private static final String[] DEFAULT_FALLBACK_MODELS = {
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash",
            "gemini-2.0-flash-lite",
            "gemini-1.5-flash",
            "gemini-1.5-flash-lite",
            "gemini-1.5-pro"
    };

    /** Interface nhận phản hồi kết quả phân tích câu hỏi từ Gemini API */
    public interface ExtractionCallback {
        /** Cập nhật trạng thái tiến trình xử lý (ví dụ: "Đang thử model gemini-2.5-flash...") */
        void onStatusUpdate(String statusText);
        /** Trả về danh sách câu hỏi đã được trích xuất thành công */
        void onSuccess(List<ParsedQuestion> questions);
        /** Báo lỗi khi tất cả các model đều thất bại hoặc API key không hợp lệ */
        void onError(List<String> modelErrors, boolean isApiKeyError);
    }

    private GeminiClient() {
        OkHttpClient client = new OkHttpClient.Builder()
                .followRedirects(false)
                .connectTimeout(120, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(120, TimeUnit.SECONDS)
                .callTimeout(120, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("https://generativelanguage.googleapis.com/")
                .addConverterFactory(GsonConverterFactory.create())
                .client(client)
                .build();

        apiService = retrofit.create(GeminiApiService.class);
    }

    public static synchronized GeminiClient getInstance() {
        if (instance == null) {
            instance = new GeminiClient();
        }
        return instance;
    }

    public void extractQuestionsFromPdfBase64(
            String base64Pdf,
            String apiKey,
            AtomicBoolean cancelled,
            AtomicReference<Call<?>> activeCallRef,
            ExtractionCallback callback
    ) {
        String apiKeySafely = apiKey != null ? apiKey.trim() : "";
        Handler mainHandler = new Handler(Looper.getMainLooper());

        if (apiKeySafely.isEmpty()) {
            mainHandler.post(() -> callback.onError(Collections.singletonList("Chưa nhập khóa Gemini API."), true));
            return;
        }

        new Thread(() -> {
            if (cancelled.get()) return;

            mainHandler.post(() -> callback.onStatusUpdate("Đang kiểm tra các model AI khả dụng..."));

            List<String> modelList;
            try {
                modelList = fetchAvailableModels(apiKeySafely);
            } catch (KeyRejectedException e) {
                if (!cancelled.get()) mainHandler.post(() -> callback.onError(Collections.emptyList(), true));
                return;
            }
            List<String> modelErrors = new ArrayList<>();
            int total = modelList.size();

            for (int i = 0; i < total; i++) {
                if (cancelled.get()) return;

                String model = modelList.get(i);
                int index = i + 1;

                StringBuilder statusSb = new StringBuilder();
                if (!modelErrors.isEmpty()) {
                    String prevError = modelErrors.get(modelErrors.size() - 1);
                    statusSb.append("Model vừa thử bị lỗi: ").append(prevError).append("\n");
                }
                statusSb.append("Đang thử model ").append(model)
                        .append(" (").append(index).append("/").append(total).append(")...\n")
                        .append("Chờ tối đa 2 phút nếu chưa có phản hồi.");

                final String statusMsg = statusSb.toString();
                mainHandler.post(() -> callback.onStatusUpdate(statusMsg));

                boolean useThinking = true;
                boolean retried = false;

                while (true) {
                    if (cancelled.get()) return;

                    JsonObject request = buildStructuredOutputRequest(base64Pdf, useThinking);
                    Call<JsonObject> call = apiService.generateContent(model, apiKeySafely, request);
                    activeCallRef.set(call);

                    try {
                        Response<JsonObject> response = call.execute();
                        activeCallRef.compareAndSet(call, null);

                        if (cancelled.get()) return;

                        if (response.isSuccessful() && response.body() != null) {
                            try {
                                JsonObject body = response.body();
                                JsonArray candidates = body.has("candidates") ? body.getAsJsonArray("candidates") : null;
                                if (candidates == null || candidates.size() == 0) {
                                    modelErrors.add(model + ": Phản hồi không có candidates");
                                    break;
                                }

                                JsonObject candidate = candidates.get(0).getAsJsonObject();
                                JsonObject content = candidate.has("content") ? candidate.getAsJsonObject("content") : null;
                                if (content == null) {
                                    modelErrors.add(model + ": Content rỗng");
                                    break;
                                }

                                JsonArray parts = content.has("parts") ? content.getAsJsonArray("parts") : null;
                                if (parts == null || parts.size() == 0) {
                                    modelErrors.add(model + ": Parts rỗng");
                                    break;
                                }

                                String jsonString = parts.get(0).getAsJsonObject().get("text").getAsString();
                                Type listType = new TypeToken<ArrayList<ParsedQuestion>>(){}.getType();
                                List<ParsedQuestion> parsed = new Gson().fromJson(jsonString, listType);

                                if (parsed != null && !parsed.isEmpty()) {
                                    PdfQuestions.prepare(parsed);
                                    mainHandler.post(() -> callback.onSuccess(parsed));
                                    return;
                                } else {
                                    modelErrors.add(model + ": Không parse được danh sách câu hỏi hợp lệ");
                                    break;
                                }
                            } catch (Exception parseEx) {
                                modelErrors.add(model + ": Lỗi phân tích JSON (" + parseEx.getMessage() + ")");
                                break;
                            }
                        } else {
                            int code = response.code();
                            if (isKeyRejected(response)) {
                                modelErrors.add(model + ": HTTP " + code + " (Kiểm tra khóa Gemini API)");
                                mainHandler.post(() -> callback.onError(modelErrors, true));
                                return;
                            }

                            if (code == 400 && useThinking && !retried) {
                                useThinking = false;
                                retried = true;
                                continue;
                            }

                            String errReason;
                            if (code == 503) errReason = "HTTP 503 (Hệ thống quá tải)";
                            else if (code == 429) errReason = "HTTP 429 (Hết hạn mức)";
                            else if (code == 404) errReason = "HTTP 404 (Model không tồn tại)";
                            else errReason = "HTTP " + code;

                            modelErrors.add(model + ": " + errReason);
                            break;
                        }
                    } catch (Exception e) {
                        activeCallRef.compareAndSet(call, null);
                        if (cancelled.get()) return;

                        if (e instanceof SocketTimeoutException || e instanceof InterruptedIOException) {
                            modelErrors.add(model + ": Timeout 2 phút không phản hồi");
                        } else if (call.isCanceled()) {
                            return;
                        } else {
                            modelErrors.add(model + ": Lỗi kết nối mạng");
                        }
                        break;
                    }
                }
            }

            if (!cancelled.get()) {
                mainHandler.post(() -> callback.onError(modelErrors, false));
            }
        }).start();
    }

    private static final class KeyRejectedException extends Exception {}

    private static boolean isKeyRejected(Response<?> response) {
        try (ResponseBody body = response.errorBody()) {
            if (response.code() == 401 || response.code() == 403) return true;
            return response.code() == 400 && body != null && body.string().contains("API_KEY_");
        } catch (java.io.IOException ignored) {
            return false;
        }
    }

    private List<String> fetchAvailableModels(String apiKeySafely) throws KeyRejectedException {
        List<String> rawModels = new ArrayList<>();
        String pageToken = null;

        try {
            do {
                Call<JsonObject> call = apiService.getModels(apiKeySafely, 100, pageToken);
                Response<JsonObject> response = call.execute();
                if (response.isSuccessful() && response.body() != null) {
                    JsonObject body = response.body();
                    if (body.has("models") && body.get("models").isJsonArray()) {
                        JsonArray modelsArr = body.getAsJsonArray("models");
                        for (JsonElement el : modelsArr) {
                            if (!el.isJsonObject()) continue;
                            JsonObject mObj = el.getAsJsonObject();
                            if (!mObj.has("name")) continue;

                            String name = mObj.get("name").getAsString();
                            if (name == null || !name.toLowerCase().startsWith("models/gemini-")) {
                                continue;
                            }

                            boolean supportsGenerate = false;
                            if (mObj.has("supportedGenerationMethods") && mObj.get("supportedGenerationMethods").isJsonArray()) {
                                JsonArray methods = mObj.getAsJsonArray("supportedGenerationMethods");
                                for (JsonElement m : methods) {
                                    if ("generateContent".equalsIgnoreCase(m.getAsString())) {
                                        supportsGenerate = true;
                                        break;
                                    }
                                }
                            }
                            if (!supportsGenerate) continue;

                            String lowerName = name.toLowerCase();
                            if (lowerName.contains("embedding") ||
                                lowerName.contains("aqa") ||
                                lowerName.contains("imagen") ||
                                lowerName.contains("veo") ||
                                lowerName.contains("tts") ||
                                lowerName.contains("audio") ||
                                lowerName.contains("transcribe") ||
                                lowerName.contains("live") ||
                                lowerName.contains("realtime") ||
                                lowerName.contains("robotics") ||
                                lowerName.contains("computer-use") ||
                                lowerName.contains("deep-research") ||
                                lowerName.contains("image")) {
                                continue;
                            }

                            String modelId = name.substring("models/".length());
                            rawModels.add(modelId);
                        }
                    }

                    if (body.has("nextPageToken") && !body.get("nextPageToken").isJsonNull()) {
                        pageToken = body.get("nextPageToken").getAsString();
                        if (pageToken != null && pageToken.trim().isEmpty()) {
                            pageToken = null;
                        }
                    } else {
                        pageToken = null;
                    }
                } else {
                    if (isKeyRejected(response)) throw new KeyRejectedException();
                    Log.w("GeminiClient", "getModels call returned HTTP " + response.code());
                    break;
                }
            } while (pageToken != null);
        } catch (KeyRejectedException e) {
            throw e;
        } catch (Exception e) {
            Log.w("GeminiClient", "Failed to fetch models");
        }

        if (rawModels.isEmpty()) {
            Log.i("GeminiClient", "Using default fallback models list.");
            Collections.addAll(rawModels, PRIMARY_MODELS);
            Collections.addAll(rawModels, DEFAULT_FALLBACK_MODELS);
        }

        return sortAndDeduplicateModels(rawModels);
    }

    private List<String> sortAndDeduplicateModels(List<String> rawModels) {
        LinkedHashSet<String> result = new LinkedHashSet<>();

        for (String primary : PRIMARY_MODELS) {
            for (String m : rawModels) {
                if (m.equalsIgnoreCase(primary)) {
                    result.add(m);
                }
            }
        }

        List<String> remaining = new ArrayList<>();
        for (String m : rawModels) {
            if (!result.contains(m)) {
                remaining.add(m);
            }
        }

        Collections.sort(remaining, (m1, m2) -> {
            int r1 = getModelCategoryRank(m1);
            int r2 = getModelCategoryRank(m2);
            if (r1 != r2) {
                return Integer.compare(r1, r2);
            }
            double v1 = extractVersion(m1);
            double v2 = extractVersion(m2);
            if (Double.compare(v2, v1) != 0) {
                return Double.compare(v2, v1);
            }
            return m1.compareToIgnoreCase(m2);
        });

        result.addAll(remaining);
        return new ArrayList<>(result);
    }

    private static int getModelCategoryRank(String modelName) {
        String lower = modelName.toLowerCase();
        boolean isPreviewOrExp = lower.contains("preview") || lower.contains("exp");
        boolean isFlash = lower.contains("flash");
        boolean isLite = lower.contains("lite");
        boolean isPro = lower.contains("pro");

        if (!isPreviewOrExp) {
            if (isFlash && !isLite) return 1;
            if (isFlash && isLite) return 2;
            if (isPro) return 3;
            return 4;
        } else {
            if (isFlash && !isLite) return 5;
            if (isFlash && isLite) return 6;
            if (isPro) return 7;
            return 8;
        }
    }

    private static double extractVersion(String modelName) {
        Matcher m = Pattern.compile("gemini-(\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE).matcher(modelName);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (Exception ignored) {}
        }
        return 0.0;
    }

    private JsonObject buildStructuredOutputRequest(String base64Pdf, boolean useThinkingConfig) {
        JsonObject request = new JsonObject();

        JsonArray contents = new JsonArray();
        JsonObject contentObj = new JsonObject();
        contentObj.addProperty("role", "user");

        JsonArray parts = new JsonArray();

        JsonObject inlineDataPart = new JsonObject();
        JsonObject inlineData = new JsonObject();
        inlineData.addProperty("mimeType", "application/pdf");
        inlineData.addProperty("data", base64Pdf);
        inlineDataPart.add("inlineData", inlineData);
        parts.add(inlineDataPart);

        JsonObject textPart = new JsonObject();
        textPart.addProperty("text", "Trích xuất trắc nghiệm theo thứ tự trong PDF. "
                + "Mỗi phần tử gồm nguyên văn một câu hỏi và đúng 4 phương án A/B/C/D của chính câu đó. "
                + "Đọc hết một câu trước khi sang câu tiếp theo, kể cả khi chuyển trang hoặc đổi cột. "
                + "Đối chiếu bảng đáp án theo số câu gốc, không theo vị trí trong danh sách. "
                + "Nếu đề không ghi đáp án đúng, để tất cả is_correct là false để giáo viên chọn. "
                + "Nếu thiếu phương án, giữ đúng vị trí A/B/C/D với nội dung trống, không tự bịa. "
                + "Không lấy phương án từ câu khác. Giữ nguyên ký hiệu, dấu và công thức. "
                + "Bỏ nhãn số câu ở đầu câu hỏi và nhãn A/B/C/D ở đầu phương án. Giữ nguyên số liệu trong đề.");
        parts.add(textPart);

        contentObj.add("parts", parts);
        contents.add(contentObj);
        request.add("contents", contents);

        JsonObject generationConfig = new JsonObject();
        generationConfig.addProperty("responseMimeType", "application/json");
        generationConfig.addProperty("temperature", 0.1);
        if (useThinkingConfig) {
            JsonObject thinkingConfig = new JsonObject();
            thinkingConfig.addProperty("thinkingBudget", 0);
            generationConfig.add("thinkingConfig", thinkingConfig);
        }

        JsonObject responseSchema = new JsonObject();
        responseSchema.addProperty("type", "ARRAY");

        JsonObject items = new JsonObject();
        items.addProperty("type", "OBJECT");

        JsonObject properties = new JsonObject();

        JsonObject contentProp = new JsonObject();
        contentProp.addProperty("type", "STRING");
        properties.add("content", contentProp);

        JsonObject optionsProp = new JsonObject();
        optionsProp.addProperty("type", "ARRAY");
        JsonObject optionsItems = new JsonObject();
        optionsItems.addProperty("type", "OBJECT");
        JsonObject optionsProperties = new JsonObject();
        JsonObject optContentProp = new JsonObject();
        optContentProp.addProperty("type", "STRING");
        JsonObject isCorrectProp = new JsonObject();
        isCorrectProp.addProperty("type", "BOOLEAN");
        optionsProperties.add("content", optContentProp);
        optionsProperties.add("is_correct", isCorrectProp);
        optionsItems.add("properties", optionsProperties);
        JsonArray optRequired = new JsonArray();
        optRequired.add("content");
        optRequired.add("is_correct");
        optionsItems.add("required", optRequired);
        optionsProp.add("items", optionsItems);

        properties.add("options", optionsProp);

        items.add("properties", properties);

        JsonArray required = new JsonArray();
        required.add("content");
        required.add("options");
        items.add("required", required);

        responseSchema.add("items", items);

        generationConfig.add("responseSchema", responseSchema);
        request.add("generationConfig", generationConfig);

        return request;
    }
}
