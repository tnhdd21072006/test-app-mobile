package com.example.azotamini.teacher.teacher;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.azotamini.core.model.ExamRoom;
import com.example.azotamini.core.model.ExamRoomSession;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.model.RoomParticipant;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.RoomParticipantsRealtimeClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.databinding.TeacherActivityRoomLobbyBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình Sảnh Phòng thi trực tuyến dành cho Giáo viên (Teacher Room Lobby Activity).
 * Giám sát danh sách thí sinh trong phòng thi theo thời gian thực (Realtime Postgres Listener),
 * hiển thị mã QR tham gia phòng thi, theo dõi tiến độ câu hỏi của từng sinh viên và bấm đóng/kết thúc phòng thi.
 */
public class TeacherRoomLobbyActivity extends AppCompatActivity {
    private static final String TAG = "TeacherRoomLobby";
    private boolean isStartingExam = false;
    private android.graphics.Bitmap pendingQrSave;
    private final androidx.activity.result.ActivityResultLauncher<String> storagePermission = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(), granted -> {
                android.graphics.Bitmap bitmap = pendingQrSave;
                pendingQrSave = null;
                if (granted && bitmap != null) saveRoomQrToGallery(bitmap);
                else Toast.makeText(this, "Cần quyền lưu ảnh trên Android phiên bản cũ.", Toast.LENGTH_LONG).show();
            });

    private TeacherActivityRoomLobbyBinding binding;
    private SupabaseRestApi api;
    private SessionManager sessionManager;
    private com.example.azotamini.core.session.SingleSessionGuard sessionGuard;
    
    private String roomId;
    private String examId;
    private String examCode;
    private String examTitle;
    private String roomName;
    private String examStatus;
    private boolean isRoomOpen = true;
    private boolean isStarted = false;
    private int durationMinutes;
    private boolean shuffleQuestions;
    private boolean shuffleOptions;

    private TeacherRoomStudentAdapter adapter;
    private List<RoomParticipant> studentList = new ArrayList<>();
    
    private RoomParticipantsRealtimeClient realtimeClient;
    private boolean isLoadingParticipants = false;
    private boolean pendingReload = false;
    private boolean isWebSocketConnected = false;

    private Handler pollingHandler = new Handler(Looper.getMainLooper());
    private Runnable pollingRunnable = new Runnable() {
        @Override
        public void run() {
            loadStudents(false);
            long delay = isWebSocketConnected ? 10000L : 2000L;
            pollingHandler.postDelayed(this, delay);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = TeacherActivityRoomLobbyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        sessionManager = new SessionManager(this);
        api = RetrofitClient.getInstance(this).getRestApi();

        roomId = getIntent().getStringExtra("EXTRA_ROOM_ID");
        if (roomId == null || roomId.trim().isEmpty()) {
            roomId = getIntent().getStringExtra("ROOM_ID");
        }

        examId = getIntent().getStringExtra("EXAM_ID");
        examCode = getIntent().getStringExtra("EXAM_CODE");
        examTitle = getIntent().getStringExtra("EXAM_TITLE");
        roomName = getIntent().getStringExtra("ROOM_NAME");
        if (roomName == null || roomName.trim().isEmpty()) {
            roomName = getIntent().getStringExtra("EXTRA_ROOM_NAME");
        }
        if (roomName == null || roomName.trim().isEmpty()) {
            roomName = examTitle;
        }

        examStatus = getIntent().getStringExtra("EXAM_STATUS");
        isRoomOpen = getIntent().getBooleanExtra("IS_ROOM_OPEN", true);
        isStarted = getIntent().getBooleanExtra("IS_STARTED", false);
        durationMinutes = getIntent().getIntExtra("DURATION_MINUTES", 0);
        shuffleQuestions = getIntent().getBooleanExtra("SHUFFLE_QUESTIONS", false);
        shuffleOptions = getIntent().getBooleanExtra("SHUFFLE_OPTIONS", false);
        boolean allowViewAnswers = getIntent().getBooleanExtra("ALLOW_VIEW_ANSWERS", false);

        setSupportActionBar(binding.teacherToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        binding.teacherToolbar.setNavigationOnClickListener(v -> navigateBackToDashboard());

        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                navigateBackToDashboard();
            }
        });

        binding.teacherTvExamCode.setText(examCode);
        binding.teacherTvDuration.setText(durationMinutes + " phút");
        binding.teacherSwShuffleQ.setChecked(shuffleQuestions);
        binding.teacherSwShuffleO.setChecked(shuffleOptions);
        binding.teacherSwAllowViewAnswers.setChecked(allowViewAnswers);

        setupListeners();
        setupRecyclerView();
        updateHeaderAndBadges();

        realtimeClient = new RoomParticipantsRealtimeClient(examId, new RoomParticipantsRealtimeClient.Listener() {
            @Override
            public void onParticipantsChanged() {
                if (isLoadingParticipants) {
                    pendingReload = true;
                } else {
                    loadStudents(false);
                }
            }

            @Override
            public void onConnectionStateChanged(boolean connected) {
                isWebSocketConnected = connected;
                pollingHandler.removeCallbacks(pollingRunnable);
                pollingHandler.postDelayed(pollingRunnable, connected ? 10000L : 2000L);
            }
        });
    }

    private void navigateBackToDashboard() {
        if (realtimeClient != null) {
            realtimeClient.disconnect();
        }
        pollingHandler.removeCallbacks(pollingRunnable);

        if (isTaskRoot()) {
            Intent intent = new Intent(this, TeacherDashboardActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        }
        finish();
    }

    private void updateHeaderAndBadges() {
        String mainTitle = (roomName != null && !roomName.trim().isEmpty()) ? roomName : examTitle;
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(mainTitle);
            getSupportActionBar().setSubtitle("Đề: " + (examTitle != null ? examTitle : ""));
        }

        // Badge 1: Mở / Đóng
        if (isRoomOpen) {
            binding.teacherTvStatusBadge.setText("Mở");
            binding.teacherTvStatusBadge.setBackgroundColor(Color.parseColor("#E8F5E9"));
            binding.teacherTvStatusBadge.setTextColor(Color.parseColor("#2E7D32"));
            binding.teacherBtnCloseRoom.setText("Đóng phòng");
            binding.teacherBtnCloseRoom.setStrokeColor(androidx.core.content.ContextCompat.getColorStateList(this, com.example.azotamini.core.R.color.core_error));
            binding.teacherBtnCloseRoom.setTextColor(Color.parseColor("#C62828"));
        } else {
            binding.teacherTvStatusBadge.setText("Đóng");
            binding.teacherTvStatusBadge.setBackgroundColor(Color.parseColor("#FFEBEE"));
            binding.teacherTvStatusBadge.setTextColor(Color.parseColor("#C62828"));
            binding.teacherBtnCloseRoom.setText("Mở lại phòng");
            binding.teacherBtnCloseRoom.setStrokeColor(androidx.core.content.ContextCompat.getColorStateList(this, com.example.azotamini.core.R.color.core_primary));
            binding.teacherBtnCloseRoom.setTextColor(Color.parseColor("#2E7D32"));
        }

        // Badge 2: Chưa bắt đầu / Đã bắt đầu
        if (isStarted) {
            binding.teacherTvStartBadge.setText("Đã bắt đầu");
            binding.teacherTvStartBadge.setBackgroundColor(Color.parseColor("#E3F2FD"));
            binding.teacherTvStartBadge.setTextColor(Color.parseColor("#1565C0"));

            binding.teacherSwShuffleQ.setEnabled(false);
            binding.teacherSwShuffleO.setEnabled(false);
            binding.teacherSwAllowViewAnswers.setEnabled(false);
            binding.teacherBtnEditDuration.setVisibility(View.GONE);
            binding.teacherBtnStartExam.setEnabled(false);
            binding.teacherBtnStartExam.setText("Đã bắt đầu");
        } else {
            binding.teacherTvStartBadge.setText("Chưa bắt đầu");
            binding.teacherTvStartBadge.setBackgroundColor(Color.parseColor("#FFF3E0"));
            binding.teacherTvStartBadge.setTextColor(Color.parseColor("#E65100"));

            binding.teacherSwShuffleQ.setEnabled(true);
            binding.teacherSwShuffleO.setEnabled(true);
            binding.teacherSwAllowViewAnswers.setEnabled(true);
            binding.teacherBtnEditDuration.setVisibility(View.VISIBLE);
            binding.teacherBtnStartExam.setEnabled(!isStartingExam);
            binding.teacherBtnStartExam.setText(isStartingExam ? "Đang kiểm tra..." : "Bắt đầu thi");
        }

        if ("CLOSED".equals(examStatus)) {
            binding.teacherBtnCloseRoom.setEnabled(false);
            binding.teacherBtnStartExam.setEnabled(false);
            binding.teacherBtnEndRoom.setText("Xem kết quả phòng");
        } else {
            binding.teacherBtnCloseRoom.setEnabled(true);
            binding.teacherBtnEndRoom.setText("Kết thúc phòng thi");
        }
    }

    private void loadLatestRoomState() {
        if (roomId != null && !roomId.trim().isEmpty()) {
            api.getExamRoomById("eq." + roomId).enqueue(new Callback<List<ExamRoom>>() {
                @Override
                public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        ExamRoom room = response.body().get(0);
                        if (room.roomName != null && !room.roomName.trim().isEmpty()) {
                            roomName = room.roomName;
                        }
                        isRoomOpen = room.isRoomOpen();
                        isStarted = room.isStarted();
                        examStatus = room.status;
                        durationMinutes = room.durationMinutes;
                        shuffleQuestions = room.shuffleQuestions;
                        shuffleOptions = room.shuffleOptions;
                        updateHeaderAndBadges();
                    }
                }

                @Override
                public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                    Log.e(TAG, "Lỗi tải trạng thái phòng thi theo ID", t);
                }
            });
        } else if (examCode != null && !examCode.trim().isEmpty()) {
            api.getExamRoomByCode("eq." + examCode).enqueue(new Callback<List<ExamRoom>>() {
                @Override
                public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        ExamRoom room = response.body().get(0);
                        roomId = room.id;
                        if (room.roomName != null && !room.roomName.trim().isEmpty()) {
                            roomName = room.roomName;
                        }
                        isRoomOpen = room.isRoomOpen();
                        isStarted = room.isStarted();
                        examStatus = room.status;
                        durationMinutes = room.durationMinutes;
                        shuffleQuestions = room.shuffleQuestions;
                        shuffleOptions = room.shuffleOptions;
                        updateHeaderAndBadges();
                    }
                }

                @Override
                public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                    Log.e(TAG, "Lỗi tải trạng thái phòng thi theo mã", t);
                }
            });
        }
    }

    private void setupListeners() {
        binding.teacherBtnCopy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Mã phòng", examCode);
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Đã copy mã: " + examCode, Toast.LENGTH_SHORT).show();
        });

        binding.teacherBtnQr.setOnClickListener(v -> showRoomQr());

        binding.teacherBtnShare.setOnClickListener(v -> {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Tham gia phòng thi: " + (roomName != null ? roomName : examTitle) + "\nMã phòng: " + examCode);
            startActivity(Intent.createChooser(shareIntent, "Chia sẻ mã phòng"));
        });

        binding.teacherSwShuffleQ.setOnCheckedChangeListener((btn, isChecked) -> {
            if (!isStarted) updateExamConfig();
        });
        
        binding.teacherSwShuffleO.setOnCheckedChangeListener((btn, isChecked) -> {
            if (!isStarted) updateExamConfig();
        });

        binding.teacherSwAllowViewAnswers.setOnCheckedChangeListener((btn, isChecked) -> {
            if (!isStarted) updateExamConfig();
        });

        binding.teacherBtnEditDuration.setOnClickListener(v -> {
            if (isStarted) return;
            View view = getLayoutInflater().inflate(R.layout.teacher_dialog_edit_exam, null);
            android.widget.EditText etTitle = view.findViewById(R.id.teacher_et_edit_title);
            android.widget.EditText etDesc = view.findViewById(R.id.teacher_et_edit_desc);
            android.widget.EditText etDuration = view.findViewById(R.id.teacher_et_edit_duration);
            
            ((View)etTitle.getParent().getParent()).setVisibility(View.GONE);
            ((View)etDesc.getParent().getParent()).setVisibility(View.GONE);
            etDuration.setText(String.valueOf(durationMinutes));

            new MaterialAlertDialogBuilder(this)
                    .setTitle("Sửa thời gian làm bài")
                    .setView(view)
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Lưu", (dialog, which) -> {
                        String durStr = etDuration.getText().toString().trim();
                        int dur = ExamDuration.parseMinutes(durStr);
                        if (dur > 0) {
                            durationMinutes = dur;
                            binding.teacherTvDuration.setText(dur + " phút");
                            updateExamConfig();
                        } else {
                            Toast.makeText(this, "Thời gian phải là số phút nguyên dương hợp lệ", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .show();
        });

        binding.teacherSwipeRefresh.setOnRefreshListener(() -> loadStudents(true));
        binding.teacherBtnRefreshStudents.setOnClickListener(v -> loadStudents(true));

        binding.teacherBtnCloseRoom.setOnClickListener(v -> toggleRoomOpenStatus());

        binding.teacherBtnStartExam.setOnClickListener(v -> {
            if (isStarted) return;
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Bắt đầu thi")
                    .setMessage("Học sinh sẽ bắt đầu làm bài. Không thể sửa cấu hình thời gian/xáo trộn sau khi bắt đầu.")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Bắt đầu", (d, w) -> startExam())
                    .show();
        });

        binding.teacherBtnEndRoom.setOnClickListener(v -> {
            if ("CLOSED".equals(examStatus)) {
                Intent intent = new Intent(this, TeacherRoomResultDetailActivity.class);
                intent.putExtra("EXAM_ID", examId);
                intent.putExtra("exam_id", examId);
                intent.putExtra("EXAM_TITLE", examTitle);
                intent.putExtra("exam_title", examTitle);
                intent.putExtra("ROOM_NAME", roomName);
                intent.putExtra("EXTRA_ROOM_NAME", roomName);
                intent.putExtra("ROOM_CODE", examCode);
                intent.putExtra("room_code", examCode);
                startActivity(intent);
            } else {
                confirmEndRoom();
            }
        });
    }

    private void showRoomQr() {
        if (examCode == null || examCode.trim().isEmpty()) {
            Toast.makeText(this, "Chưa có mã phòng để tạo QR.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            int size = (int) (240 * getResources().getDisplayMetrics().density);
            com.google.zxing.common.BitMatrix matrix = new com.google.zxing.qrcode.QRCodeWriter().encode(
                    examCode, com.google.zxing.BarcodeFormat.QR_CODE, size, size);
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.RGB_565);
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                bitmap.setPixel(x, y, matrix.get(x, y) ? android.graphics.Color.BLACK : android.graphics.Color.WHITE);
            }
            android.widget.ImageView image = new android.widget.ImageView(this);
            image.setImageBitmap(bitmap);
            image.setContentDescription("Mã QR phòng thi " + examCode);
            image.setPadding(16, 16, 16, 16);
            new MaterialAlertDialogBuilder(this).setTitle("Quét để vào phòng " + examCode)
                    .setView(image)
                    .setPositiveButton("Lưu QR vào thư viện", (dialog, which) -> saveRoomQr(bitmap))
                    .setNegativeButton("Đóng", null)
                    .show();
        } catch (com.google.zxing.WriterException error) {
            Toast.makeText(this, "Không tạo được mã QR.", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveRoomQr(android.graphics.Bitmap bitmap) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q
                && androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingQrSave = bitmap;
            storagePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        saveRoomQrToGallery(bitmap);
    }

    private void saveRoomQrToGallery(android.graphics.Bitmap bitmap) {
        String fileName = "AzotaMini_QR_" + examCode + "_" + System.currentTimeMillis() + ".png";
        android.net.Uri savedUri = null;
        try {
            java.io.OutputStream output;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                android.content.ContentValues values = new android.content.ContentValues();
                values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_PICTURES + "/AzotaMini");
                values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 1);
                savedUri = getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (savedUri == null) throw new java.io.IOException("Không tạo được mục ảnh trong thư viện.");
                output = getContentResolver().openOutputStream(savedUri);
            } else {
                java.io.File folder = new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_PICTURES), "AzotaMini");
                if (!folder.exists() && !folder.mkdirs()) throw new java.io.IOException("Không tạo được thư mục ảnh.");
                java.io.File file = new java.io.File(folder, fileName);
                savedUri = android.net.Uri.fromFile(file);
                output = new java.io.FileOutputStream(file);
            }
            if (output == null) throw new java.io.IOException("Không mở được tệp ảnh.");
            try (java.io.OutputStream stream = output) {
                if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw new java.io.IOException("Không ghi được ảnh QR.");
                }
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                android.content.ContentValues ready = new android.content.ContentValues();
                ready.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(savedUri, ready, null, null);
            } else {
                android.media.MediaScannerConnection.scanFile(this, new String[]{savedUri.getPath()},
                        new String[]{"image/png"}, null);
            }
            Toast.makeText(this, "Đã lưu QR vào Ảnh/AzotaMini.", Toast.LENGTH_LONG).show();
        } catch (java.io.IOException | RuntimeException error) {
            if (savedUri != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                getContentResolver().delete(savedUri, null, null);
            }
            Toast.makeText(this, "Không lưu được ảnh QR: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void toggleRoomOpenStatus() {
        if (isRoomOpen) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Đóng phòng thi?")
                    .setMessage("Đóng phòng thi? Sinh viên mới sẽ không thể vào thêm; phòng vẫn giữ trong danh sách và sinh viên đã vào không bị ảnh hưởng.")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Xác nhận đóng", (dialog, which) -> setRoomOpenStatus(false))
                    .show();
        } else {
            setRoomOpenStatus(true);
        }
    }

    private void setRoomOpenStatus(boolean open) {
        if (roomId == null) {
            Toast.makeText(this, "Thiếu ID phòng thi", Toast.LENGTH_SHORT).show();
            return;
        }
        Map<String, Object> update = new HashMap<>();
        update.put("is_room_open", open);

        api.updateExamRoom("return=representation", "eq." + roomId, update).enqueue(new Callback<List<ExamRoom>>() {
            @Override
            public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                if (response.isSuccessful()) {
                    isRoomOpen = open;
                    updateHeaderAndBadges();
                    Toast.makeText(TeacherRoomLobbyActivity.this, open ? "Đã mở lại nhận sinh viên mới" : "Đã đóng nhận sinh viên mới", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(TeacherRoomLobbyActivity.this, "Lỗi cập nhật trạng thái phòng", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                Toast.makeText(TeacherRoomLobbyActivity.this, "Lỗi kết nối mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void startExam() {
        if (isStartingExam || isStarted || "CLOSED".equals(examStatus)) return;
        if (roomId == null) {
            Toast.makeText(this, "Thiếu ID phòng thi", Toast.LENGTH_SHORT).show();
            return;
        }
        if (examId == null || examId.trim().isEmpty()) {
            Toast.makeText(this, "Thiếu ID đề thi", Toast.LENGTH_SHORT).show();
            return;
        }
        isStartingExam = true;
        binding.teacherBtnStartExam.setEnabled(false);
        binding.teacherBtnStartExam.setText("Đang kiểm tra...");

        api.getQuestionsWithOptions("eq." + examId).enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                if (isFinishing() || isDestroyed()) return;
                if (isStarted || "CLOSED".equals(examStatus)) {
                    resetStartExamButton();
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    resetStartExamButton();
                    Toast.makeText(TeacherRoomLobbyActivity.this, "Không thể kiểm tra câu hỏi của đề thi. Vui lòng thử lại.", Toast.LENGTH_SHORT).show();
                    return;
                }
                String validationError = ExamValidation.validateForRoom(response.body());
                if (validationError != null) {
                    resetStartExamButton();
                    new MaterialAlertDialogBuilder(TeacherRoomLobbyActivity.this)
                            .setTitle("Chưa thể bắt đầu thi")
                            .setMessage(validationError + ". Vui lòng kiểm tra lại đề thi trước khi bắt đầu.")
                            .setPositiveButton("Đóng", null)
                            .show();
                    return;
                }
                sendStartExamUpdate();
            }

            @Override
            public void onFailure(Call<List<Question>> call, Throwable t) {
                if (isFinishing() || isDestroyed()) return;
                resetStartExamButton();
                if (!isStarted && !"CLOSED".equals(examStatus)) {
                    Toast.makeText(TeacherRoomLobbyActivity.this, "Lỗi mạng khi kiểm tra đề thi", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void resetStartExamButton() {
        isStartingExam = false;
        updateHeaderAndBadges();
    }

    private void sendStartExamUpdate() {
        Map<String, Object> update = new HashMap<>();
        update.put("is_started", true);
        update.put("status", "IN_PROGRESS");
        update.put("shuffle_questions", binding.teacherSwShuffleQ.isChecked());
        update.put("shuffle_options", binding.teacherSwShuffleO.isChecked());
        update.put("allow_view_answers", binding.teacherSwAllowViewAnswers.isChecked());
        update.put("duration_minutes", durationMinutes > 0 ? durationMinutes : 15);

        api.updateExamRoom("return=representation", "eq." + roomId, update).enqueue(new Callback<List<ExamRoom>>() {
            @Override
            public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                if (isFinishing() || isDestroyed()) return;
                if (response.isSuccessful()) {
                    isStartingExam = false;
                    isStarted = true;
                    examStatus = "IN_PROGRESS";
                    updateHeaderAndBadges();
                    Toast.makeText(TeacherRoomLobbyActivity.this, "Đã bắt đầu thi", Toast.LENGTH_SHORT).show();
                } else {
                    resetStartExamButton();
                    String error = "";
                    try { if (response.errorBody() != null) error = response.errorBody().string(); } catch (Exception ignored) {}
                    new MaterialAlertDialogBuilder(TeacherRoomLobbyActivity.this)
                            .setTitle("Lỗi bắt đầu thi")
                            .setMessage("Mã: " + response.code() + "\n" + error)
                            .setPositiveButton("Đóng", null).show();
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                if (isFinishing() || isDestroyed()) return;
                resetStartExamButton();
                Toast.makeText(TeacherRoomLobbyActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateExamConfig() {
        if (roomId == null) return;
        Map<String, Object> update = new HashMap<>();
        update.put("shuffle_questions", binding.teacherSwShuffleQ.isChecked());
        update.put("shuffle_options", binding.teacherSwShuffleO.isChecked());
        update.put("allow_view_answers", binding.teacherSwAllowViewAnswers.isChecked());
        update.put("duration_minutes", durationMinutes > 0 ? durationMinutes : 15);

        api.updateExamRoom("return=representation", "eq." + roomId, update).enqueue(new Callback<List<ExamRoom>>() {
            @Override
            public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                if (!response.isSuccessful()) {
                    Toast.makeText(TeacherRoomLobbyActivity.this, "Lỗi cập nhật cấu hình", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoom>> call, Throwable t) {}
        });
    }

    private void confirmEndRoom() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Kết thúc phòng thi")
                .setMessage("Kết thúc phòng thi " + (roomName != null ? roomName : examCode) + "? Phòng sẽ bị xóa khỏi danh sách Phòng thi và toàn bộ kết quả được lưu vào mục Kết quả.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Kết thúc", (dialog, which) -> endRoomSession())
                .show();
    }

    private void endRoomSession() {
        binding.teacherBtnEndRoom.setEnabled(false);
        binding.teacherBtnEndRoom.setText("Đang lưu kết quả...");

        api.getRoomParticipants("eq." + examId, "eq." + examCode, "joined_at.asc").enqueue(new Callback<List<RoomParticipant>>() {
            @Override
            public void onResponse(Call<List<RoomParticipant>> call, Response<List<RoomParticipant>> responseP) {
                if (!responseP.isSuccessful() || responseP.body() == null) {
                    handleEndRoomError(responseP);
                    return;
                }
                List<RoomParticipant> participants = responseP.body() != null ? responseP.body() : new ArrayList<>();

                api.getSubmissionsByRoom("eq." + examId, "eq." + examCode).enqueue(new Callback<List<Submission>>() {
                    @Override
                    public void onResponse(Call<List<Submission>> call2, Response<List<Submission>> responseS) {
                        if (!responseS.isSuccessful() || responseS.body() == null) {
                            handleEndRoomError(responseS);
                            return;
                        }
                        List<Submission> submissions = responseS.body();
                        for (Submission submission : submissions) {
                            if ("IN_PROGRESS".equals(submission.status)) {
                                retryEndRoom("Có bài đang lưu đáp án. Hãy đợi sinh viên nộp xong rồi thử lại.");
                                return;
                            }
                        }
                        saveSessionAndClose(participants, submissions, true);
                    }

                    @Override
                    public void onFailure(Call<List<Submission>> call2, Throwable t) {
                        handleEndRoomNetworkError(t);
                    }
                });
            }

            @Override
            public void onFailure(Call<List<RoomParticipant>> call, Throwable t) {
                handleEndRoomNetworkError(t);
            }
        });
    }

    private void saveSessionAndClose(List<RoomParticipant> participants, List<Submission> submissions, boolean isOpenResult) {
        Set<String> allStudents = new HashSet<>();
        for (RoomParticipant p : participants) {
            if (p.studentId != null) allStudents.add(p.studentId);
        }
        for (Submission s : submissions) {
            if (s.studentId != null) allStudents.add(s.studentId);
        }
        int totalParticipants = allStudents.size();
        int totalSubmitted = submissions.size();

        Double avgScore = null;
        Double highestScore = null;
        Double lowestScore = null;
        int totalQuestions = 0;
        int totalViolations = 0;

        if (totalSubmitted > 0) {
            double sumScore = 0;
            double maxS = -1.0;
            double minS = 9999.0;
            for (Submission s : submissions) {
                if (s.score != null) {
                    sumScore += s.score;
                    if (s.score > maxS) maxS = s.score;
                    if (s.score < minS) minS = s.score;
                }
                if (totalQuestions == 0 && s.totalQuestions != null && s.totalQuestions > 0) {
                    totalQuestions = s.totalQuestions;
                }
                if (s.leaveCount != null) {
                    totalViolations += s.leaveCount;
                }
            }
            double avg = sumScore / totalSubmitted;
            avgScore = Math.round(avg * 100.0) / 100.0;
            highestScore = maxS >= 0 ? maxS : 0.0;
            lowestScore = minS <= 10.0 ? minS : 0.0;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        String endedAt = sdf.format(new Date());

        Map<String, Object> sessionData = new HashMap<>();
        try {
            sessionData.put("exam_id", Long.parseLong(examId));
        } catch (Exception e) {
            sessionData.put("exam_id", examId);
        }
        sessionData.put("teacher_id", sessionManager.getUserId());
        sessionData.put("exam_title", examTitle);
        sessionData.put("room_name", roomName != null ? roomName : examTitle);
        sessionData.put("room_code", examCode);
        sessionData.put("duration_minutes", durationMinutes);
        sessionData.put("total_questions", totalQuestions);
        sessionData.put("total_participants", totalParticipants);
        sessionData.put("total_submitted", totalSubmitted);
        if (avgScore != null) sessionData.put("avg_score", avgScore);
        if (highestScore != null) sessionData.put("highest_score", highestScore);
        if (lowestScore != null) sessionData.put("lowest_score", lowestScore);
        sessionData.put("total_violations", totalViolations);
        sessionData.put("status", "ENDED");
        sessionData.put("ended_at", endedAt);

        api.upsertExamRoomSession("teacher_id,room_code", sessionData).enqueue(new Callback<List<ExamRoomSession>>() {
            @Override
            public void onResponse(Call<List<ExamRoomSession>> call, Response<List<ExamRoomSession>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    String sessionId = response.body().get(0).id;
                    if (sessionId == null || sessionId.isEmpty()) {
                        retryEndRoom("Chưa nhận được mã báo cáo. Hãy thử lại.");
                        return;
                    }
                    saveStudentSnapshots(sessionId, participants, submissions, isOpenResult);
                } else {
                    handleEndRoomError(response);
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoomSession>> call, Throwable t) {
                handleEndRoomNetworkError(t);
            }
        });
    }

    private Submission findSubmissionForStudent(List<Submission> submissions, String studentId) {
        for (Submission s : submissions) {
            if (studentId.equals(s.studentId)) return s;
        }
        return null;
    }

    private void saveStudentSnapshots(String sessionId, List<RoomParticipant> participants, List<Submission> submissions, boolean isOpenResult) {
        List<Map<String, Object>> studentDataList = new ArrayList<>();
        Set<String> processedStudentIds = new HashSet<>();

        for (RoomParticipant p : participants) {
            if (p.studentId == null) continue;
            processedStudentIds.add(p.studentId);
            Map<String, Object> map = new HashMap<>();
            try { map.put("session_id", Long.parseLong(sessionId)); } catch (Exception e) { map.put("session_id", sessionId); }
            try { map.put("exam_id", Long.parseLong(examId)); } catch (Exception e) { map.put("exam_id", examId); }
            map.put("room_code", examCode);
            map.put("student_id", p.studentId);
            map.put("student_name", p.studentName != null ? p.studentName : p.studentId);
            map.put("student_email", p.studentEmail != null ? p.studentEmail : "");

            Submission sub = findSubmissionForStudent(submissions, p.studentId);
            if (sub != null) {
                map.put("status", "SUBMITTED");
                try { map.put("submission_id", Long.parseLong(sub.id)); } catch (Exception e) { map.put("submission_id", sub.id); }
                map.put("score", sub.score);
                map.put("total_correct", sub.totalCorrect);
                map.put("total_questions", sub.totalQuestions);
                map.put("leave_count", sub.leaveCount);
                if (sub.startedAt != null) map.put("started_at", sub.startedAt);
                map.put("submitted_at", sub.submittedAt);
            } else {
                map.put("status", p.status != null ? p.status : "WAITING");
            }
            studentDataList.add(map);
        }

        for (Submission s : submissions) {
            if (s.studentId == null || processedStudentIds.contains(s.studentId)) continue;
            processedStudentIds.add(s.studentId);
            Map<String, Object> map = new HashMap<>();
            try { map.put("session_id", Long.parseLong(sessionId)); } catch (Exception e) { map.put("session_id", sessionId); }
            try { map.put("exam_id", Long.parseLong(examId)); } catch (Exception e) { map.put("exam_id", examId); }
            map.put("room_code", examCode);
            map.put("student_id", s.studentId);
            String name = (s.profile != null && s.profile.fullName != null) ? s.profile.fullName : s.studentId;
            String email = (s.profile != null && s.profile.email != null) ? s.profile.email : "";
            map.put("student_name", name);
            map.put("student_email", email);
            map.put("status", "SUBMITTED");
            try { map.put("submission_id", Long.parseLong(s.id)); } catch (Exception e) { map.put("submission_id", s.id); }
            map.put("score", s.score);
            map.put("total_correct", s.totalCorrect);
            map.put("total_questions", s.totalQuestions);
            map.put("leave_count", s.leaveCount);
            if (s.startedAt != null) map.put("started_at", s.startedAt);
            map.put("submitted_at", s.submittedAt);
            studentDataList.add(map);
        }

        if (!studentDataList.isEmpty()) {
            api.upsertExamRoomResultStudents("session_id,student_id", studentDataList).enqueue(new Callback<List<com.example.azotamini.core.model.ExamRoomResultStudent>>() {
                @Override
                public void onResponse(Call<List<com.example.azotamini.core.model.ExamRoomResultStudent>> call, Response<List<com.example.azotamini.core.model.ExamRoomResultStudent>> response) {
                    if (!response.isSuccessful()) {
                        handleEndRoomError(response);
                        return;
                    }
                    Set<String> saved = new HashSet<>();
                    if (response.body() != null) {
                        for (com.example.azotamini.core.model.ExamRoomResultStudent row : response.body()) {
                            if (row != null && sessionId.equals(row.sessionId)) saved.add(row.studentId);
                        }
                    }
                    for (Map<String, Object> student : studentDataList) {
                        if (!saved.contains(student.get("student_id"))) {
                            retryEndRoom("Chưa lưu đủ kết quả sinh viên. Phòng được giữ lại để thử lại.");
                            return;
                        }
                    }
                    deleteRoomAndFinish(sessionId, isOpenResult);
                }

                @Override
                public void onFailure(Call<List<com.example.azotamini.core.model.ExamRoomResultStudent>> call, Throwable t) {
                    handleEndRoomNetworkError(t);
                }
            });
        } else {
            deleteRoomAndFinish(sessionId, isOpenResult);
        }
    }

    private void deleteRoomAndFinish(String sessionId, boolean isOpenResult) {
        if (roomId == null || roomId.trim().isEmpty()) {
            retryEndRoom("Không xác định được phòng cần đóng. Hãy tải lại phòng.");
            return;
        }
        api.deleteExamRoom("eq." + roomId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) finishAndOpenResult(sessionId, isOpenResult);
                else handleEndRoomError(response);
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                handleEndRoomNetworkError(t);
            }
        });
    }

    private void retryEndRoom(String message) {
        if (isFinishing() || isDestroyed()) return;
        binding.teacherBtnEndRoom.setEnabled(true);
        binding.teacherBtnEndRoom.setText("Thử kết thúc lại");
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void finishAndOpenResult(String sessionId, boolean isOpenResult) {
        if (realtimeClient != null) realtimeClient.disconnect();
        pollingHandler.removeCallbacks(pollingRunnable);

        if (isOpenResult) {
            Intent intent = new Intent(TeacherRoomLobbyActivity.this, TeacherRoomResultDetailActivity.class);
            intent.putExtra("SESSION_ID", sessionId);
            intent.putExtra("session_id", sessionId);
            intent.putExtra("EXAM_ID", examId);
            intent.putExtra("exam_id", examId);
            intent.putExtra("EXAM_TITLE", examTitle);
            intent.putExtra("exam_title", examTitle);
            intent.putExtra("ROOM_NAME", roomName);
            intent.putExtra("EXTRA_ROOM_NAME", roomName);
            intent.putExtra("ROOM_CODE", examCode);
            intent.putExtra("room_code", examCode);
            startActivity(intent);
        }
        finish();
    }

    private void handleEndRoomError(Response<?> response) {
        if (isFinishing() || isDestroyed()) return;
        if (response.isSuccessful()) {
            retryEndRoom("Máy chủ chưa xác nhận đầy đủ dữ liệu. Hãy thử lại.");
            return;
        }
        binding.teacherBtnEndRoom.setEnabled(true);
        binding.teacherBtnEndRoom.setText("Kết thúc phòng thi");
        if (response.code() == 401) {
            sessionManager.clearSession();
            Toast.makeText(this, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.", Toast.LENGTH_LONG).show();
            try {
                Intent intent = new Intent(this, Class.forName("com.example.azotamini.core.auth.LoginActivity"));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } catch (ClassNotFoundException e) {
                e.printStackTrace();
            }
        } else {
            String error = "";
            try { if (response.errorBody() != null) error = response.errorBody().string(); } catch (Exception ignored) {}
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Lỗi kết thúc phòng")
                    .setMessage("Mã: " + response.code() + "\n" + error)
                    .setPositiveButton("Đóng", null).show();
        }
    }

    private void handleEndRoomNetworkError(Throwable t) {
        retryEndRoom("Kết nối bị gián đoạn. Hãy kiểm tra trạng thái phòng và thử lại.");
    }

    private void setupRecyclerView() {
        adapter = new TeacherRoomStudentAdapter(studentList);
        binding.teacherRvStudents.setLayoutManager(new LinearLayoutManager(this));
        binding.teacherRvStudents.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionGuard != null) sessionGuard.stop();
        sessionGuard = new com.example.azotamini.core.session.SingleSessionGuard(this, sessionManager, deviceLabel -> handleSessionKicked(deviceLabel));
        sessionGuard.start();

        loadLatestRoomState();
        loadStudents(false);
        if (realtimeClient != null) {
            realtimeClient.connect();
        }
        pollingHandler.removeCallbacks(pollingRunnable);
        pollingHandler.postDelayed(pollingRunnable, isWebSocketConnected ? 10000L : 2000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
        pollingHandler.removeCallbacks(pollingRunnable);
        if (realtimeClient != null) {
            realtimeClient.disconnect();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
        pollingHandler.removeCallbacks(pollingRunnable);
        if (realtimeClient != null) {
            realtimeClient.disconnect();
        }
    }

    private void handleSessionKicked(String deviceLabel) {
        if (realtimeClient != null) {
            realtimeClient.disconnect();
        }
        pollingHandler.removeCallbacks(pollingRunnable);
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
                        Intent intent = new Intent(TeacherRoomLobbyActivity.this, clazz);
                        intent.putExtra("EXTRA_SELECTED_ROLE", "TEACHER");
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                    } catch (ClassNotFoundException e) {
                        e.printStackTrace();
                    }
                    finish();
                })
                .show();
    }

    private void loadStudents(boolean showLoading) {
        if (examCode == null || examCode.trim().isEmpty()) {
            Log.w(TAG, "examCode is null or empty, skipping student load");
            if (showLoading) binding.teacherSwipeRefresh.setRefreshing(false);
            return;
        }

        if (isLoadingParticipants) {
            pendingReload = true;
            return;
        }
        isLoadingParticipants = true;

        if (showLoading) binding.teacherSwipeRefresh.setRefreshing(true);
        
        api.getRoomParticipants("eq." + examId, "eq." + examCode, "joined_at.asc").enqueue(new Callback<List<RoomParticipant>>() {
            @Override
            public void onResponse(Call<List<RoomParticipant>> call, Response<List<RoomParticipant>> response) {
                isLoadingParticipants = false;
                if (showLoading) binding.teacherSwipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    studentList.clear();
                    studentList.addAll(response.body());
                    adapter.notifyDataSetChanged();
                    binding.teacherTvStudentCount.setText("Học sinh đã vào phòng (" + studentList.size() + ")");
                    binding.teacherTvEmptyStudents.setVisibility(studentList.isEmpty() ? View.VISIBLE : View.GONE);
                    if (studentList.isEmpty()) {
                        binding.teacherTvEmptyStudents.setText("Đang chờ học sinh vào phòng...");
                    }
                } else {
                    String error = "";
                    try { if (response.errorBody() != null) error = response.errorBody().string(); } catch (Exception ignored) {}
                    Log.e(TAG, "Lỗi tải học sinh: " + response.code() + " " + error);
                }
                if (pendingReload) {
                    pendingReload = false;
                    loadStudents(false);
                }
            }

            @Override
            public void onFailure(Call<List<RoomParticipant>> call, Throwable t) {
                isLoadingParticipants = false;
                if (showLoading) binding.teacherSwipeRefresh.setRefreshing(false);
                Log.e(TAG, "Lỗi mạng tải học sinh", t);
                if (pendingReload) {
                    pendingReload = false;
                    loadStudents(false);
                }
            }
        });
    }
}
