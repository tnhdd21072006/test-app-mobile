package com.example.azotamini.core.session;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {
    private static final String PREF_NAME = "azotamini_session";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_ROLE = "role";
    private static final String KEY_AVATAR_URL = "avatar_url";
    private static final String KEY_ACTIVE_SESSION_ID = "active_session_id";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveSession(String accessToken, String refreshToken, String userId, String fullName, String email, String role) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_EMAIL, email)
            .putString(KEY_ROLE, role)
            .apply();
    }

    public void saveSession(String accessToken, String refreshToken, String userId, String fullName, String email, String role, String avatarUrl) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_EMAIL, email)
            .putString(KEY_ROLE, role)
            .putString(KEY_AVATAR_URL, avatarUrl)
            .apply();
    }

    public void updateProfileInfo(String fullName, String avatarUrl) {
        prefs.edit()
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_AVATAR_URL, avatarUrl)
            .apply();
    }

    public void saveActiveSessionId(String activeSessionId) {
        prefs.edit()
            .putString(KEY_ACTIVE_SESSION_ID, activeSessionId)
            .apply();
    }

    public void updateTokens(String accessToken, String refreshToken) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .apply();
    }

    public String getAccessToken() { return prefs.getString(KEY_ACCESS_TOKEN, null); }
    public String getRefreshToken() { return prefs.getString(KEY_REFRESH_TOKEN, null); }
    public String getUserId() { return prefs.getString(KEY_USER_ID, null); }
    public String getFullName() { return prefs.getString(KEY_FULL_NAME, null); }
    public String getEmail() { return prefs.getString(KEY_EMAIL, null); }
    public String getRole() { return prefs.getString(KEY_ROLE, null); }
    public String getAvatarUrl() { return prefs.getString(KEY_AVATAR_URL, null); }
    public String getActiveSessionId() { return prefs.getString(KEY_ACTIVE_SESSION_ID, null); }

    public boolean isLoggedIn() {
        return getAccessToken() != null && !getAccessToken().isEmpty();
    }

    public boolean isTeacher() {
        return "TEACHER".equals(getRole());
    }

    public void clearSession() {
        prefs.edit().clear().apply();
    }
}
