package com.example.azotamini.core.auth;

import android.app.Activity;
import android.content.Intent;

import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.session.SingleSessionGuard;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LogoutHelper {
    public static void showLogoutDialog(Activity activity, SessionManager sessionManager, SingleSessionGuard singleSessionGuard) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle("Xác nhận đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất không?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    performLogout(activity, sessionManager, singleSessionGuard);
                })
                .show();
    }

    public static void showLogoutDialog(Activity activity, SessionManager sessionManager) {
        showLogoutDialog(activity, sessionManager, null);
    }

    public static void performLogout(Activity activity, SessionManager sessionManager, SingleSessionGuard singleSessionGuard) {
        if (singleSessionGuard != null) {
            singleSessionGuard.stop();
        }

        String userId = sessionManager.getUserId();
        String activeSessionId = sessionManager.getActiveSessionId();

        if (userId != null && activeSessionId != null) {
            RetrofitClient.getInstance(activity).getRestApi()
                    .deleteUserSession("eq." + userId, "eq." + activeSessionId)
                    .enqueue(new Callback<ResponseBody>() {
                        @Override
                        public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                            completeLogout(activity, sessionManager);
                        }

                        @Override
                        public void onFailure(Call<ResponseBody> call, Throwable t) {
                            completeLogout(activity, sessionManager);
                        }
                    });
        } else {
            completeLogout(activity, sessionManager);
        }
    }

    private static void completeLogout(Activity activity, SessionManager sessionManager) {
        sessionManager.clearSession();
        Intent intent = new Intent(activity, RoleSelectActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}
