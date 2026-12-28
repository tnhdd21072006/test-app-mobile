package com.example.azotamini.examroom;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.core.utils.QuestionText;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.examroom.databinding.ExamActivityRoomBinding;
import com.google.gson.Gson;
import com.google.android.material.bottomsheet.BottomSheetDialog;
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
 * Activity trung tâm làm bài thi dành cho Sinh viên (Student Exam Room).
 * Xử lý tải câu hỏi, xáo trộn câu hỏi/đáp án, lưu nháp tiến độ (Draft Store), đếm ngược thời gian thi,
 * chống gian lận (bắt sự kiện chuyển tab/rời app, chụp ảnh màn hình, chia màn hình) và nộp bài chấm điểm tự động.
 */
public class StudentExamRoomActivity extends AppCompatActivity {
    private ExamActivityRoomBinding binding;
    private SessionManager sessionManager;
    private com.example.azotamini.core.session.ExamDraftStore drafts;
    private String roomId;
    private boolean restoredDraft;
    private final Gson draftJson = new Gson();
    private SupabaseRestApi api;

    private String examId;
    private String examTitle;
    private int durationMinutes;
    private boolean shuffleQuestions;
    private boolean shuffleOptions;
    private boolean allowViewAnswers;

    private ExamSubmissionViewModel sender;
    private List<Question> questionList;
    private ExamProgress progress;
    private int currentQuestionIndex;
    private Map<String, String> selectedOptions;
    private Set<String> uncertainIds;
    private Call<List<Question>> questionRequest;
    private final android.os.Handler progressHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable progressRunnable = this::sendProgressToServer;

    private CountDownTimer timer;
    private boolean isSubmitted = false;
    private String roomCode;
    private String roomName;
    private String examStartedAtUtc;
    private com.example.azotamini.core.session.SingleSessionGuard sessionGuard;

    private boolean isHandlingSessionKick = false;
    private boolean hasFinishedKickFlow = false;
    private android.os.Handler kickTimeoutHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable kickTimeoutRunnable;

    // Anti-cheat variables
    private boolean isSubmittingOrFinished = false;
    private boolean isInternalDialogShowing = false;
    private boolean wasInMultiWindow = false;
    private long lastExitViolationAt = 0;
    private long lastScreenshotAt = 0;
    private long leaveStartTimeMs = 0;
    private int cheatCount = 0;
    
    private List<com.example.azotamini.core.model.CheatLog> pendingCheatLogs = new ArrayList<>();
    private com.example.azotamini.core.model.CheatLog lastCreatedExitLog = null;
    
    private android.app.Activity.ScreenCaptureCallback screenCaptureCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = ExamActivityRoomBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        sessionManager = new SessionManager(this);
        api = RetrofitClient.getInstance(this).getRestApi();

        examId = getIntent().getStringExtra("EXTRA_EXAM_ID");
        examTitle = getIntent().getStringExtra("EXTRA_EXAM_TITLE");
        roomName = getIntent().getStringExtra("EXTRA_ROOM_NAME");
        if (roomName == null || roomName.trim().isEmpty()) {
            roomName = getIntent().getStringExtra("ROOM_NAME");
        }

        durationMinutes = getIntent().getIntExtra("EXTRA_DURATION", 15);
        if (durationMinutes <= 0) durationMinutes = 15;
        shuffleQuestions = getIntent().getBooleanExtra("EXTRA_SHUFFLE_QUESTIONS", false);
        shuffleOptions = getIntent().getBooleanExtra("EXTRA_SHUFFLE_OPTIONS", false);
        roomCode = getIntent().getStringExtra("EXTRA_ROOM_CODE");
        allowViewAnswers = getIntent().getBooleanExtra("ALLOW_VIEW_ANSWERS", getIntent().getBooleanExtra("EXTRA_ALLOW_VIEW_ANSWERS", false));

