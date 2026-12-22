package com.example.azotamini.core.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.azotamini.core.databinding.CoreActivityLoginBinding;
import com.example.azotamini.core.model.UserSession;
import com.example.azotamini.core.model.auth.AuthResponse;
import com.example.azotamini.core.model.auth.LoginRequest;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseAuthApi;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.session.SingleSessionGuard;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {
    private CoreActivityLoginBinding binding;
    private SupabaseAuthApi apiService;
    private SessionManager sessionManager;
    private String selectedRole = "STUDENT";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = CoreActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        apiService = RetrofitClient.getInstance(this).getAuthApi();
        sessionManager = new SessionManager(this);

        if (getIntent().hasExtra("EXTRA_SELECTED_ROLE")) {
            selectedRole = getIntent().getStringExtra("EXTRA_SELECTED_ROLE");
        }

        binding.tvLoginTitle.setText(selectedRole.equals("TEACHER") ? "Đăng nhập Giáo viên" : "Đăng nhập Sinh viên");

        binding.btnBackRole.setOnClickListener(v -> {
            hideKeyboard();
            Intent intent = new Intent(this, RoleSelectActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        binding.tvRegister.setOnClickListener(v -> {
            Intent intent = new Intent(this, RegisterActivity.class);
            intent.putExtra("EXTRA_SELECTED_ROLE", selectedRole);
            startActivity(intent);
            finish();
        });

        ActivityResultLauncher<Intent> recovery = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        binding.etEmail.setText(result.getData().getStringExtra(ForgotPasswordActivity.EXTRA_EMAIL));
                        binding.etPassword.setText("");
                        binding.etPassword.requestFocus();
                    }
                });
        binding.btnForgotPassword.setOnClickListener(v -> {
            if (!binding.btnLogin.isEnabled()) return;
            hideKeyboard();
            Intent intent = new Intent(this, ForgotPasswordActivity.class);
            intent.putExtra(ForgotPasswordActivity.EXTRA_EMAIL, binding.etEmail.getText().toString().trim());
            recovery.launch(intent);
        });

        binding.btnLogin.setOnClickListener(v -> performLogin());
    }

    private void performLogin() {
        String email = binding.etEmail.getText().toString().trim();
        String password = binding.etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnLogin.setEnabled(false);
        binding.pbLoading.setVisibility(View.VISIBLE);

        LoginRequest request = new LoginRequest(email, password);
        apiService.login("password", request).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponse authResponse = response.body();
                    String role = authResponse.user.userMetadata.role;
                    if (!selectedRole.equals(role)) {
                        binding.btnLogin.setEnabled(true);
                        binding.pbLoading.setVisibility(View.GONE);
                        Toast.makeText(LoginActivity.this, "Tài khoản không thuộc vai trò " + (selectedRole.equals("TEACHER") ? "Giáo viên" : "Sinh viên"), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    sessionManager.saveSession(
                            authResponse.accessToken,
                            authResponse.refreshToken,
                            authResponse.user.id,
                            authResponse.user.userMetadata.fullName,
                            authResponse.user.email,
                            role
                    );

                    String newSessionId = UUID.randomUUID().toString();
                    Map<String, Object> sessionData = new HashMap<>();
                    sessionData.put("user_id", authResponse.user.id);
                    sessionData.put("active_session_id", newSessionId);
                    sessionData.put("device_label", SingleSessionGuard.getDeviceLabel());
                    sessionData.put("updated_at", DateTimeUtils.nowUtcIso());

                    SupabaseRestApi restApi = RetrofitClient.getInstance(LoginActivity.this).getRestApi();
                    restApi.upsertUserSession("user_id", sessionData).enqueue(new Callback<List<UserSession>>() {
                        @Override
                        public void onResponse(Call<List<UserSession>> callSession, Response<List<UserSession>> responseSession) {
                            binding.btnLogin.setEnabled(true);
                            binding.pbLoading.setVisibility(View.GONE);

                            if (responseSession.isSuccessful() && responseSession.body() != null) {
                                sessionManager.saveActiveSessionId(newSessionId);
                                Toast.makeText(LoginActivity.this, "Đăng nhập thành công", Toast.LENGTH_SHORT).show();
                                navigateNext();
                            } else {
                                sessionManager.clearSession();
                                String error = "";
                                try {
                                    if (responseSession.errorBody() != null) {
                                        error = responseSession.errorBody().string();
                                    }
                                } catch (Exception ignored) {}

                                new MaterialAlertDialogBuilder(LoginActivity.this)
                                        .setTitle("Lỗi khởi tạo phiên đăng nhập")
                                        .setMessage("Mã lỗi: " + responseSession.code() + "\n" + error)
                                        .setPositiveButton("Đóng", null)
                                        .show();
                            }
                        }

                        @Override
                        public void onFailure(Call<List<UserSession>> callSession, Throwable t) {
                            sessionManager.clearSession();
                            binding.btnLogin.setEnabled(true);
                            binding.pbLoading.setVisibility(View.GONE);
                            Toast.makeText(LoginActivity.this, "Lỗi khởi tạo phiên đăng nhập: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    binding.btnLogin.setEnabled(true);
                    binding.pbLoading.setVisibility(View.GONE);
                    Toast.makeText(LoginActivity.this, "Đăng nhập thất bại: " + response.message(), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable t) {
                binding.btnLogin.setEnabled(true);
                binding.pbLoading.setVisibility(View.GONE);
                Toast.makeText(LoginActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void navigateNext() {
        if (selectedRole.equals("TEACHER")) {
            try {
                startActivity(new Intent(this, Class.forName("com.example.azotamini.teacher.teacher.TeacherDashboardActivity")));
            } catch (ClassNotFoundException e) {
                e.printStackTrace();
            }
        } else {
            try {
                startActivity(new Intent(this, Class.forName("com.example.azotamini.student.StudentHomeActivity")));
            } catch (ClassNotFoundException e) {
                e.printStackTrace();
            }
        }
        finishAffinity();
    }

    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }
}
