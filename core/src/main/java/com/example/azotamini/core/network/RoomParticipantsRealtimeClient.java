package com.example.azotamini.core.network;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.azotamini.core.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

public class RoomParticipantsRealtimeClient {
    private static final String TAG = "RoomRealtimeDebug";
    
    public interface Listener {
        void onParticipantsChanged();
        void onConnectionStateChanged(boolean isConnected);
    }

    private final String examId;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Handler backgroundHandler = new Handler(Looper.getMainLooper());
    
    private OkHttpClient okHttpClient;
    private WebSocket webSocket;
    private boolean isExplicitlyDisconnected = false;
    private boolean isConnected = false;
    private Runnable heartbeatRunnable;
    private Runnable reconnectRunnable;
    private int refCounter = 1;

    public RoomParticipantsRealtimeClient(String examId, Listener listener) {
        this.examId = examId;
        this.listener = listener;
        this.okHttpClient = new OkHttpClient.Builder()
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .connectTimeout(10, TimeUnit.SECONDS)
                .build();
    }

    public synchronized void connect() {
        if (webSocket != null || isExplicitlyDisconnected) {
            return;
        }
        isExplicitlyDisconnected = false;

        String baseUrl = BuildConfig.BASE_URL;
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        String wsUrl = baseUrl.replace("https://", "wss://").replace("http://", "ws://")
                + "/realtime/v1/websocket?apikey=" + BuildConfig.SUPABASE_KEY + "&vsn=1.0.0";

        Log.d(TAG, "Connecting Realtime WebSocket for examId: " + examId);

        Request request = new Request.Builder()
                .url(wsUrl)
                .build();

        webSocket = okHttpClient.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket ws, Response response) {
                Log.d(TAG, "WebSocket connected successfully");
                sendJoinTopic(ws);
                startHeartbeat();
            }

            @Override
            public void onMessage(WebSocket ws, String text) {
                Log.d(TAG, "WebSocket message received");
                try {
                    JSONObject json = new JSONObject(text);
                    String event = json.optString("event");
                    
                    if ("phx_reply".equals(event)) {
                        JSONObject payload = json.optJSONObject("payload");
                        if (payload != null && "ok".equals(payload.optString("status"))) {
                            setConnectedState(true);
                        }
                    } else if ("postgres_changes".equals(event)) {
                        Log.d(TAG, "Postgres change detected on room_participants!");
                        mainHandler.post(() -> {
                            if (listener != null) listener.onParticipantsChanged();
                        });
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing realtime message", e);
                }
            }

            @Override
            public void onClosing(WebSocket ws, int code, String reason) {
                Log.d(TAG, "WebSocket closing: " + reason);
                setConnectedState(false);
            }

            @Override
            public void onClosed(WebSocket ws, int code, String reason) {
                Log.d(TAG, "WebSocket closed: " + reason);
                cleanup();
                setConnectedState(false);
                scheduleReconnect();
            }

            @Override
            public void onFailure(WebSocket ws, Throwable t, Response response) {
                Log.e(TAG, "WebSocket failure: " + t.getMessage());
                cleanup();
                setConnectedState(false);
                scheduleReconnect();
            }
        });
    }

    private void sendJoinTopic(WebSocket ws) {
        try {
            JSONObject filterObj = new JSONObject();
            filterObj.put("event", "*");
            filterObj.put("schema", "public");
            filterObj.put("table", "room_participants");
            filterObj.put("filter", "exam_id=eq." + examId);

            JSONArray postgresChanges = new JSONArray();
            postgresChanges.put(filterObj);

            JSONObject configObj = new JSONObject();
            configObj.put("postgres_changes", postgresChanges);

            JSONObject payloadObj = new JSONObject();
            payloadObj.put("config", configObj);

            JSONObject joinJson = new JSONObject();
            joinJson.put("topic", "realtime:public:room_participants");
            joinJson.put("event", "phx_join");
            joinJson.put("payload", payloadObj);
            joinJson.put("ref", String.valueOf(refCounter++));

            ws.send(joinJson.toString());
            Log.d(TAG, "Sent phx_join for topic realtime:public:room_participants");
        } catch (Exception e) {
            Log.e(TAG, "Error creating join payload", e);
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
                        Log.d(TAG, "Sent heartbeat");
                    } catch (Exception e) {
                        Log.e(TAG, "Heartbeat send error", e);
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

    private synchronized void setConnectedState(boolean connected) {
        this.isConnected = connected;
        mainHandler.post(() -> {
            if (listener != null) listener.onConnectionStateChanged(connected);
        });
    }

    private synchronized void scheduleReconnect() {
        if (isExplicitlyDisconnected) return;
        if (reconnectRunnable != null) {
            backgroundHandler.removeCallbacks(reconnectRunnable);
        }
        reconnectRunnable = () -> {
            webSocket = null;
            connect();
        };
        backgroundHandler.postDelayed(reconnectRunnable, 4000);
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

    public synchronized void disconnect() {
        isExplicitlyDisconnected = true;
        if (reconnectRunnable != null) {
            backgroundHandler.removeCallbacks(reconnectRunnable);
            reconnectRunnable = null;
        }
        cleanup();
        setConnectedState(false);
        Log.d(TAG, "Disconnected Realtime WebSocket");
    }

    public boolean isConnected() {
        return isConnected;
    }
}
