package com.example.azotamini.core.session;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.azotamini.core.BuildConfig;
import com.example.azotamini.core.model.UserSession;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import retrofit2.Call;
import retrofit2.Callback;

/**
 * Lớp bảo vệ phiên đăng nhập đơn (Single Session Guard).
 * Giám sát và đảm bảo mỗi tài khoản người dùng chỉ đăng nhập trên 1 thiết bị tại một thời điểm.
 * Sử dụng WebSocket Supabase Realtime kết hợp cơ chế Polling để phát hiện khi tài khoản bị đăng nhập ở thiết bị khác.
 */
public class SingleSessionGuard {
    private static final String TAG = "SingleSessionDebug";

    /** Interface lắng nghe sự kiện phiên bị hủy/đăng nhập từ nơi khác */
    public interface SessionKickCallback {
        /** Được gọi khi tài khoản bị kick do thiết bị khác đăng nhập */
        void onSessionKicked(String deviceLabel);
    }

    private final Context context;
    private final SessionManager sessionManager;
    private final SessionKickCallback callback;
    private final SupabaseRestApi api;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Handler backgroundHandler = new Handler(Looper.getMainLooper());

    private OkHttpClient okHttpClient;
    private WebSocket webSocket;
    private boolean isExplicitlyStopped = false;
    private boolean isWebSocketConnected = false;
    private boolean hasTriggeredKick = false;

    private Runnable heartbeatRunnable;
    private Runnable reconnectRunnable;
    private Runnable pollingRunnable;
    private int refCounter = 1;

    /** Khởi tạo SingleSessionGuard với Context, SessionManager và callback thông báo */
    public SingleSessionGuard(Context context, SessionManager sessionManager, SessionKickCallback callback) {
        this.context = context.getApplicationContext();
        this.sessionManager = sessionManager;
        this.callback = callback;
        this.api = RetrofitClient.getInstance(this.context).getRestApi();
        this.okHttpClient = new OkHttpClient.Builder()
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .connectTimeout(10, TimeUnit.SECONDS)
                .build();
    }

