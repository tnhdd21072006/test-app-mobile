package com.example.azotamini.core.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.azotamini.core.databinding.CoreActivityRegisterBinding;
import com.example.azotamini.core.model.auth.AuthResponse;
import com.example.azotamini.core.model.auth.SignUpRequest;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseAuthApi;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {
    private CoreActivityRegisterBinding binding;
    private SupabaseAuthApi apiService;
    private String selectedRole = "STUDENT";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = CoreActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        apiService = RetrofitClient.getInstance(this).getAuthApi();

        if (getIntent().hasExtra("EXTRA_SELECTED_ROLE")) {
            selectedRole = getIntent().getStringExtra("EXTRA_SELECTED_ROLE");
        }

        binding.tvRegisterTitle.setText(selectedRole.equals("TEACHER") ? "Đăng ký Giáo viên" : "Đăng ký Sinh viên");

        binding.tvLogin.setOnClickListener(v -> {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra("EXTRA_SELECTED_ROLE", selectedRole);
            startActivity(intent);
            finish();
        });

        binding.btnRegister.setOnClickListener(v -> performRegister());
    }

    private void performRegister() {
        String name = binding.etName.getText().toString().trim();
        String email = binding.etEmail.getText().toString().trim();
        String password = binding.etPassword.getText().toString().trim();
        String confirmPassword = binding.etConfirmPassword.getText().toString().trim();

        if (TextUtils.isEmpty(name) || TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!password.equals(confirmPassword)) {
            Toast.makeText(this, "Mật khẩu xác nhận không khớp", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnRegister.setEnabled(false);
        binding.pbLoading.setVisibility(View.VISIBLE);

        SignUpRequest request = new SignUpRequest(email, password, name, selectedRole);
        apiService.signUp(request).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                binding.btnRegister.setEnabled(true);
                binding.pbLoading.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    Toast.makeText(RegisterActivity.this, "Đăng ký thành công, vui lòng đăng nhập", Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(RegisterActivity.this, LoginActivity.class);
                    intent.putExtra("EXTRA_SELECTED_ROLE", selectedRole);
                    startActivity(intent);
                    finish();
                } else {
                    Toast.makeText(RegisterActivity.this, "Đăng ký thất bại: " + response.message(), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable t) {
                binding.btnRegister.setEnabled(true);
                binding.pbLoading.setVisibility(View.GONE);
                Toast.makeText(RegisterActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
