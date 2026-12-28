package com.example.azotamini.student;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.azotamini.core.auth.LogoutHelper;
import com.example.azotamini.core.model.Exam;
import com.example.azotamini.core.model.ExamRoom;
import com.example.azotamini.core.model.RoomParticipant;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.session.ExamDraftStore;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.session.SingleSessionGuard;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.core.utils.ListSortHelper;
import com.example.azotamini.core.utils.ListSortHelper.SortDirection;
import com.example.azotamini.core.utils.ListSortHelper.SortField;
import com.example.azotamini.student.databinding.StudentActivityHomeBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình chính dành cho Sinh viên (Student Home Activity).
 * Cho phép sinh viên nhập mã phòng thi hoặc quét mã QR để vào phòng thi,
 * xem lịch sử các bài thi đã nộp, sắp xếp lịch sử và quản lý thông tin tài khoản.
 */
public class StudentHomeActivity extends AppCompatActivity {
    private StudentActivityHomeBinding binding;
    private SessionManager sessionManager;
    private SingleSessionGuard sessionGuard;
    private StudentHistoryAdapter adapter;
    private List<Submission> historyList = new ArrayList<>();
    private final androidx.activity.result.ActivityResultLauncher<String> chooseQrImage = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.GetContent(), this::decodeQrImage);
    
    /** Quản lý tab hiện tại: 0 = Trang chủ, 1 = Lịch sử làm bài */
    private int currentTab = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        
        binding = StudentActivityHomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        
        new androidx.core.view.WindowInsetsControllerCompat(getWindow(), binding.getRoot()).setAppearanceLightStatusBars(false);
        
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            androidx.core.graphics.Insets systemBars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            int topPadding = systemBars.top + (int)(12 * getResources().getDisplayMetrics().density);
            binding.layoutHeaderRow.setPadding(
                    binding.layoutHeaderRow.getPaddingLeft(),
                    topPadding,
                    binding.layoutHeaderRow.getPaddingRight(),
                    binding.layoutHeaderRow.getPaddingBottom()
            );
            
            int bottomPadding = systemBars.bottom + (int)(24 * getResources().getDisplayMetrics().density);
            binding.scrollView.setPadding(
                    binding.scrollView.getPaddingLeft(),
                    binding.scrollView.getPaddingTop(),
                    binding.scrollView.getPaddingRight(),
                    bottomPadding
            );
            return insets;
        });

        sessionManager = new SessionManager(this);

        binding.cardAvatar.setOnClickListener(v -> startActivity(new Intent(this, com.example.azotamini.core.ui.ProfileActivity.class)));
        binding.btnLogout.setOnClickListener(v -> confirmLogout());

        binding.btnJoinRoom.setOnClickListener(v -> joinRoom());
        binding.btnScanRoom.setOnClickListener(v -> scanRoomQr());

        adapter = new StudentHistoryAdapter(historyList, s -> {
            Intent intent = new Intent(this, StudentSubmissionDetailActivity.class);
            intent.putExtra("SUBMISSION_ID", s.id);
            intent.putExtra("submission_id", s.id);
            intent.putExtra("EXAM_ID", s.examId);
            intent.putExtra("exam_id", s.examId);
            intent.putExtra("SCORE", s.score != null ? s.score : 0.0);
            intent.putExtra("score", s.score != null ? s.score : 0.0);
            intent.putExtra("TOTAL_CORRECT", s.totalCorrect != null ? s.totalCorrect : 0);
            intent.putExtra("total_correct", s.totalCorrect != null ? s.totalCorrect : 0);
            intent.putExtra("TOTAL_QUESTIONS", s.totalQuestions != null ? s.totalQuestions : 0);
            intent.putExtra("total_questions", s.totalQuestions != null ? s.totalQuestions : 0);
            intent.putExtra("LEAVE_COUNT", s.leaveCount != null ? s.leaveCount : 0);
            intent.putExtra("leave_count", s.leaveCount != null ? s.leaveCount : 0);
            intent.putExtra("STARTED_AT", s.startedAt);
            intent.putExtra("started_at", s.startedAt);
            intent.putExtra("EXTRA_STARTED_AT", s.startedAt);
            intent.putExtra("SUBMITTED_AT", s.submittedAt);
            intent.putExtra("submitted_at", s.submittedAt);
            intent.putExtra("EXTRA_SUBMITTED_AT", s.submittedAt);
            if (s.examTitleSnapshot != null && !s.examTitleSnapshot.trim().isEmpty()) {
                intent.putExtra("EXAM_TITLE", s.examTitleSnapshot);
                intent.putExtra("exam_title", s.examTitleSnapshot);
            } else if (s.exam != null) {
                intent.putExtra("EXAM_TITLE", s.exam.title);
                intent.putExtra("exam_title", s.exam.title);
            }
            if (s.allowReviewSnapshot != null) {
                intent.putExtra("ALLOW_VIEW_ANSWERS", s.allowReviewSnapshot);
            } else if (s.exam != null) {
                intent.putExtra("ALLOW_VIEW_ANSWERS", s.exam.allowViewAnswers);
            }
            startActivity(intent);
        });
        binding.rvHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvHistory.setAdapter(adapter);

        binding.studentSortBar.setShowScoreOption(true);
        binding.studentSortBar.setOnSortChangeListener((field, direction) -> applySort());

        binding.swipeRefresh.setOnRefreshListener(this::loadHistory);
        
        binding.btnQuickCode.setOnClickListener(v -> {
            switchTab(0);
            binding.etRoomCode.requestFocus();
        });
        
        binding.btnQuickHistory.setOnClickListener(v -> switchTab(1));
        
        // Seasonal header logic
        binding.ivSeasonalOverlay.setVisibility(com.example.azotamini.core.ui.UiThemeConfig.ENABLE_SEASONAL_HEADER ? View.VISIBLE : View.GONE);
        binding.tvGreeting.setText(com.example.azotamini.core.ui.UiThemeConfig.ENABLE_SEASONAL_HEADER ? "Chào mừng mùa lễ hội," : "Xin chào,");

        switchTab(0);
    }
    
    private void switchTab(int tabIndex) {
        currentTab = tabIndex;
        
        binding.cardQuickCode.setStrokeWidth(0);
        binding.cardQuickHistory.setStrokeWidth(0);
        binding.tvQuickCode.setTypeface(null, android.graphics.Typeface.NORMAL);
        binding.tvQuickHistory.setTypeface(null, android.graphics.Typeface.NORMAL);
        binding.tvQuickCode.setTextColor(android.graphics.Color.parseColor("#475569"));
        binding.tvQuickHistory.setTextColor(android.graphics.Color.parseColor("#475569"));
        
        int strokePx = (int) (1.5f * getResources().getDisplayMetrics().density);

        if (tabIndex == 0) { // Home
            binding.cardQuickCode.setStrokeWidth(strokePx);
            binding.cardQuickCode.setStrokeColor(android.graphics.Color.parseColor("#263F9E"));
            binding.tvQuickCode.setTextColor(android.graphics.Color.parseColor("#263F9E"));
            binding.tvQuickCode.setTypeface(null, android.graphics.Typeface.BOLD);
            
            binding.tvListTitle.setText("Nhập mã phòng");
            binding.studentSortBar.setVisibility(View.GONE);
            binding.llJoinRoomContainer.setVisibility(View.VISIBLE);
            binding.rvHistory.setVisibility(View.GONE);
            binding.llEmpty.setVisibility(View.GONE);
        } else { // History
            binding.cardQuickHistory.setStrokeWidth(strokePx);
            binding.cardQuickHistory.setStrokeColor(android.graphics.Color.parseColor("#15803D"));
            binding.tvQuickHistory.setTextColor(android.graphics.Color.parseColor("#15803D"));
            binding.tvQuickHistory.setTypeface(null, android.graphics.Typeface.BOLD);
            
            binding.tvListTitle.setText("Lịch sử bài đã làm");
            binding.studentSortBar.setVisibility(View.VISIBLE);
            binding.llJoinRoomContainer.setVisibility(View.GONE);
            
            applySort();
        }
    }
    
    private void updateEmptyView() {
        if (currentTab == 1) {
            if (historyList.isEmpty()) {
                binding.llEmpty.setVisibility(View.VISIBLE);
                binding.rvHistory.setVisibility(View.GONE);
            } else {
                binding.llEmpty.setVisibility(View.GONE);
                binding.rvHistory.setVisibility(View.VISIBLE);
            }
        } else {
            binding.llEmpty.setVisibility(View.GONE);
            binding.rvHistory.setVisibility(View.GONE);
        }
    }

    private boolean isJoiningRoom = false;

    private void setJoinLoading(boolean loading) {
        isJoiningRoom = loading;
        binding.btnJoinRoom.setEnabled(!loading);
        binding.btnJoinRoom.setText(loading ? "Đang xử lý..." : "Vào phòng thi");
    }

    private boolean isAuthError(Response<?> response) {
        if (response.code() == 401) return true;
        if (response.errorBody() != null) {
            try {
                String errStr = response.errorBody().string();
                if (errStr.contains("PGRST303") || errStr.contains("JWT expired") || errStr.contains("jwt expired")) {
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    private void handleAuthOrError(Response<?> response, Runnable onValidFailure) {
        setJoinLoading(false);
        if (isAuthError(response)) {
            sessionManager.clearSession();
            Toast.makeText(StudentHomeActivity.this, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.", Toast.LENGTH_LONG).show();
            try {
                Intent intent = new Intent(StudentHomeActivity.this, Class.forName("com.example.azotamini.core.auth.LoginActivity"));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } catch (ClassNotFoundException e) {
                e.printStackTrace();
            }
        } else {
            if (onValidFailure != null) {
                onValidFailure.run();
            }
        }
    }

    private void handleNetworkError(Throwable t, String defaultMsg) {
        setJoinLoading(false);
        if (t instanceof java.net.SocketTimeoutException || t instanceof java.net.UnknownHostException) {
            Toast.makeText(this, "Kết nối mạng chậm hoặc mất mạng, vui lòng thử lại.", Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, defaultMsg, Toast.LENGTH_SHORT).show();
        }
    }

    private void loadUserProfile() {
        String name = sessionManager.getFullName();
        binding.tvWelcome.setText(name != null ? name : "");
        com.example.azotamini.core.utils.AvatarLoader.loadAvatar(
                binding.ivAvatar,
                binding.tvAvatar,
                sessionManager.getAvatarUrl(),
                name
        );

        String userId = sessionManager.getUserId();
        if (userId != null && !userId.isEmpty()) {
            com.example.azotamini.core.network.SupabaseRestApi api = RetrofitClient.getInstance(this).getRestApi();
            api.getProfile("eq." + userId).enqueue(new Callback<List<com.example.azotamini.core.model.UserProfile>>() {
                @Override
                public void onResponse(Call<List<com.example.azotamini.core.model.UserProfile>> call, Response<List<com.example.azotamini.core.model.UserProfile>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        com.example.azotamini.core.model.UserProfile profile = response.body().get(0);
                        sessionManager.updateProfileInfo(profile.fullName, profile.avatarUrl);
                        binding.tvWelcome.setText(profile.fullName != null ? profile.fullName : "");
                        com.example.azotamini.core.utils.AvatarLoader.loadAvatar(
                                binding.ivAvatar,
                                binding.tvAvatar,
                                profile.avatarUrl,
                                profile.fullName
                        );
                    }
                }

                @Override
                public void onFailure(Call<List<com.example.azotamini.core.model.UserProfile>> call, Throwable t) {}
            });
        }
    }

    private void confirmLogout() {
        if (binding.btnLogout != null) {
            binding.btnLogout.setEnabled(false);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Xác nhận đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất không?")
                .setNegativeButton("Hủy", (dialog, which) -> {
                    if (binding.btnLogout != null) {
                        binding.btnLogout.setEnabled(true);
                    }
                })
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    if (sessionGuard != null) {
                        sessionGuard.stop();
                        sessionGuard = null;
                    }
                    LogoutHelper.performLogout(this, sessionManager, null);
                })
                .setOnCancelListener(dialog -> {
                    if (binding.btnLogout != null) {
                        binding.btnLogout.setEnabled(true);
                    }
                })
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionGuard != null) sessionGuard.stop();
        sessionGuard = new SingleSessionGuard(this, sessionManager, deviceLabel -> handleSessionKicked(deviceLabel));
        sessionGuard.start();

        loadUserProfile();
        setJoinLoading(false);
        loadHistory();
        String code = new ExamDraftStore(this, sessionManager.getUserId()).lastRoomCode();
        if (code != null) {
            com.google.android.material.snackbar.Snackbar.make(binding.getRoot(),
                    "Có bài chưa nộp ở phòng " + code, com.google.android.material.snackbar.Snackbar.LENGTH_LONG)
                    .setAction("Tiếp tục", v -> {
                        binding.etRoomCode.setText(code);
                        joinRoom();
                    }).show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
    }

    private void handleSessionKicked(String deviceLabel) {
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
        sessionManager.clearSession();
        String label = (deviceLabel != null && !deviceLabel.isEmpty()) ? deviceLabel : "Thiết bị khác";
        new MaterialAlertDialogBuilder(this)
                .setTitle("Thông báo đăng nhập")
                .setMessage("Tài khoản này vừa được đăng nhập trên thiết bị khác (" + label + "). Vui lòng đăng nhập lại.")
                .setCancelable(false)
                .setPositiveButton("Đăng nhập lại", (dialog, which) -> {
                    try {
                        Class<?> clazz = Class.forName("com.example.azotamini.core.auth.LoginActivity");
                        Intent intent = new Intent(StudentHomeActivity.this, clazz);
                        intent.putExtra("EXTRA_SELECTED_ROLE", "STUDENT");
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                    } catch (ClassNotFoundException e) {
                        e.printStackTrace();
                    }
                    finish();
                })
                .show();
    }

    private void scanRoomQr() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Chọn mã QR phòng thi")
                .setItems(new String[]{"Quét bằng camera", "Chọn ảnh từ thư viện"}, (dialog, choice) -> {
                    if (choice == 0) {
                        com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions options = new com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                                .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE)
                                .build();
                        com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(this, options)
                                .startScan()
                                .addOnSuccessListener(barcode -> handleRoomQr(barcode.getRawValue()))
                                .addOnFailureListener(error -> {
                                    if (error instanceof com.google.android.gms.common.api.ApiException) {
                                        int statusCode = ((com.google.android.gms.common.api.ApiException) error).getStatusCode();
                                        if (statusCode == com.google.android.gms.common.api.CommonStatusCodes.CANCELED) {
                                            return;
                                        }
                                        android.util.Log.e("AzotaQR", "QR scan failed - Code: " + statusCode, error);
                                        if (statusCode == com.google.mlkit.common.MlKitException.UNAVAILABLE || statusCode == 17) {
                                            Toast.makeText(this, "Đang tải bộ quét QR từ Google Play, vui lòng bật mạng và thử lại sau vài giây", Toast.LENGTH_LONG).show();
                                            return;
                                        }
                                    } else {
                                        android.util.Log.e("AzotaQR", "QR scan failed", error);
                                    }
                                    Toast.makeText(this, "Không quét được mã QR (" + error.getClass().getSimpleName() + "). Hãy thử lại.", Toast.LENGTH_LONG).show();
                                });
                    } else {
                        chooseQrImage.launch("image/*");
                    }
                })
                .show();
    }

    private void decodeQrImage(android.net.Uri imageUri) {
        if (imageUri == null) return;
        try {
            com.google.mlkit.vision.common.InputImage image =
                    com.google.mlkit.vision.common.InputImage.fromFilePath(this, imageUri);
            com.google.mlkit.vision.barcode.BarcodeScannerOptions options =
                    new com.google.mlkit.vision.barcode.BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE)
                            .build();
            com.google.mlkit.vision.barcode.BarcodeScanner scanner =
                    com.google.mlkit.vision.barcode.BarcodeScanning.getClient(options);
            scanner.process(image)
                    .addOnSuccessListener(codes -> {
                        scanner.close();
                        if (codes.isEmpty()) {
                            Toast.makeText(this, "Ảnh không có mã QR hợp lệ.", Toast.LENGTH_LONG).show();
                        } else {
                            handleRoomQr(codes.get(0).getRawValue());
                        }
                    })
                    .addOnFailureListener(error -> {
                        scanner.close();
                        Toast.makeText(this, "Không đọc được ảnh QR. Hãy chọn ảnh rõ hơn.", Toast.LENGTH_LONG).show();
                    });
        } catch (java.io.IOException error) {
            Toast.makeText(this, "Không mở được ảnh đã chọn.", Toast.LENGTH_LONG).show();
        }
    }

    private void handleRoomQr(String value) {
        if (value == null) return;
        String code = value.trim();
        if (code.startsWith("azotamini://join/")) code = code.substring("azotamini://join/".length());
        else if (code.startsWith("https://azotamini.app/join/")) code = code.substring("https://azotamini.app/join/".length());
        code = code.replaceAll("[^A-Za-z0-9]", "").toUpperCase(java.util.Locale.ROOT);
        if (code.length() != 6) {
            Toast.makeText(this, "Mã QR phòng thi không hợp lệ.", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.etRoomCode.setText(code);
        joinRoom();
    }

    private void joinRoom() {
        if (isJoiningRoom) return;

        String studentId = sessionManager.getUserId();
        if (studentId == null || studentId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy thông tin tài khoản, vui lòng đăng nhập lại.", Toast.LENGTH_LONG).show();
            try {
                Intent intent = new Intent(this, Class.forName("com.example.azotamini.core.auth.LoginActivity"));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } catch (ClassNotFoundException e) { }
            return;
        }

        String code = binding.etRoomCode.getText().toString().trim().toUpperCase();
        if (code.isEmpty()) {
            binding.etRoomCode.setError("Vui lòng nhập mã phòng thi");
            return;
        }
        binding.etRoomCode.setError(null);
        setJoinLoading(true);
        
        RetrofitClient.getInstance(this).getRestApi().getExamRoomByCode("eq." + code).enqueue(new Callback<List<ExamRoom>>() {
            @Override
            public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                if (response.isSuccessful()) {
                    List<ExamRoom> list = response.body();
                    if (list != null && !list.isEmpty()) {
                        ExamRoom room = list.get(0);
                        if ("CLOSED".equalsIgnoreCase(room.status)) {
                            new ExamDraftStore(StudentHomeActivity.this, studentId).forgetClosedRoom(code);
                            setJoinLoading(false);
                            binding.etRoomCode.setError("Phòng thi đã kết thúc.");
                            return;
                        }

                        fetchExamDetailsAndCheckSubmission(room, code, studentId);
                    } else {
                        setJoinLoading(false);
                        if (list != null) new ExamDraftStore(StudentHomeActivity.this, studentId).forgetClosedRoom(code);
                        binding.etRoomCode.setError("Mã phòng không tồn tại hoặc đã kết thúc.");
                    }
                } else {
                    handleAuthOrError(response, () -> {
                        binding.etRoomCode.setError("Mã phòng không tồn tại hoặc đã kết thúc.");
                    });
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                handleNetworkError(t, "Lỗi mạng khi tải thông tin phòng thi");
            }
        });
    }

    private void fetchExamDetailsAndCheckSubmission(ExamRoom room, String code, String studentId) {
        RetrofitClient.getInstance(this).getRestApi().getExamById("eq." + room.examId).enqueue(new Callback<List<Exam>>() {
            @Override
            public void onResponse(Call<List<Exam>> call, Response<List<Exam>> response) {
                String examTitle = room.roomName;
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    Exam e = response.body().get(0);
                    if (e.title != null && !e.title.isEmpty()) {
                        examTitle = e.title;
                    }
                }
                checkSubmissionAndParticipant(room, examTitle, code, studentId);
            }

            @Override
            public void onFailure(Call<List<Exam>> call, Throwable t) {
                checkSubmissionAndParticipant(room, room.roomName, code, studentId);
            }
        });
    }

    private void checkSubmissionAndParticipant(ExamRoom room, String examTitle, String code, String studentId) {
        Map<String, String> filters = new HashMap<>();
        filters.put("p_exam_id", room.examId);
        filters.put("p_code", code);
        RetrofitClient.getInstance(this).getRestApi().studentResults(filters).enqueue(new Callback<List<Submission>>() {
            @Override
            public void onResponse(Call<List<Submission>> call, Response<List<Submission>> response) {
                if (response.isSuccessful()) {
                    List<Submission> list = response.body();
                    if (list != null && !list.isEmpty()) {
                        Submission s = list.get(0);
                        if ("SUBMITTED".equals(s.status) || "GRADED".equals(s.status)) {
                            new ExamDraftStore(StudentHomeActivity.this, studentId).clear(room.id, room.examId, code);
                            setJoinLoading(false);
                            Toast.makeText(StudentHomeActivity.this, "Bạn đã nộp bài thi này rồi.", Toast.LENGTH_LONG).show();
                            return;
                        }
                    }
                    checkParticipantExisting(room, examTitle, code, studentId);
                } else {
                    handleAuthOrError(response, () -> {
                        new MaterialAlertDialogBuilder(StudentHomeActivity.this)
                                .setTitle("Lỗi kiểm tra bài làm")
                                .setMessage("Mã lỗi: " + response.code())
                                .setPositiveButton("Đóng", null)
                                .show();
                    });
                }
            }

            @Override
            public void onFailure(Call<List<Submission>> call, Throwable t) {
                handleNetworkError(t, "Kiểm tra bài làm thất bại");
            }
        });
    }

    private void checkParticipantExisting(ExamRoom room, String examTitle, String code, String studentId) {
        RetrofitClient.getInstance(this).getRestApi().getRoomParticipants("eq." + room.examId, "eq." + code, "joined_at.asc").enqueue(new Callback<List<RoomParticipant>>() {
            @Override
            public void onResponse(Call<List<RoomParticipant>> call, Response<List<RoomParticipant>> response) {
                if (response.isSuccessful()) {
                    List<RoomParticipant> participants = response.body() != null ? response.body() : new ArrayList<>();
                    boolean isAlreadyParticipant = false;
                    for (RoomParticipant p : participants) {
                        if (studentId.equals(p.studentId)) {
                            isAlreadyParticipant = true;
                            break;
                        }
                    }

                    if (!room.isRoomOpen() && !isAlreadyParticipant) {
                        setJoinLoading(false);
                        new MaterialAlertDialogBuilder(StudentHomeActivity.this)
                                .setTitle("Phòng thi đã đóng")
                                .setMessage("Phòng thi đã đóng, giáo viên không nhận thêm sinh viên mới.")
                                .setPositiveButton("Đóng", null)
                                .show();
                        return;
                    }

                    upsertParticipantAndEnterRoom(room, examTitle);
                } else {
                    handleAuthOrError(response, () -> {
                        new MaterialAlertDialogBuilder(StudentHomeActivity.this)
                                .setTitle("Lỗi kiểm tra danh sách phòng")
                                .setMessage("Mã lỗi: " + response.code())
                                .setPositiveButton("Đóng", null)
                                .show();
                    });
                }
            }

            @Override
            public void onFailure(Call<List<RoomParticipant>> call, Throwable t) {
                handleNetworkError(t, "Lỗi kiểm tra danh sách phòng");
            }
        });
    }

    private void upsertParticipantAndEnterRoom(ExamRoom room, String examTitle) {
        String studentId = sessionManager.getUserId();
        String studentName = sessionManager.getFullName();
        String studentEmail = sessionManager.getEmail();
        if (studentName == null || studentName.isEmpty()) {
            if (studentEmail != null && studentEmail.contains("@")) {
                studentName = studentEmail.substring(0, studentEmail.indexOf("@"));
            } else {
                studentName = "Sinh viên";
            }
        }

        Map<String, Object> data = new HashMap<>();
        try {
            data.put("exam_id", Long.parseLong(room.examId));
        } catch (Exception e) {
            data.put("exam_id", room.examId);
        }
        data.put("room_code", room.roomCode);
        data.put("student_id", studentId);
        data.put("student_name", studentName);
        data.put("student_email", studentEmail);
        data.put("status", "WAITING");

        RetrofitClient.getInstance(this).getRestApi().upsertRoomParticipant("resolution=merge-duplicates,return=representation", "exam_id,room_code,student_id", data).enqueue(new Callback<List<RoomParticipant>>() {
            @Override
            public void onResponse(Call<List<RoomParticipant>> call, Response<List<RoomParticipant>> response) {
                if (response.isSuccessful()) {
                    setJoinLoading(false);
                    String roomTitle = room.roomName != null && !room.roomName.trim().isEmpty() ? room.roomName : examTitle;
                    if (room.isStarted()) {
                        updateParticipantStatusAndEnterExam(room, examTitle, "IN_PROGRESS");
                    } else {
                        Intent intent = new Intent(StudentHomeActivity.this, StudentWaitingActivity.class);
                        intent.putExtra("EXTRA_ROOM_ID", room.id);
                        intent.putExtra("ROOM_ID", room.id);
                        intent.putExtra("EXAM_ID", room.examId);
                        intent.putExtra("EXAM_TITLE", examTitle);
                        intent.putExtra("ROOM_NAME", roomTitle);
                        intent.putExtra("EXTRA_ROOM_NAME", roomTitle);
                        intent.putExtra("EXAM_CODE", room.roomCode);
                        intent.putExtra("DURATION_MINUTES", room.durationMinutes);
                        intent.putExtra("SHUFFLE_QUESTIONS", room.shuffleQuestions);
                        intent.putExtra("SHUFFLE_OPTIONS", room.shuffleOptions);
                        intent.putExtra("ALLOW_VIEW_ANSWERS", room.allowViewAnswers);
                        startActivity(intent);
                    }
                } else {
                    handleAuthOrError(response, () -> {
                        String error = "";
                        try { if (response.errorBody() != null) error = response.errorBody().string(); } catch (Exception ignored) {}
                        new MaterialAlertDialogBuilder(StudentHomeActivity.this)
                                .setTitle("Lỗi vào phòng")
                                .setMessage("Mã: " + response.code() + "\n" + error)
                                .setPositiveButton("Đóng", null).show();
                    });
                }
            }

            @Override
            public void onFailure(Call<List<RoomParticipant>> call, Throwable t) {
                handleNetworkError(t, "Lỗi kết nối khi tham gia phòng thi");
            }
        });
    }

    private void updateParticipantStatusAndEnterExam(ExamRoom room, String examTitle, String newStatus) {
        Map<String, Object> data = new HashMap<>();
        data.put("status", newStatus);

        RetrofitClient.getInstance(this).getRestApi().updateRoomParticipantStatus("eq." + room.examId, "eq." + room.roomCode, "eq." + sessionManager.getUserId(), data).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                openExamRoom(room, examTitle);
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                openExamRoom(room, examTitle);
            }
        });
    }

    private void openExamRoom(ExamRoom room, String examTitle) {
        setJoinLoading(false);
        String roomTitle = room.roomName != null && !room.roomName.trim().isEmpty() ? room.roomName : examTitle;
        try {
            Class<?> clazz = Class.forName("com.example.azotamini.examroom.StudentExamRoomActivity");
            Intent intent = new Intent(this, clazz);
            intent.putExtra("EXTRA_ROOM_ID", room.id);
            intent.putExtra("ROOM_ID", room.id);
            intent.putExtra("EXTRA_EXAM_ID", room.examId);
            intent.putExtra("EXTRA_EXAM_TITLE", examTitle);
            intent.putExtra("EXTRA_ROOM_NAME", roomTitle);
            intent.putExtra("ROOM_NAME", roomTitle);
            intent.putExtra("EXTRA_DURATION", room.durationMinutes);
            intent.putExtra("EXTRA_SHUFFLE_QUESTIONS", room.shuffleQuestions);
            intent.putExtra("EXTRA_SHUFFLE_OPTIONS", room.shuffleOptions);
            intent.putExtra("EXTRA_ROOM_CODE", room.roomCode);
            intent.putExtra("ALLOW_VIEW_ANSWERS", room.allowViewAnswers);
            startActivity(intent);
        } catch (ClassNotFoundException e) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Phòng thi hợp lệ!")
                    .setMessage("Mã phòng " + room.roomCode + " hợp lệ.")
                    .setPositiveButton("Đóng", null)
                    .show();
        }
    }

    private void loadHistory() {
        binding.swipeRefresh.setRefreshing(true);
        RetrofitClient.getInstance(this).getRestApi().studentResults(java.util.Collections.emptyMap()).enqueue(new Callback<List<Submission>>() {
            @Override
            public void onResponse(Call<List<Submission>> call, Response<List<Submission>> response) {
                binding.swipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    historyList.clear();
                    historyList.addAll(response.body());
                    updateStats();
                    fetchRealRoomNames();
                    if (currentTab == 1) {
                        applySort();
                    }
                }
            }

            @Override
            public void onFailure(Call<List<Submission>> call, Throwable t) {
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(StudentHomeActivity.this, "Lỗi tải lịch sử", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void fetchRealRoomNames() {
        if (historyList == null || historyList.isEmpty()) {
            adapter.setRealRoomNames(new HashMap<>());
            return;
        }

        Set<String> roomCodes = new HashSet<>();
        for (Submission s : historyList) {
            String code = (s.roomCodeSnapshot != null && !s.roomCodeSnapshot.trim().isEmpty()) ? s.roomCodeSnapshot.trim() :
                    ((s.roomCode != null && !s.roomCode.trim().isEmpty()) ? s.roomCode.trim() : "");
            if (!code.isEmpty()) {
                roomCodes.add(code);
            }
        }

        if (roomCodes.isEmpty()) {
            adapter.setRealRoomNames(new HashMap<>());
            return;
        }

        String filter = "in.(" + String.join(",", roomCodes) + ")";
        RetrofitClient.getInstance(this).getRestApi().getExamRoomByCode(filter).enqueue(new Callback<List<ExamRoom>>() {
            @Override
            public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                Map<String, String> roomNameMap = new HashMap<>();
                if (response.isSuccessful() && response.body() != null) {
                    for (ExamRoom room : response.body()) {
                        if (room.roomCode != null && room.roomName != null && !room.roomName.trim().isEmpty()) {
                            roomNameMap.put(room.roomCode.trim(), room.roomName.trim());
                        }
                    }
                }
                adapter.setRealRoomNames(roomNameMap);
            }

            @Override
            public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                adapter.setRealRoomNames(new HashMap<>());
            }
        });
    }

    private void applySort() {
        if (historyList == null || historyList.isEmpty()) {
            adapter.setList(new ArrayList<>());
            updateEmptyView();
            return;
        }

        SortField field = binding.studentSortBar.getCurrentField();
        SortDirection dir = binding.studentSortBar.getCurrentDirection();
        
        List<Submission> sortedList = new ArrayList<>(historyList);
        sortedList.sort((s1, s2) -> {
            Long t1 = DateTimeUtils.parseIsoToEpochMillis(s1.submittedAt != null ? s1.submittedAt : s1.startedAt);
            Long t2 = DateTimeUtils.parseIsoToEpochMillis(s2.submittedAt != null ? s2.submittedAt : s2.startedAt);
            long id1 = 0, id2 = 0;
            try { if (s1.id != null) id1 = Long.parseLong(s1.id); } catch (Exception ignored) {}
            try { if (s2.id != null) id2 = Long.parseLong(s2.id); } catch (Exception ignored) {}

            if (field == SortField.TIME) {
                return ListSortHelper.compareNullableLong(t1, t2, dir, id1, id2);
            } else { // SCORE
                return ListSortHelper.compareNullableDouble(s1.score, s2.score, dir, t1, t2);
            }
        });

        adapter.setList(sortedList);
        updateEmptyView();
    }

    private void updateStats() {
        if (historyList.isEmpty()) {
            binding.tvStatSubmitted.setText("0");
            binding.tvStatAvg.setText("--");
            binding.tvStatMax.setText("--");
            return;
        }

        double totalScore = 0;
        double maxScore = -1;
        int count = 0;
        for (Submission s : historyList) {
            if (s.score != null) {
                totalScore += s.score;
                if (s.score > maxScore) {
                    maxScore = s.score;
                }
                count++;
            }
        }

        binding.tvStatSubmitted.setText(String.valueOf(historyList.size()));
        if (count > 0) {
            binding.tvStatAvg.setText(String.format(java.util.Locale.US, "%.1f", totalScore / count));
            binding.tvStatMax.setText(String.format(java.util.Locale.US, "%.1f", maxScore));
        } else {
            binding.tvStatAvg.setText("--");
            binding.tvStatMax.setText("--");
        }
    }
}