        if ((roomName == null || roomName.trim().isEmpty() || roomName.equals(examTitle)) && roomCode != null && !roomCode.isEmpty()) {
            api.getExamRoomByCode("eq." + roomCode).enqueue(new Callback<List<com.example.azotamini.core.model.ExamRoom>>() {
                @Override
                public void onResponse(Call<List<com.example.azotamini.core.model.ExamRoom>> call, Response<List<com.example.azotamini.core.model.ExamRoom>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        com.example.azotamini.core.model.ExamRoom room = response.body().get(0);
                        if (room.roomName != null && !room.roomName.trim().isEmpty()) {
                            roomName = room.roomName;
                        }
                    }
                }
                @Override
                public void onFailure(Call<List<com.example.azotamini.core.model.ExamRoom>> call, Throwable t) {}
            });
        }

        roomId = getIntent().getStringExtra("EXTRA_ROOM_ID");
        if (roomId == null) roomId = getIntent().getStringExtra("ROOM_ID");
        drafts = new com.example.azotamini.core.session.ExamDraftStore(this, sessionManager.getUserId());
        sender = new androidx.lifecycle.ViewModelProvider(this).get(ExamSubmissionViewModel.class);
        if (sender.progress == null) {
            String saved = drafts.read(roomId, examId, roomCode);
            if (saved == null && savedInstanceState != null) saved = savedInstanceState.getString("exam_progress");
            if (saved != null) {
                try {
                    sender.progress = draftJson.fromJson(saved, ExamProgress.class);
                } catch (com.google.gson.JsonParseException damaged) {
                    Toast.makeText(this, "Không đọc được bài đã lưu. Hãy liên hệ giáo viên.", Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
            }
            restoredDraft = sender.progress != null;
            if (!restoredDraft) sender.progress = new ExamProgress();
        }
        progress = sender.progress;
        questionList = sender.questions;
        selectedOptions = progress.selections;
        uncertainIds = progress.flags;
        currentQuestionIndex = progress.index;
        cheatCount = progress.violations;
        examStartedAtUtc = progress.startedAt;
        binding.examBtnSubmit.setEnabled(false);
        binding.examBtnList.setEnabled(false);
        binding.examCbUncertain.setEnabled(false);

        binding.examToolbar.setTitle(examTitle != null ? examTitle : "Làm bài thi");
        binding.examToolbar.setSubtitle("Vi phạm: " + cheatCount);
        binding.examToolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        binding.examToolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        binding.examBtnPrev.setOnClickListener(v -> {
            if (currentQuestionIndex > 0) {
                currentQuestionIndex--;
                updateQuestionUI();
            }
        });

        binding.examBtnNext.setOnClickListener(v -> {
            if (currentQuestionIndex < questionList.size() - 1) {
                currentQuestionIndex++;
                updateQuestionUI();
            }
        });

        binding.examBtnList.setOnClickListener(v -> showBottomSheet());
        binding.examBtnSubmit.setOnClickListener(v -> checkBeforeSubmit());
        binding.examCbUncertain.setSaveEnabled(false);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (sender.status.getValue() == ExamSubmissionViewModel.Status.SENDING) {
                    Toast.makeText(StudentExamRoomActivity.this, "Hãy hoàn tất nộp bài trước khi thoát.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (isSubmitted) {
                    finish();
                    return;
                }
                isInternalDialogShowing = true;
                new MaterialAlertDialogBuilder(StudentExamRoomActivity.this)
                        .setTitle("Cảnh báo")
                        .setMessage("Tiến độ được lưu trên máy này. Thời gian thi vẫn tiếp tục khi bạn thoát. Bạn muốn thoát phòng?")
                        .setPositiveButton("Thoát", (dialog, which) -> {
                            saveDraft();
                            finish();
                        })
                        .setNegativeButton("Hủy", null)
                        .setOnDismissListener(d -> isInternalDialogShowing = false)
                        .show();
            }
        });

        sender.status.observe(this, this::onSubmissionStatus);
        if (questionList.isEmpty()) loadQuestions();
        else syncServerClock(this::displayAttempt);
    }

    private void saveDraft() {
        if (progress == null || questionList.isEmpty() || isSubmitted
                || sender.status.getValue() == ExamSubmissionViewModel.Status.COMPLETE) return;
        progress.index = currentQuestionIndex;
        progress.violations = cheatCount;
        drafts.save(roomId, examId, roomCode, draftJson.toJson(progress));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        saveDraft();
        if (roomId == null && progress != null) outState.putString("exam_progress", draftJson.toJson(progress));
    }

    private void loadQuestions() {
        binding.examLoading.setVisibility(View.VISIBLE);
        questionRequest = api.studentExamQuestions(ExamSubmissionViewModel.room(roomId, examId, roomCode));
        questionRequest.enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                if (call.isCanceled() || isFinishing() || isDestroyed() || isHandlingSessionKick) return;
                binding.examLoading.setVisibility(View.GONE);
                if (!response.isSuccessful() || !progress.prepare(response.body(), shuffleQuestions, shuffleOptions)) {
                    showLoadError("Chưa tải được đề hợp lệ. Hãy thử lại hoặc liên hệ giáo viên.");
                    return;
                }
                questionList.clear();
                questionList.addAll(response.body());
                syncServerClock(StudentExamRoomActivity.this::displayAttempt);
            }

            @Override
            public void onFailure(Call<List<Question>> call, Throwable t) {
                if (!call.isCanceled() && !isFinishing() && !isDestroyed() && !isHandlingSessionKick) {
                    showLoadError("Lỗi mạng khi tải đề.");
                }
            }
        });
    }

    private Map<String, Object> examContextRequest() {
        Map<String, Object> request = new HashMap<>();
        request.put("p_exam_id", examId);
        request.put("p_room_code", roomCode);
        return request;
    }

    private void syncServerClock(Runnable onReady) {
        api.studentExamContext(examContextRequest()).enqueue(new Callback<com.google.gson.JsonObject>() {
            @Override public void onResponse(Call<com.google.gson.JsonObject> call, Response<com.google.gson.JsonObject> response) {
                if (isFinishing() || isDestroyed() || isHandlingSessionKick) return;
                com.google.gson.JsonObject body = response.body();
                if (!response.isSuccessful() || body == null || !body.has("started_at") || !body.has("server_now")) {
                    showLoadError("Không nhận được thời gian thi từ máy chủ. Hãy thử lại.");
                    return;
                }
                int serverMinutes = body.has("duration_minutes") ? body.get("duration_minutes").getAsInt() : durationMinutes;
                durationMinutes = serverMinutes > 0 ? serverMinutes : durationMinutes;
                examStartedAtUtc = body.get("started_at").getAsString();
                progress.syncServerClock(examStartedAtUtc, body.get("server_now").getAsString(), durationMinutes,
                        SystemClock.elapsedRealtime(), System.currentTimeMillis(), android.provider.Settings.Global.getInt(
                                getContentResolver(), android.provider.Settings.Global.BOOT_COUNT, -1));
                saveDraft();
                if (onReady != null) onReady.run();
            }
            @Override public void onFailure(Call<com.google.gson.JsonObject> call, Throwable t) {
                if (!isFinishing() && !isDestroyed()) showLoadError("Lỗi mạng khi đồng bộ thời gian thi.");
            }
        });
    }

    private void scheduleProgressSync() {
        progressHandler.removeCallbacks(progressRunnable);
        progressHandler.postDelayed(progressRunnable, 500);
    }

    private void sendProgressToServer() {
        if (questionList.isEmpty() || progress.submittedAt != null) return;
        Map<String, Object> request = new HashMap<>();
        request.put("p_exam_id", examId);
        request.put("p_room_code", roomCode);
        request.put("p_current_question_index", currentQuestionIndex);
        request.put("p_answered_count", selectedOptions.size());
        request.put("p_flagged_count", uncertainIds.size());
        api.updateExamProgress(request).enqueue(new Callback<Void>() {
            @Override public void onResponse(Call<Void> call, Response<Void> response) {
                if (!response.isSuccessful()) android.util.Log.w("ExamProgress", "Supabase progress update failed: " + response.code());
            }
            @Override public void onFailure(Call<Void> call, Throwable t) {
                android.util.Log.w("ExamProgress", "Could not sync exam progress", t);
            }
        });
    }

    private void showLoadError(String message) {
        binding.examLoading.setVisibility(View.GONE);
        isInternalDialogShowing = true;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Không thể bắt đầu thi")
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton("Thử lại", (dialog, which) -> loadQuestions())
                .setNegativeButton("Thoát", (dialog, which) -> finish())
                .setOnDismissListener(dialog -> isInternalDialogShowing = false)
                .show();
    }

    private void displayAttempt() {
        binding.examBtnList.setEnabled(true);
        binding.examBtnSubmit.setEnabled(true);
        binding.examCbUncertain.setEnabled(progress.submittedAt == null);
        if (restoredDraft && progress.submittedAt == null) {
            Toast.makeText(this, "Đã khôi phục bài làm trên máy này.", Toast.LENGTH_SHORT).show();
            restoredDraft = false;
        }
        if (progress.submittedAt == null) {
            startTimer();
        } else if (sender.status.getValue() == null) {
            // Restored after process death: rejoin the same submission, never reopen editing.
            submitExam();
        }
        updateQuestionUI();
    }

    private void startTimer() {
        long totalMillis = progress.remainingMillis(SystemClock.elapsedRealtime(), durationMinutes,
                System.currentTimeMillis(), android.provider.Settings.Global.getInt(
                        getContentResolver(), android.provider.Settings.Global.BOOT_COUNT, -1));
        timer = new CountDownTimer(totalMillis, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                int secondsLeft = (int) (millisUntilFinished / 1000);
                int minutes = secondsLeft / 60;
                int seconds = secondsLeft % 60;
                binding.examTvTimer.setText(String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds));
                
                if (secondsLeft < 60) {
                    binding.examTvTimer.setTextColor(ContextCompat.getColor(StudentExamRoomActivity.this, R.color.exam_color_warning));
                }
            }

            @Override
            public void onFinish() {
                binding.examTvTimer.setText("00:00");
                Toast.makeText(StudentExamRoomActivity.this, "Hết giờ làm bài, hệ thống đang tự động nộp bài...", Toast.LENGTH_LONG).show();
                submitExam();
            }
        };
        timer.start();
    }

    private void updateQuestionUI() {
        if (questionList.isEmpty()) return;

        binding.examCompletion.setMax(questionList.size());
        binding.examCompletion.setProgressCompat(selectedOptions.size(), false);
        binding.examTvProgress.setText(String.format(java.util.Locale.US, "Đã làm: %d/%d", selectedOptions.size(), questionList.size()));

        saveDraft();
        Question q = questionList.get(currentQuestionIndex);
        binding.examTvQLabel.setText("Câu " + (currentQuestionIndex + 1));
        
        // Remove listener temporarily to avoid trigger
        binding.examCbUncertain.setOnCheckedChangeListener(null);
        binding.examCbUncertain.setChecked(uncertainIds.contains(q.id));
        binding.examCbUncertain.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                uncertainIds.add(q.id);
            } else {
                uncertainIds.remove(q.id);
            }
            saveDraft();
            scheduleProgressSync();
        });

        binding.examTvQContent.setText(QuestionText.withoutNumber(q.content));
        scheduleProgressSync();
        binding.examBtnPrev.setVisibility(currentQuestionIndex > 0 ? View.VISIBLE : View.INVISIBLE);
        binding.examBtnNext.setVisibility(currentQuestionIndex < questionList.size() - 1 ? View.VISIBLE : View.INVISIBLE);

        binding.examLlOptions.removeAllViews();
        if (q.options != null) {
            String[] labels = {"A", "B", "C", "D"};
            String currentSelected = selectedOptions.get(q.id);
            
            for (int i = 0; i < q.options.size(); i++) {
                Option opt = q.options.get(i);
                TextView tv = new TextView(this);
                String prefix = (i < labels.length) ? labels[i] : "?";
                tv.setText(prefix + ". " + opt.content);
                
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, 0, (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16, getResources().getDisplayMetrics()));
                tv.setLayoutParams(lp);
                
                int padH = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16, getResources().getDisplayMetrics());
                int padV = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 12, getResources().getDisplayMetrics());
                tv.setPadding(padH, padV, padH, padV);
                
                if (opt.id.equals(currentSelected)) {
                    tv.setBackgroundResource(R.drawable.exam_bg_option_selected);
                    tv.setTextColor(ContextCompat.getColor(this, R.color.exam_color_selected_stroke));
                    tv.setTypeface(null, android.graphics.Typeface.BOLD);
                } else {
                    tv.setBackgroundResource(R.drawable.exam_bg_option_default);
                    tv.setTextColor(ContextCompat.getColor(this, R.color.exam_color_text_primary));
                    tv.setTypeface(null, android.graphics.Typeface.NORMAL);
                }
                
                tv.setOnClickListener(v -> {
                    if (progress.submittedAt != null || SystemClock.elapsedRealtime() >= progress.deadlineMillis) return;
                    selectedOptions.put(q.id, opt.id);
                    updateQuestionUI();
                });
                
                binding.examLlOptions.addView(tv);
            }
        }
    }

    private void showBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.exam_bottom_sheet_questions, null);
        RecyclerView rv = view.findViewById(R.id.exam_rv_questions_grid);
        rv.setLayoutManager(new GridLayoutManager(this, 5));
        GridQuestionAdapter adapter = new GridQuestionAdapter(questionList, selectedOptions, uncertainIds, position -> {
            currentQuestionIndex = position;
            updateQuestionUI();
            dialog.dismiss();
        });
        rv.setAdapter(adapter);
        dialog.setContentView(view);
        isInternalDialogShowing = true;
        dialog.setOnDismissListener(d -> isInternalDialogShowing = false);
        dialog.show();
    }

    private void checkBeforeSubmit() {
        if (isSubmittingOrFinished || questionList.isEmpty()) return;
        if (progress.submittedAt != null) {
            submitExam();
            return;
        }

        int answered = selectedOptions.size();
        int total = questionList.size();
        int unAnswered = total - answered;
        int uncertain = uncertainIds.size();

        StringBuilder msg = new StringBuilder();
        msg.append("Bạn đã làm ").append(answered).append("/").append(total).append(" câu.\n");
        if (unAnswered > 0 || uncertain > 0) {
            msg.append("Bạn còn ");
            if (unAnswered > 0) msg.append(unAnswered).append(" câu chưa làm");
            if (unAnswered > 0 && uncertain > 0) msg.append(" và ");
            if (uncertain > 0) msg.append(uncertain).append(" câu chưa chắc chắn");
            msg.append(". ");
        }
        msg.append("Bạn có chắc muốn nộp bài?");

        isInternalDialogShowing = true;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Nộp bài")
                .setMessage(msg.toString())
                .setPositiveButton("Nộp bài", (dialog, which) -> submitExam())
                .setNegativeButton("Hủy", null)
                .setOnDismissListener(d -> isInternalDialogShowing = false)
                .show();
    }

    private void submitExam() {
        submitExam(false, null);
    }

    private void submitExam(boolean isAutoSubmitByKick, String kickDeviceLabel) {
        if (questionList.isEmpty()) {
            if (isAutoSubmitByKick) finishKickFlow(false, kickDeviceLabel);
            return;
        }
        if (!isAutoSubmitByKick && (isSubmitted || isSubmittingOrFinished)) return;
        isSubmittingOrFinished = true;
        if (timer != null) timer.cancel();

        binding.examBtnSubmit.setEnabled(false);
        binding.examLoading.setVisibility(View.VISIBLE);

        if (progress.submittedAt == null) progress.submittedAt = DateTimeUtils.nowUtcIso();
        binding.examCbUncertain.setEnabled(false);
        progress.violations = cheatCount;
        sender.send(api, roomId, examId, roomCode, isAutoSubmitByKick ? kickDeviceLabel : null);
        saveDraft();
    }

    private void onSubmissionStatus(ExamSubmissionViewModel.Status status) {
        if (isFinishing() || isDestroyed() || hasFinishedKickFlow) return;
        boolean sending = status == ExamSubmissionViewModel.Status.SENDING;
        boolean failed = status == ExamSubmissionViewModel.Status.FAILED;
        isSubmittingOrFinished = !failed;
        isSubmitted = status == ExamSubmissionViewModel.Status.COMPLETE;
        binding.examBtnSubmit.setEnabled(failed);
        binding.examLoading.setVisibility(sending ? View.VISIBLE : View.GONE);
        binding.examTvTimer.setText(sending ? "Đang chấm" : "Đã khóa");
        if (sending) return;
        if (failed) {
            saveDraft();
            if (sender.kickLabel != null) {
                finishKickFlow(false, sender.kickLabel);
            } else {
                binding.examBtnSubmit.setText("Nộp lại");
                Toast.makeText(this, sender.error, Toast.LENGTH_LONG).show();
            }
            return;
        }
        drafts.clear(roomId, examId, roomCode);
        String submissionId = progress.submissionId;
        Submission saved = sender.submission;
        attachCheatLogs(submissionId);
        allowViewAnswers = Boolean.TRUE.equals(saved.allowReviewSnapshot);
        if (sender.kickLabel != null) finishKickFlow(true, sender.kickLabel);
        else showResult(saved.score, saved.totalCorrect, saved.totalQuestions, submissionId,
                saved.startedAt, saved.submittedAt);
    }

    private void attachCheatLogs(String submissionId) {
        // 1. Send pending cheat logs with submissionId
        if (!pendingCheatLogs.isEmpty() && submissionId != null) {
            for (com.example.azotamini.core.model.CheatLog pLog : new ArrayList<>(pendingCheatLogs)) {
                pLog.submissionId = submissionId;
                api.createCheatLog("return=representation", pLog).enqueue(new Callback<List<com.example.azotamini.core.model.CheatLog>>() {
                    @Override public void onResponse(Call<List<com.example.azotamini.core.model.CheatLog>> c, Response<List<com.example.azotamini.core.model.CheatLog>> r) {}
                    @Override public void onFailure(Call<List<com.example.azotamini.core.model.CheatLog>> c, Throwable t) {}
                });
            }
            pendingCheatLogs.clear();
        }

        // 2. Update existing cheat logs where submission_id IS NULL for (exam_id, room_code, student_id)
        if (submissionId != null) {
            Map<String, Object> patchData = new HashMap<>();
            patchData.put("submission_id", submissionId);
            api.updateCheatLogsSubmissionId("eq." + examId, "eq." + roomCode, "eq." + sessionManager.getUserId(), "is.null", patchData)
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (!response.isSuccessful()) {
                            android.util.Log.w("AntiCheatDebug", "updateCheatLogsSubmissionId failed code: " + response.code());
                        }
                    }
                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        android.util.Log.w("AntiCheatDebug", "updateCheatLogsSubmissionId error", t);
                    }
                });
        }
    }

    private void registerScreenshotCallback() {
        if (android.os.Build.VERSION.SDK_INT >= 34) { // UPSIDE_DOWN_CAKE
            screenCaptureCallback = () -> handleViolation("SCREENSHOT", "Chụp màn hình", null, null);
            try {
                registerScreenCaptureCallback(getMainExecutor(), screenCaptureCallback);
            } catch (SecurityException e) {
                android.util.Log.e("AntiCheat", "Missing DETECT_SCREEN_CAPTURE permission", e);
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerScreenshotCallback();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (android.os.Build.VERSION.SDK_INT >= 34 && screenCaptureCallback != null) {
            try {
                unregisterScreenCaptureCallback(screenCaptureCallback);
            } catch (Exception ignored) { }
        }

        if (!isChangingConfigurations() && !isFinishing() && !isSubmittingOrFinished) {
            handleViolation("EXIT_APP", "Thoát ứng dụng", null, null);
            leaveStartTimeMs = System.currentTimeMillis();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus && !isInternalDialogShowing && !isChangingConfigurations() && !isSubmittingOrFinished) {
            handleViolation("EXIT_APP", "Mất focus ứng dụng (Có thể kéo thanh thông báo hoặc bật đa nhiệm)", null, null);
            if (leaveStartTimeMs == 0) leaveStartTimeMs = System.currentTimeMillis();
        }
    }

    @Override
    public void onMultiWindowModeChanged(boolean isInMultiWindowMode, android.content.res.Configuration newConfig) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig);
        if (isInMultiWindowMode) {
            if (!wasInMultiWindow) {
                wasInMultiWindow = true;
                handleViolation("SPLIT_SCREEN", "Chia đôi màn hình", null, null);
            }
        } else {
            wasInMultiWindow = false;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionGuard != null) sessionGuard.stop();
        sessionGuard = new com.example.azotamini.core.session.SingleSessionGuard(this, sessionManager, deviceLabel -> handleSessionKicked(deviceLabel));
        sessionGuard.start();

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            if (isInMultiWindowMode() && !wasInMultiWindow) {
                wasInMultiWindow = true;
                handleViolation("SPLIT_SCREEN", "Chia đôi màn hình", null, null);
            }
        }

        if (leaveStartTimeMs > 0 && !isSubmittingOrFinished) {
            long nowMs = System.currentTimeMillis();
            long durationSeconds = (nowMs - leaveStartTimeMs) / 1000;
            leaveStartTimeMs = 0;

            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US);
            sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            String returnedAtStr = sdf.format(new java.util.Date(nowMs));

            if (lastCreatedExitLog != null) {
                lastCreatedExitLog.returnedAt = returnedAtStr;
                lastCreatedExitLog.durationSeconds = (int) durationSeconds;
                if (lastCreatedExitLog.id != null) {
                    api.updateCheatLog("eq." + lastCreatedExitLog.id, lastCreatedExitLog).enqueue(new Callback<Void>() {
                        @Override public void onResponse(Call<Void> c, Response<Void> r) {}
                        @Override public void onFailure(Call<Void> c, Throwable t) {}
                    });
                }
            }
        }
    }

    @Override
    protected void onPause() {
        saveDraft();
        super.onPause();
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
    }

    private void handleViolation(String type, String note, Long durationSecs, String returnedAtStr) {
        if (isSubmittingOrFinished || progress == null || progress.submittedAt != null) return;

        long now = System.currentTimeMillis();
        if ("SCREENSHOT".equals(type)) {
            if (now - lastScreenshotAt < 1500) return;
            lastScreenshotAt = now;
        } else if ("EXIT_APP".equals(type)) {
            if (now - lastExitViolationAt < 2000) return;
            lastExitViolationAt = now;
        }

        cheatCount++;
        saveDraft();
        binding.examToolbar.setSubtitle("Vi phạm: " + cheatCount);
        com.google.android.material.snackbar.Snackbar.make(binding.getRoot(), "Cảnh báo: Đã ghi nhận 1 điểm gian lận (" + note + ")", com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US);
        sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        String leftAt = sdf.format(new java.util.Date(now));

        final com.example.azotamini.core.model.CheatLog log = new com.example.azotamini.core.model.CheatLog();
        log.examId = examId;
        log.roomCode = roomCode;
        log.studentId = sessionManager.getUserId();
        log.violationType = type;
        log.note = note;
        log.leftAt = leftAt;
        if (returnedAtStr != null) log.returnedAt = returnedAtStr;
        if (durationSecs != null) log.durationSeconds = durationSecs.intValue();

        if ("EXIT_APP".equals(type)) {
            lastCreatedExitLog = log;
        }

        pendingCheatLogs.add(log);

        // Asynchronously post log
        api.createCheatLog("return=representation", log).enqueue(new retrofit2.Callback<List<com.example.azotamini.core.model.CheatLog>>() {
            @Override
            public void onResponse(retrofit2.Call<List<com.example.azotamini.core.model.CheatLog>> call, retrofit2.Response<List<com.example.azotamini.core.model.CheatLog>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    pendingCheatLogs.remove(log);
                    com.example.azotamini.core.model.CheatLog created = response.body().get(0);
                    log.id = created.id;
                    if (log.returnedAt != null && log.id != null) {
                        api.updateCheatLog("eq." + log.id, log).enqueue(new Callback<Void>() {
                            @Override public void onResponse(Call<Void> c, Response<Void> r) {}
                            @Override public void onFailure(Call<Void> c, Throwable t) {}
                        });
                    }
                } else {
                    android.util.Log.w("AntiCheatDebug", "Failed to upload cheat log: " + response.code());
                }
            }
            @Override
            public void onFailure(retrofit2.Call<List<com.example.azotamini.core.model.CheatLog>> call, Throwable t) {
                android.util.Log.w("AntiCheatDebug", "Network error uploading cheat log", t);
            }
        });
    }

    private void showResult(double score, int correctCount, int total, String submissionId, String startedAt, String submittedAt) {
        binding.examLoading.setVisibility(View.GONE);
        isInternalDialogShowing = true;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Kết quả làm bài")
                .setMessage("Điểm số: " + score + "\nSố câu đúng: " + correctCount + "/" + total + "\nĐiểm gian lận: " + cheatCount)
                .setPositiveButton("Xem chi tiết", (dialog, which) -> {
                    try {
                        Class<?> clazz = Class.forName("com.example.azotamini.student.StudentSubmissionDetailActivity");
                        Intent intent = new Intent(StudentExamRoomActivity.this, clazz);
                        intent.putExtra("SUBMISSION_ID", submissionId);
                        intent.putExtra("submission_id", submissionId);
                        intent.putExtra("EXAM_ID", examId);
                        intent.putExtra("exam_id", examId);
                        intent.putExtra("SCORE", score);
                        intent.putExtra("score", score);
                        intent.putExtra("TOTAL_CORRECT", correctCount);
                        intent.putExtra("total_correct", correctCount);
                        intent.putExtra("TOTAL_QUESTIONS", total);
                        intent.putExtra("total_questions", total);
                        intent.putExtra("LEAVE_COUNT", cheatCount);
                        intent.putExtra("leave_count", cheatCount);
                        intent.putExtra("EXTRA_ROOM_NAME", roomName);
                        intent.putExtra("ROOM_NAME", roomName);
                        intent.putExtra("EXTRA_STARTED_AT", startedAt);
                        intent.putExtra("STARTED_AT", startedAt);
                        intent.putExtra("started_at", startedAt);
                        intent.putExtra("EXTRA_SUBMITTED_AT", submittedAt);
                        intent.putExtra("SUBMITTED_AT", submittedAt);
                        intent.putExtra("submitted_at", submittedAt);
                        intent.putExtra("EXTRA_ROOM_CODE", roomCode);
                        startActivity(intent);
                    } catch (ClassNotFoundException e) {
                        Toast.makeText(StudentExamRoomActivity.this, "Không thể mở màn hình chi tiết", Toast.LENGTH_SHORT).show();
                    }
                    finish();
                })
                .setNegativeButton("Về trang chủ", (dialog, which) -> finish())
                .setCancelable(false)
                .setOnDismissListener(d -> isInternalDialogShowing = false)
                .show();
    }

    private void handleSessionKicked(String deviceLabel) {
        if (isHandlingSessionKick || isSubmitted || isSubmittingOrFinished || hasFinishedKickFlow) return;
        isHandlingSessionKick = true;
        isSubmittingOrFinished = true;
        isInternalDialogShowing = true;

        if (timer != null) {
            timer.cancel();
        }
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }

        binding.examBtnSubmit.setEnabled(false);
        binding.examBtnNext.setEnabled(false);
        binding.examBtnPrev.setEnabled(false);
        binding.examBtnList.setEnabled(false);
        binding.examLoading.setVisibility(View.VISIBLE);

        String safeDevice = (deviceLabel != null && !deviceLabel.trim().isEmpty()) ? deviceLabel : "Thiết bị khác";

        // Increment cheat count and create OTHER_DEVICE_LOGIN cheat log
        cheatCount++;
        binding.examToolbar.setSubtitle("Vi phạm: " + cheatCount);

        com.example.azotamini.core.model.CheatLog kickLog = new com.example.azotamini.core.model.CheatLog();
        kickLog.examId = examId;
        kickLog.roomCode = roomCode;
        kickLog.studentId = sessionManager.getUserId();
        kickLog.violationType = "OTHER_DEVICE_LOGIN";
        kickLog.note = "Đăng nhập trên thiết bị khác (" + safeDevice + ")";
        kickLog.leftAt = DateTimeUtils.nowUtcIso();

        pendingCheatLogs.add(kickLog);

        api.createCheatLog("return=representation", kickLog).enqueue(new retrofit2.Callback<List<com.example.azotamini.core.model.CheatLog>>() {
            @Override
            public void onResponse(retrofit2.Call<List<com.example.azotamini.core.model.CheatLog>> call, retrofit2.Response<List<com.example.azotamini.core.model.CheatLog>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    pendingCheatLogs.remove(kickLog);
                    com.example.azotamini.core.model.CheatLog created = response.body().get(0);
                    kickLog.id = created.id;
                } else {
                    android.util.Log.w("SingleSessionDebug", "Failed to upload kick cheat log: " + response.code());
                }
            }

            @Override
            public void onFailure(retrofit2.Call<List<com.example.azotamini.core.model.CheatLog>> call, Throwable t) {
                android.util.Log.w("SingleSessionDebug", "Network error uploading kick cheat log", t);
            }
        });

        // Set up 12s fail-safe timeout
        kickTimeoutRunnable = () -> finishKickFlow(false, safeDevice);
        kickTimeoutHandler.postDelayed(kickTimeoutRunnable, 12000);

        // Auto submit current progress
        submitExam(true, safeDevice);
    }

    private synchronized void finishKickFlow(boolean isSuccess, String safeDevice) {
        if (hasFinishedKickFlow) return;
        hasFinishedKickFlow = true;

        if (kickTimeoutRunnable != null) {
            kickTimeoutHandler.removeCallbacks(kickTimeoutRunnable);
            kickTimeoutRunnable = null;
        }

        binding.examLoading.setVisibility(View.GONE);
        sessionManager.clearSession(); // DO NOT call DELETE user_sessions!

        String msg;
        if (isSuccess) {
            msg = "Phát hiện đăng nhập từ " + safeDevice + ". Hệ thống đã ghi nhận 1 lần vi phạm và tự động nộp bài làm hiện tại của bạn. Vui lòng đăng nhập lại.";
        } else {
            msg = "Phát hiện đăng nhập từ " + safeDevice + ". Không thể tự động nộp bài do lỗi kết nối, vui lòng liên hệ giáo viên và đăng nhập lại.";
        }

        new MaterialAlertDialogBuilder(StudentExamRoomActivity.this)
                .setTitle("Tài khoản đã đăng nhập trên thiết bị khác")
                .setMessage(msg)
                .setCancelable(false)
                .setPositiveButton("Đăng nhập lại", (dialog, which) -> {
                    try {
                        Class<?> clazz = Class.forName("com.example.azotamini.core.auth.LoginActivity");
                        Intent intent = new Intent(StudentExamRoomActivity.this, clazz);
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

    @Override
    protected void onDestroy() {
        if (questionRequest != null) questionRequest.cancel();
        progressHandler.removeCallbacks(progressRunnable);
        super.onDestroy();
        if (kickTimeoutRunnable != null) {
            kickTimeoutHandler.removeCallbacks(kickTimeoutRunnable);
            kickTimeoutRunnable = null;
        }
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
        if (timer != null) {
            timer.cancel();
        }
    }
}