    /** Lấy nhãn thông tin thiết bị hiện tại (Hãng sản xuất + Model) */
    public static String getDeviceLabel() {
        String manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER : "";
        String model = Build.MODEL != null ? Build.MODEL : "";
        if (model.toLowerCase().startsWith(manufacturer.toLowerCase())) {
            return capitalize(model);
        }
        return capitalize(manufacturer) + " " + model;
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) return "";
        char first = str.charAt(0);
        if (Character.isUpperCase(first)) return str;
        return Character.toUpperCase(first) + str.substring(1);
    }

    /** Bắt đầu giám sát phiên qua WebSocket và Polling định kỳ */
    public synchronized void start() {
        if (isExplicitlyStopped) return;
        
        String userId = sessionManager.getUserId();
        String localSessionId = sessionManager.getActiveSessionId();

        if (userId == null || userId.trim().isEmpty() || localSessionId == null || localSessionId.trim().isEmpty()) {
            triggerKick("Thiết bị chưa ghi nhận phiên mới");
            return;
        }

        checkSessionServer();
        connectWebSocket();
        schedulePolling();
    }

    private synchronized void checkSessionServer() {
        if (hasTriggeredKick || isExplicitlyStopped) return;

        String userId = sessionManager.getUserId();
        String localSessionId = sessionManager.getActiveSessionId();

        if (userId == null || localSessionId == null || localSessionId.trim().isEmpty()) {
            triggerKick("Thiết bị chưa ghi nhận phiên mới");
            return;
        }

        api.getUserSession("eq." + userId).enqueue(new Callback<List<UserSession>>() {
            @Override
            public void onResponse(Call<List<UserSession>> call, retrofit2.Response<List<UserSession>> response) {
                if (hasTriggeredKick || isExplicitlyStopped) return;

                if (response.isSuccessful()) {
                    List<UserSession> list = response.body();
                    if (list == null || list.isEmpty()) {
                        triggerKick("Phiên đăng nhập đã bị hủy");
                        return;
                    }

                    UserSession serverSession = list.get(0);
                    if (serverSession == null || serverSession.activeSessionId == null || !serverSession.activeSessionId.equals(localSessionId)) {
                        String device = (serverSession != null && serverSession.deviceLabel != null) ? serverSession.deviceLabel : "Thiết bị khác";
                        triggerKick(device);
                    }
                } else if (response.code() == 401) {
                    triggerKick("Phiên đăng nhập đã hết hạn");
                } else if (response.code() >= 500) {
                    Log.w(TAG, "Server error checking user_session HTTP " + response.code());
                } else {
                    Log.w(TAG, "HTTP error checking user_session: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<List<UserSession>> call, Throwable t) {
                Log.w(TAG, "Network failure checking user_session: " + t.getMessage());
            }
        });
    }

    private synchronized void triggerKick(String deviceLabel) {
        if (hasTriggeredKick || isExplicitlyStopped) return;
        hasTriggeredKick = true;
        
        Log.w(TAG, "Single session kick triggered. Device: " + deviceLabel);
        
        mainHandler.post(() -> {
            if (callback != null) {
                callback.onSessionKicked(deviceLabel);
            }
        });

        stop();
    }

    private synchronized void connectWebSocket() {
        if (webSocket != null || isExplicitlyStopped) return;

        String userId = sessionManager.getUserId();
        if (userId == null || userId.trim().isEmpty()) return;

        String baseUrl = BuildConfig.BASE_URL;
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        String wsUrl = baseUrl.replace("https://", "wss://").replace("http://", "ws://")
                + "/realtime/v1/websocket?apikey=" + BuildConfig.SUPABASE_KEY + "&vsn=1.0.0";

        Request request = new Request.Builder().url(wsUrl).build();

        webSocket = okHttpClient.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket ws, Response response) {
                Log.d(TAG, "WebSocket user_sessions connected");
                sendJoinTopic(ws, userId);
                startHeartbeat();
            }

            @Override
            public void onMessage(WebSocket ws, String text) {
                try {
                    JSONObject json = new JSONObject(text);
                    String event = json.optString("event");

                    if ("phx_reply".equals(event)) {
                        JSONObject payload = json.optJSONObject("payload");
                        if (payload != null && "ok".equals(payload.optString("status"))) {
                            isWebSocketConnected = true;
                            schedulePolling();
                        }
                    } else if ("postgres_changes".equals(event)) {
                        Log.d(TAG, "Postgres change detected on user_sessions!");
                        checkSessionServer();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing websocket message", e);
                }
            }

            @Override
            public void onClosing(WebSocket ws, int code, String reason) {
                isWebSocketConnected = false;
            }

            @Override
            public void onClosed(WebSocket ws, int code, String reason) {
                isWebSocketConnected = false;
                cleanup();
                scheduleReconnect();
            }

            @Override
            public void onFailure(WebSocket ws, Throwable t, Response response) {
                isWebSocketConnected = false;
                cleanup();
                scheduleReconnect();
            }
        });
    }

    private void sendJoinTopic(WebSocket ws, String userId) {
        try {
            JSONObject filterObj = new JSONObject();
            filterObj.put("event", "*");
            filterObj.put("schema", "public");
            filterObj.put("table", "user_sessions");
            filterObj.put("filter", "user_id=eq." + userId);

            JSONArray postgresChanges = new JSONArray();
            postgresChanges.put(filterObj);

            JSONObject configObj = new JSONObject();
            configObj.put("postgres_changes", postgresChanges);

            JSONObject payloadObj = new JSONObject();
            payloadObj.put("config", configObj);

            JSONObject joinJson = new JSONObject();
            joinJson.put("topic", "realtime:public:user_sessions");
            joinJson.put("event", "phx_join");
            joinJson.put("payload", payloadObj);
            joinJson.put("ref", String.valueOf(refCounter++));

            ws.send(joinJson.toString());
        } catch (Exception e) {
            Log.e(TAG, "Error sending phx_join for user_sessions", e);
        }
    }

    private void startHeartbeat() {
        stopHeartbeat();
        heartbeatRunnable = new Runnable() {
            @Override
            public void run() {
                if (webSocket != null) {
                    try {
                        JSONObject hbJson = new JSONObject();
                        hbJson.put("topic", "phoenix");
                        hbJson.put("event", "heartbeat");
                        hbJson.put("payload", new JSONObject());
                        hbJson.put("ref", "heartbeat");
                        webSocket.send(hbJson.toString());
                    } catch (Exception e) {
                        Log.e(TAG, "Heartbeat error", e);
                    }
                    backgroundHandler.postDelayed(this, 25000);
                }
            }
        };
        backgroundHandler.postDelayed(heartbeatRunnable, 25000);
    }

    private void stopHeartbeat() {
        if (heartbeatRunnable != null) {
            backgroundHandler.removeCallbacks(heartbeatRunnable);
            heartbeatRunnable = null;
        }
    }

    private synchronized void scheduleReconnect() {
        if (isExplicitlyStopped) return;
        if (reconnectRunnable != null) {
            backgroundHandler.removeCallbacks(reconnectRunnable);
        }
        reconnectRunnable = () -> {
            webSocket = null;
            connectWebSocket();
        };
        backgroundHandler.postDelayed(reconnectRunnable, 6000);
    }

    private synchronized void schedulePolling() {
        if (pollingRunnable != null) {
            backgroundHandler.removeCallbacks(pollingRunnable);
        }
        pollingRunnable = new Runnable() {
            @Override
            public void run() {
                if (isExplicitlyStopped || hasTriggeredKick) return;
                checkSessionServer();
                long interval = isWebSocketConnected ? 15000L : 6000L;
                backgroundHandler.postDelayed(this, interval);
            }
        };
        long initialInterval = isWebSocketConnected ? 15000L : 6000L;
        backgroundHandler.postDelayed(pollingRunnable, initialInterval);
    }

    private synchronized void cleanup() {
        stopHeartbeat();
        if (webSocket != null) {
            try {
                webSocket.close(1000, "Cleanup");
            } catch (Exception ignored) {}
            webSocket = null;
        }
    }

    /** Dừng giám sát phiên (đóng kết nối WebSocket và hủy các Runnable định kỳ) */
    public synchronized void stop() {
        isExplicitlyStopped = true;
        if (pollingRunnable != null) {
            backgroundHandler.removeCallbacks(pollingRunnable);
            pollingRunnable = null;
        }
        if (reconnectRunnable != null) {
            backgroundHandler.removeCallbacks(reconnectRunnable);
            reconnectRunnable = null;
        }
        cleanup();
    }
}
