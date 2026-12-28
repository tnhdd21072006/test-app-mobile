package com.example.azotamini.student;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.azotamini.core.model.ExamRoom;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.student.databinding.StudentActivityWaitingBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình Phòng chờ làm bài thi dành cho Sinh viên (Student Waiting Activity).
 * Thực hiện polling kiểm tra trạng thái phòng thi từ server mỗi 3 giây.
 * Khi giáo viên mở phòng thi/bắt đầu bài thi, tự động chuyển sinh viên vào `StudentExamRoomActivity`.
 */
public class StudentWaitingActivity extends AppCompatActivity {
    private StudentActivityWaitingBinding binding;
    private SupabaseRestApi api;
    private SessionManager sessionManager;
    private com.example.azotamini.core.session.SingleSessionGuard sessionGuard;
    
    private String examId;
    private String roomId;
    private String roomCode;
    private String examTitle;
    private String roomName;
    private int durationMinutes;
    private boolean shuffleQuestions;
    private boolean shuffleOptions;
    private boolean allowViewAnswers;

    /** Handler thực hiện kiểm tra trạng thái phòng thi định kỳ (Polling) */
    private Handler pollingHandler = new Handler(Looper.getMainLooper());
    private Runnable pollingRunnable = new Runnable() {
        @Override
        public void run() {
            checkRoomStatus();
            pollingHandler.postDelayed(this, 3000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = StudentActivityWaitingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        api = RetrofitClient.getInstance(this).getRestApi();
        sessionManager = new SessionManager(this);

        examId = getIntent().getStringExtra("EXAM_ID");
        if (examId != null) examId = examId.trim();
        if (examId == null || examId.isEmpty()) {
            Toast.makeText(this, "Không xác định được ID đề thi", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        roomId = getIntent().getStringExtra("EXTRA_ROOM_ID");
        roomCode = getIntent().getStringExtra("EXAM_CODE");
        examTitle = getIntent().getStringExtra("EXAM_TITLE");
        roomName = getIntent().getStringExtra("ROOM_NAME");
        if (roomName == null || roomName.trim().isEmpty()) {
            roomName = getIntent().getStringExtra("EXTRA_ROOM_NAME");
        }
        durationMinutes = getIntent().getIntExtra("DURATION_MINUTES", 0);
        shuffleQuestions = getIntent().getBooleanExtra("SHUFFLE_QUESTIONS", false);
        shuffleOptions = getIntent().getBooleanExtra("SHUFFLE_OPTIONS", false);

        binding.toolbar.setNavigationOnClickListener(v -> leaveRoom());
        binding.btnLeave.setOnClickListener(v -> leaveRoom());

        String mainTitle = (roomName != null && !roomName.trim().isEmpty()) ? roomName : (examTitle != null ? examTitle : "Đề thi");
        binding.tvExamTitle.setText(mainTitle);
        binding.tvRoomCode.setText(roomCode);
        binding.tvDuration.setText("Thời gian thi: " + durationMinutes + " phút");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionGuard != null) sessionGuard.stop();
        sessionGuard = new com.example.azotamini.core.session.SingleSessionGuard(this, sessionManager, deviceLabel -> handleSessionKicked(deviceLabel));
        sessionGuard.start();

        pollingHandler.post(pollingRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
        pollingHandler.removeCallbacks(pollingRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
        pollingHandler.removeCallbacks(pollingRunnable);
    }

    private void handleSessionKicked(String deviceLabel) {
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
                        Intent intent = new Intent(StudentWaitingActivity.this, clazz);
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

    private void checkRoomStatus() {
        if (roomCode == null || roomCode.trim().isEmpty()) return;

        api.getExamRoomByCode("eq." + roomCode).enqueue(new Callback<List<ExamRoom>>() {
            @Override
            public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                if (response.isSuccessful()) {
                    List<ExamRoom> list = response.body();
                    if (list == null || list.isEmpty()) {
                        handleRoomClosed();
                        return;
                    }

                    ExamRoom room = list.get(0);
                    if ("CLOSED".equalsIgnoreCase(room.status)) {
                        handleRoomClosed();
                        return;
                    }

                    if (examId == null || !examId.equals(room.examId) || (roomId != null && !roomId.equals(room.id))) {
                        handleRoomClosed();
                        return;
                    }
                    if (room.isStarted()) {
                        roomId = room.id;
                        pollingHandler.removeCallbacks(pollingRunnable);

                        durationMinutes = room.durationMinutes;
                        shuffleQuestions = room.shuffleQuestions;
                        shuffleOptions = room.shuffleOptions;
                        allowViewAnswers = room.allowViewAnswers;
                        if (room.roomName != null && !room.roomName.trim().isEmpty()) {
                            roomName = room.roomName;
                        }

                        updateParticipantStatusAndEnterExam("IN_PROGRESS");
                    }
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                // Ignore network error during polling
            }
        });
    }

    private void handleRoomClosed() {
        pollingHandler.removeCallbacks(pollingRunnable);
        new MaterialAlertDialogBuilder(StudentWaitingActivity.this)
                .setTitle("Thông báo")
                .setMessage("Giáo viên đã kết thúc phòng thi.")
                .setCancelable(false)
                .setPositiveButton("Đóng", (d, w) -> finish())
                .show();
    }

    private void updateParticipantStatusAndEnterExam(String newStatus) {
        Map<String, Object> data = new HashMap<>();
        data.put("status", newStatus);
        
        binding.btnLeave.setEnabled(false);
        
        api.updateRoomParticipantStatus("eq." + examId, "eq." + roomCode, "eq." + sessionManager.getUserId(), data).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    enterExamRoom();
                } else {
                    binding.btnLeave.setEnabled(true);
                    Toast.makeText(StudentWaitingActivity.this, "Không cập nhật được trạng thái vào phòng. Vui lòng kiểm tra mạng và thử lại.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                binding.btnLeave.setEnabled(true);
                Toast.makeText(StudentWaitingActivity.this, "Không cập nhật được trạng thái vào phòng. Vui lòng kiểm tra mạng và thử lại.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void enterExamRoom() {
        try {
            Class<?> clazz = Class.forName("com.example.azotamini.examroom.StudentExamRoomActivity");
            Intent intent = new Intent(this, clazz);
            intent.putExtra("EXTRA_EXAM_ID", examId);
            intent.putExtra("EXTRA_ROOM_ID", roomId);
            intent.putExtra("EXTRA_EXAM_TITLE", examTitle);
            intent.putExtra("EXTRA_ROOM_NAME", roomName != null ? roomName : examTitle);
            intent.putExtra("ROOM_NAME", roomName != null ? roomName : examTitle);
            intent.putExtra("EXTRA_DURATION", durationMinutes);
            intent.putExtra("EXTRA_SHUFFLE_QUESTIONS", shuffleQuestions);
            intent.putExtra("EXTRA_SHUFFLE_OPTIONS", shuffleOptions);
            intent.putExtra("EXTRA_ROOM_CODE", roomCode);
            intent.putExtra("ALLOW_VIEW_ANSWERS", allowViewAnswers);
            startActivity(intent);
            finish();
        } catch (ClassNotFoundException e) {
            Toast.makeText(this, "Module thi chưa được tích hợp", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void leaveRoom() {
        pollingHandler.removeCallbacks(pollingRunnable);
        String studentId = sessionManager.getUserId();
        if (examId == null || examId.isEmpty() || studentId == null || studentId.isEmpty()) {
            finish();
            return;
        }
        api.deleteRoomParticipant("eq." + examId, "eq." + roomCode, "eq." + studentId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                finish();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                finish();
            }
        });
    }
}
