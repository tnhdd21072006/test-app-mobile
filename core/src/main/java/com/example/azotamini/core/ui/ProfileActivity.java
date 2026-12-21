package com.example.azotamini.core.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.azotamini.core.BuildConfig;
import com.example.azotamini.core.databinding.CoreActivityProfileBinding;
import com.example.azotamini.core.model.UserProfile;
import com.example.azotamini.core.model.auth.AuthResponse;
import com.example.azotamini.core.model.auth.LoginRequest;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseAuthApi;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.utils.AvatarLoader;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileActivity extends AppCompatActivity {
    private CoreActivityProfileBinding binding;
    private SessionManager sessionManager;
    private String userId;
    private String userEmail;
    private String currentAvatarUrl;
    private byte[] pendingAvatarBytes;
    private boolean isAvatarRemoved = false;
    private boolean isSavingProfile = false;
    private boolean isChangingPassword = false;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMediaLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    processSelectedImage(uri);
                }
            });

    private final ActivityResultLauncher<String> getContentLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    processSelectedImage(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = CoreActivityProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        WindowInsetsControllerCompat insetsController = new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        insetsController.setAppearanceLightStatusBars(false);

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootView, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.llHeader.setPadding(
                    binding.llHeader.getPaddingLeft(),
                    systemBars.top + (int) (12 * getResources().getDisplayMetrics().density),
                    binding.llHeader.getPaddingRight(),
                    binding.llHeader.getPaddingBottom()
            );
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
            return insets;
        });

        sessionManager = new SessionManager(this);
        userId = sessionManager.getUserId();
        userEmail = sessionManager.getEmail();
        String cachedName = sessionManager.getFullName();
        currentAvatarUrl = sessionManager.getAvatarUrl();

        binding.etEmail.setText(userEmail != null ? userEmail : "");
        binding.etFullName.setText(cachedName != null ? cachedName : "");

        AvatarLoader.loadAvatar(binding.ivAvatar, binding.tvAvatarFallback, currentAvatarUrl, cachedName);
        if (currentAvatarUrl != null && !currentAvatarUrl.trim().isEmpty()) {
            binding.tvRemoveAvatar.setVisibility(View.VISIBLE);
        } else {
            binding.tvRemoveAvatar.setVisibility(View.GONE);
        }

        binding.btnBack.setOnClickListener(v -> finish());
        binding.flAvatarContainer.setOnClickListener(v -> openImagePicker());
        binding.tvBtnChangeAvatar.setOnClickListener(v -> openImagePicker());
        binding.tvRemoveAvatar.setOnClickListener(v -> removeAvatar());
        binding.btnSaveProfile.setOnClickListener(v -> saveProfileInfo());
        binding.btnChangePassword.setOnClickListener(v -> changePassword());

        fetchProfileFromNetwork();
    }

    private void openImagePicker() {
        try {
            if (ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(this)) {
                pickMediaLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build());
            } else {
                getContentLauncher.launch("image/*");
            }
        } catch (Exception e) {
            getContentLauncher.launch("image/*");
        }
    }

    private void processSelectedImage(Uri uri) {
        new Thread(() -> {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) return;
                Bitmap original = BitmapFactory.decodeStream(is);
                if (original == null) return;

                int rotationAngle = 0;
                try (InputStream exifIs = getContentResolver().openInputStream(uri)) {
                    if (exifIs != null) {
                        android.media.ExifInterface exif = new android.media.ExifInterface(exifIs);
                        int orientation = exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL);
                        if (orientation == android.media.ExifInterface.ORIENTATION_ROTATE_90) rotationAngle = 90;
                        else if (orientation == android.media.ExifInterface.ORIENTATION_ROTATE_180) rotationAngle = 180;
                        else if (orientation == android.media.ExifInterface.ORIENTATION_ROTATE_270) rotationAngle = 270;
                    }
                } catch (Exception ignored) {}

                if (rotationAngle != 0) {
                    Matrix matrix = new Matrix();
                    matrix.postRotate(rotationAngle);
                    original = Bitmap.createBitmap(original, 0, 0, original.getWidth(), original.getHeight(), matrix, true);
                }

                int width = original.getWidth();
                int height = original.getHeight();
                float scale = 1.0f;
                if (width > 512 || height > 512) {
                    scale = 512.0f / Math.max(width, height);
                }
                int newW = Math.round(width * scale);
                int newH = Math.round(height * scale);
                Bitmap scaled = Bitmap.createScaledBitmap(original, newW, newH, true);

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos);
                byte[] jpegBytes = baos.toByteArray();

                Bitmap circular = AvatarLoader.getCircularBitmap(scaled);

                runOnUiThread(() -> {
                    pendingAvatarBytes = jpegBytes;
                    isAvatarRemoved = false;
                    binding.ivAvatar.setImageBitmap(circular);
                    binding.ivAvatar.setVisibility(View.VISIBLE);
                    binding.tvAvatarFallback.setVisibility(View.GONE);
                    binding.tvRemoveAvatar.setVisibility(View.VISIBLE);
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(ProfileActivity.this, "Không thể đọc hình ảnh", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void fetchProfileFromNetwork() {
        if (userId == null || userId.isEmpty()) return;
        SupabaseRestApi api = RetrofitClient.getInstance(this).getRestApi();
        api.getProfile("eq." + userId).enqueue(new Callback<List<UserProfile>>() {
            @Override
            public void onResponse(Call<List<UserProfile>> call, Response<List<UserProfile>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    UserProfile profile = response.body().get(0);
                    if (profile.fullName != null) {
                        binding.etFullName.setText(profile.fullName);
                    }
                    if (profile.email != null) {
                        binding.etEmail.setText(profile.email);
                        userEmail = profile.email;
                    }
                    currentAvatarUrl = profile.avatarUrl;
                    if (pendingAvatarBytes == null && !isAvatarRemoved) {
                        AvatarLoader.loadAvatar(binding.ivAvatar, binding.tvAvatarFallback, currentAvatarUrl, profile.fullName);
                        if (currentAvatarUrl != null && !currentAvatarUrl.trim().isEmpty()) {
                            binding.tvRemoveAvatar.setVisibility(View.VISIBLE);
                        } else {
                            binding.tvRemoveAvatar.setVisibility(View.GONE);
                        }
                    }
                    sessionManager.updateProfileInfo(profile.fullName, profile.avatarUrl);
                }
            }

            @Override
            public void onFailure(Call<List<UserProfile>> call, Throwable t) {}
        });
    }

    private void removeAvatar() {
        isAvatarRemoved = true;
        pendingAvatarBytes = null;
        binding.ivAvatar.setVisibility(View.GONE);
        binding.tvAvatarFallback.setVisibility(View.VISIBLE);
        binding.tvRemoveAvatar.setVisibility(View.GONE);
        String fullName = binding.etFullName.getText() != null ? binding.etFullName.getText().toString() : "";
        AvatarLoader.loadAvatar(null, binding.tvAvatarFallback, null, fullName);
    }

    private void saveProfileInfo() {
        if (isSavingProfile) return;
        String newFullName = binding.etFullName.getText() != null ? binding.etFullName.getText().toString().trim() : "";
        if (newFullName.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập họ và tên", Toast.LENGTH_SHORT).show();
            return;
        }

        setSaveProfileLoading(true);

        new Thread(() -> {
            try {
                String avatarUrlToSave = currentAvatarUrl;
                SupabaseRestApi api = RetrofitClient.getInstance(ProfileActivity.this).getRestApi();

                if (isAvatarRemoved) {
                    avatarUrlToSave = null;
                } else if (pendingAvatarBytes != null) {
                    RequestBody requestBody = RequestBody.create(MediaType.parse("image/jpeg"), pendingAvatarBytes);
                    Response<ResponseBody> uploadResp = api.uploadAvatar(userId, requestBody).execute();
                    if (uploadResp.isSuccessful()) {
                        avatarUrlToSave = BuildConfig.BASE_URL + "storage/v1/object/public/avatars/" + userId + "/avatar.jpg?t=" + System.currentTimeMillis();
                    } else {
                        runOnUiThread(() -> {
                            setSaveProfileLoading(false);
                            Toast.makeText(ProfileActivity.this, "Lỗi tải ảnh đại diện lên máy chủ", Toast.LENGTH_SHORT).show();
                        });
                        return;
                    }
                }

                Map<String, Object> body = new HashMap<>();
                body.put("full_name", newFullName);
                body.put("avatar_url", avatarUrlToSave);

                Response<Void> patchResp = api.updateProfileMap("eq." + userId, body).execute();
                if (patchResp.isSuccessful()) {
                    try {
                        Map<String, Object> authData = new HashMap<>();
                        Map<String, Object> metaData = new HashMap<>();
                        metaData.put("full_name", newFullName);
                        authData.put("data", metaData);
                        api.updateAuthUser(authData).execute();
                    } catch (Exception ignored) {}

                    String finalAvatarUrl = avatarUrlToSave;
                    currentAvatarUrl = finalAvatarUrl;
                    pendingAvatarBytes = null;
                    isAvatarRemoved = false;
                    sessionManager.updateProfileInfo(newFullName, finalAvatarUrl);

                    runOnUiThread(() -> {
                        setSaveProfileLoading(false);
                        Toast.makeText(ProfileActivity.this, "Cập nhật thông tin thành công", Toast.LENGTH_SHORT).show();
                    });
                } else {
                    runOnUiThread(() -> {
                        setSaveProfileLoading(false);
                        Toast.makeText(ProfileActivity.this, "Lỗi cập nhật hồ sơ (" + patchResp.code() + ")", Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setSaveProfileLoading(false);
                    Toast.makeText(ProfileActivity.this, "Lỗi kết nối mạng", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void changePassword() {
        if (isChangingPassword) return;

        String currentPass = binding.etCurrentPassword.getText() != null ? binding.etCurrentPassword.getText().toString().trim() : "";
        String newPass = binding.etNewPassword.getText() != null ? binding.etNewPassword.getText().toString().trim() : "";
        String confirmPass = binding.etConfirmPassword.getText() != null ? binding.etConfirmPassword.getText().toString().trim() : "";

        if (currentPass.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ các ô mật khẩu", Toast.LENGTH_SHORT).show();
            return;
        }

        if (newPass.length() < 6) {
            Toast.makeText(this, "Mật khẩu mới phải có ít nhất 6 ký tự", Toast.LENGTH_SHORT).show();
            return;
        }

        if (newPass.getBytes(StandardCharsets.UTF_8).length > 72) {
            Toast.makeText(this, "Mật khẩu mới vượt quá giới hạn 72 byte", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!newPass.equals(confirmPass)) {
            Toast.makeText(this, "Xác nhận mật khẩu mới không trùng khớp", Toast.LENGTH_SHORT).show();
            return;
        }

        if (newPass.equals(currentPass)) {
            Toast.makeText(this, "Mật khẩu mới phải khác mật khẩu hiện tại", Toast.LENGTH_SHORT).show();
            return;
        }

        String emailToUse = userEmail != null ? userEmail : sessionManager.getEmail();
        if (emailToUse == null || emailToUse.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy email đăng nhập", Toast.LENGTH_SHORT).show();
            return;
        }

        setChangePasswordLoading(true);

        new Thread(() -> {
            try {
                SupabaseAuthApi authApi = RetrofitClient.getInstance(ProfileActivity.this).getAuthApi();
                LoginRequest loginReq = new LoginRequest(emailToUse, currentPass);
                Response<AuthResponse> loginResp = authApi.login("password", loginReq).execute();

                if (!loginResp.isSuccessful()) {
                    runOnUiThread(() -> {
                        setChangePasswordLoading(false);
                        Toast.makeText(ProfileActivity.this, "Mật khẩu hiện tại không chính xác", Toast.LENGTH_LONG).show();
                    });
                    return;
                }

                SupabaseRestApi restApi = RetrofitClient.getInstance(ProfileActivity.this).getRestApi();
                Map<String, Object> pwdBody = new HashMap<>();
                pwdBody.put("password", newPass);

                Response<AuthResponse> updateResp = restApi.updateAuthUser(pwdBody).execute();

                if (updateResp.isSuccessful()) {
                    AuthResponse authBody = updateResp.body();
                    if (authBody != null && authBody.accessToken != null && !authBody.accessToken.isEmpty()) {
                        sessionManager.updateTokens(authBody.accessToken, authBody.refreshToken);
                    } else if (loginResp.body() != null && loginResp.body().accessToken != null) {
                        sessionManager.updateTokens(loginResp.body().accessToken, loginResp.body().refreshToken);
                    }

                    runOnUiThread(() -> {
                        setChangePasswordLoading(false);
                        binding.etCurrentPassword.setText("");
                        binding.etNewPassword.setText("");
                        binding.etConfirmPassword.setText("");

                        View view = getCurrentFocus();
                        if (view != null) {
                            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                            if (imm != null) imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
                        }

                        Toast.makeText(ProfileActivity.this, "Đổi mật khẩu thành công", Toast.LENGTH_LONG).show();
                    });
                } else {
                    runOnUiThread(() -> {
                        setChangePasswordLoading(false);
                        Toast.makeText(ProfileActivity.this, "Lỗi đổi mật khẩu (" + updateResp.code() + ")", Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setChangePasswordLoading(false);
                    Toast.makeText(ProfileActivity.this, "Lỗi kết nối mạng", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void setSaveProfileLoading(boolean loading) {
        isSavingProfile = loading;
        binding.btnSaveProfile.setEnabled(!loading);
        binding.tvSaveProfileBtn.setVisibility(loading ? View.GONE : View.VISIBLE);
        binding.pbSaveProfile.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void setChangePasswordLoading(boolean loading) {
        isChangingPassword = loading;
        binding.btnChangePassword.setEnabled(!loading);
        binding.tvChangePasswordBtn.setVisibility(loading ? View.GONE : View.VISIBLE);
        binding.pbChangePassword.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
