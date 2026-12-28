package com.example.azotamini.core.session;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Quản lý phiên làm việc cục bộ của người dùng sử dụng SharedPreferences.
 * Lưu trữ token xác thực, thông tin hồ sơ (ID, email, họ tên, vai trò, avatar) và ID phiên thiết bị đang hoạt động.
 */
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

    /** Khởi tạo SessionManager với Context của ứng dụng */
    public SessionManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /** Lưu phiên đăng nhập người dùng cơ bản */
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

    /** Lưu phiên đăng nhập người dùng bao gồm link ảnh đại diện */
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

    /** Cập nhật thông tin hồ sơ người dùng (họ tên và avatar) */
    public void updateProfileInfo(String fullName, String avatarUrl) {
        prefs.edit()
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_AVATAR_URL, avatarUrl)
            .apply();
    }

    /** Lưu ID phiên đăng nhập hoạt động trên thiết bị (dùng cho Single Session Guard) */
    public void saveActiveSessionId(String activeSessionId) {
        prefs.edit()
            .putString(KEY_ACTIVE_SESSION_ID, activeSessionId)
            .apply();
    }

    /** Cập nhật Access Token và Refresh Token mới */
    public void updateTokens(String accessToken, String refreshToken) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .apply();
    }

    /** Lấy Access Token hiện tại */
    public String getAccessToken() { return prefs.getString(KEY_ACCESS_TOKEN, null); }

    /** Lấy Refresh Token hiện tại */
    public String getRefreshToken() { return prefs.getString(KEY_REFRESH_TOKEN, null); }

    /** Lấy ID người dùng */
    public String getUserId() { return prefs.getString(KEY_USER_ID, null); }

    /** Lấy họ tên người dùng */
    public String getFullName() { return prefs.getString(KEY_FULL_NAME, null); }

    /** Lấy email người dùng */
    public String getEmail() { return prefs.getString(KEY_EMAIL, null); }

    /** Lấy vai trò người dùng (TEACHER / STUDENT) */
    public String getRole() { return prefs.getString(KEY_ROLE, null); }

    /** Lấy URL ảnh đại diện */
    public String getAvatarUrl() { return prefs.getString(KEY_AVATAR_URL, null); }

    /** Lấy ID phiên đăng nhập hoạt động hiện tại */
    public String getActiveSessionId() { return prefs.getString(KEY_ACTIVE_SESSION_ID, null); }

    /** Kiểm tra xem người dùng đã đăng nhập chưa */
    public boolean isLoggedIn() {
        return getAccessToken() != null && !getAccessToken().isEmpty();
    }

    /** Kiểm tra xem tài khoản có phải là giáo viên không */
    public boolean isTeacher() {
        return "TEACHER".equals(getRole());
    }

    /** Xóa toàn bộ thông tin phiên khi đăng xuất */
    public void clearSession() {
        prefs.edit().clear().apply();
    }
}
