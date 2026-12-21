package com.example.azotamini.examroom;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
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
import com.example.azotamini.core.model.SubmissionAnswer;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.examroom.databinding.ExamActivityRoomBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class StudentExamRoomActivity extends AppCompatActivity {
    private ExamActivityRoomBinding binding;
    private SessionManager sessionManager;
    private SupabaseRestApi api;

    private String examId;
    private String examTitle;
    private int durationMinutes;
    private boolean shuffleQuestions;
    private boolean shuffleOptions;
    private boolean allowViewAnswers = true;

    private List<Question> questionList = new ArrayList<>();
    private int currentQuestionIndex = 0;

    private Map<String, String> selectedOptions = new HashMap<>(); // questionId -> optionId
    private Set<String> uncertainIds = new HashSet<>(); // questionIds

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
        allowViewAnswers = getIntent().getBooleanExtra("ALLOW_VIEW_ANSWERS", getIntent().getBooleanExtra("EXTRA_ALLOW_VIEW_ANSWERS", true));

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

        if (savedInstanceState != null) {
            examStartedAtUtc = savedInstanceState.getString("KEY_EXAM_STARTED_AT");
        }
        if (examStartedAtUtc == null || examStartedAtUtc.isEmpty()) {
            examStartedAtUtc = DateTimeUtils.nowUtcIso();
        }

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
        binding.examCbUncertain.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (questionList.isEmpty()) return;
            String qId = questionList.get(currentQuestionIndex).id;
            if (isChecked) {
                uncertainIds.add(qId);
            } else {
                uncertainIds.remove(qId);
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isSubmitted) {
                    finish();
                    return;
                }
                isInternalDialogShowing = true;
                new MaterialAlertDialogBuilder(StudentExamRoomActivity.this)
                        .setTitle("Cảnh báo")
                        .setMessage("Bạn đang trong phòng thi. Nếu thoát bây giờ bài làm sẽ không được lưu. Bạn có chắc muốn thoát?")
                        .setPositiveButton("Thoát", (dialog, which) -> finish())
                        .setNegativeButton("Hủy", null)
                        .setOnDismissListener(d -> isInternalDialogShowing = false)
                        .show();
            }
        });

        loadQuestions();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("KEY_EXAM_STARTED_AT", examStartedAtUtc);
    }

    private void loadQuestions() {
        binding.examLoading.setVisibility(View.VISIBLE);
        api.getQuestionsWithOptions("eq." + examId).enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                binding.examLoading.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    questionList.clear();
                    questionList.addAll(response.body());
                    
                    if (shuffleQuestions) {
                        Collections.shuffle(questionList);
                    }
                    if (shuffleOptions) {
                        for (Question q : questionList) {
                            if (q.options != null) {
                                Collections.shuffle(q.options);
                            }
                        }
                    }
                    
                    startTimer();
                    updateQuestionUI();
                } else {
                    Toast.makeText(StudentExamRoomActivity.this, "Không có câu hỏi nào", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Question>> call, Throwable t) {
                binding.examLoading.setVisibility(View.GONE);
                Toast.makeText(StudentExamRoomActivity.this, "Lỗi mạng khi tải đề", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void startTimer() {
        long totalMillis = durationMinutes * 60 * 1000L;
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

        binding.examTvProgress.setText(String.format(java.util.Locale.US, "Đã làm: %d/%d", selectedOptions.size(), questionList.size()));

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
        });

        binding.examTvQContent.setText(q.content);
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
        dialog.show();
    }

    private void checkBeforeSubmit() {
        if (isSubmittingOrFinished) return;
        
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
        if (!isAutoSubmitByKick && (isSubmitted || isSubmittingOrFinished)) return;
        isSubmitted = true;
        isSubmittingOrFinished = true;
        if (timer != null) timer.cancel();

        binding.examBtnSubmit.setEnabled(false);
        binding.examLoading.setVisibility(View.VISIBLE);

        int correctCount = 0;
        List<SubmissionAnswer> answers = new ArrayList<>();

        for (Question q : questionList) {
            String selectedId = selectedOptions.get(q.id);
            boolean isCorrect = false;
            if (selectedId != null && q.options != null) {
                for (Option opt : q.options) {
                    if (opt.id.equals(selectedId) && Boolean.TRUE.equals(opt.isCorrect)) {
                        isCorrect = true;
                        correctCount++;
                        break;
                    }
                }
            }

            SubmissionAnswer ans = new SubmissionAnswer();
            ans.questionId = q.id;
            ans.selectedOptionId = selectedId;
            ans.isFlagged = uncertainIds.contains(q.id);
            ans.isCorrect = isCorrect;
            answers.add(ans);
        }

        int total = questionList.size();
        double score = total > 0 ? (correctCount * 10.0) / total : 0;
        score = Math.round(score * 10.0) / 10.0;

        String actualRoomName = (roomName != null && !roomName.trim().isEmpty()) ? roomName : (examTitle != null ? examTitle : "");

        Submission sub = new Submission();
        sub.examId = examId;
        sub.studentId = sessionManager.getUserId();
        sub.leaveCount = cheatCount;
        sub.roomCode = roomCode;
        sub.roomName = actualRoomName;
        sub.status = "SUBMITTED";

        sub.examTitleSnapshot = examTitle;
        sub.roomNameSnapshot = actualRoomName;
        sub.roomCodeSnapshot = roomCode;
        sub.allowReviewSnapshot = allowViewAnswers;
        sub.reviewSnapshot = com.example.azotamini.core.utils.SubmissionSnapshotHelper.buildReviewSnapshot(questionList, selectedOptions);

        if (examStartedAtUtc == null || examStartedAtUtc.isEmpty()) {
            examStartedAtUtc = DateTimeUtils.nowUtcIso();
        }
        sub.startedAt = examStartedAtUtc;

        String submittedAtUtc = DateTimeUtils.nowUtcIso();
        if (submittedAtUtc.compareTo(examStartedAtUtc) < 0) {
            submittedAtUtc = examStartedAtUtc;
        }
        sub.submittedAt = submittedAtUtc;

        sub.score = score;
        sub.totalCorrect = correctCount;
        sub.totalQuestions = total;

        final int fCorrect = correctCount;
        final double fScore = score;
        final String finalStartedAt = sub.startedAt;
        final String finalSubmittedAt = sub.submittedAt;

        api.createSubmission("return=representation", sub).enqueue(new Callback<List<Submission>>() {
            @Override
            public void onResponse(Call<List<Submission>> call, Response<List<Submission>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    Submission createdSub = response.body().get(0);
                    String submissionId = createdSub != null ? createdSub.id : null;
                    String startedAtRes = (createdSub != null && createdSub.startedAt != null) ? createdSub.startedAt : finalStartedAt;
                    String submittedAtRes = (createdSub != null && createdSub.submittedAt != null) ? createdSub.submittedAt : finalSubmittedAt;

                    for (SubmissionAnswer ans : answers) {
                        ans.submissionId = submissionId;
                    }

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

                    api.upsertSubmissionAnswers("return=representation", "submission_id,question_id", answers)
                        .enqueue(new Callback<List<SubmissionAnswer>>() {
                            @Override
                            public void onResponse(Call<List<SubmissionAnswer>> call, Response<List<SubmissionAnswer>> response) {
                                api.updateRoomParticipantStatus("eq." + examId, "eq." + roomCode, "eq." + sessionManager.getUserId(), new java.util.HashMap<String, Object>() {{ put("status", "SUBMITTED"); }}).enqueue(new Callback<Void>() {
                                    @Override public void onResponse(Call<Void> c, Response<Void> r) {}
                                    @Override public void onFailure(Call<Void> c, Throwable t) {}
                                });
                                if (isAutoSubmitByKick) {
                                    finishKickFlow(true, kickDeviceLabel);
                                } else {
                                    showResult(fScore, fCorrect, total, submissionId, startedAtRes, submittedAtRes);
                                }
                            }

                            @Override
                            public void onFailure(Call<List<SubmissionAnswer>> call, Throwable t) {
                                api.updateRoomParticipantStatus("eq." + examId, "eq." + roomCode, "eq." + sessionManager.getUserId(), new java.util.HashMap<String, Object>() {{ put("status", "SUBMITTED"); }}).enqueue(new Callback<Void>() {
                                    @Override public void onResponse(Call<Void> c, Response<Void> r) {}
                                    @Override public void onFailure(Call<Void> c, Throwable t) {}
                                });
                                if (isAutoSubmitByKick) {
                                    finishKickFlow(true, kickDeviceLabel);
                                } else {
                                    showResult(fScore, fCorrect, total, submissionId, startedAtRes, submittedAtRes);
                                }
                            }
                        });
                } else {
                    if (isAutoSubmitByKick) {
                        finishKickFlow(false, kickDeviceLabel);
                    } else {
                        binding.examLoading.setVisibility(View.GONE);
                        Toast.makeText(StudentExamRoomActivity.this, "Lỗi khi nộp bài", Toast.LENGTH_SHORT).show();
                        binding.examBtnSubmit.setEnabled(true);
                        isSubmitted = false;
                    }
                }
            }

            @Override
            public void onFailure(Call<List<Submission>> call, Throwable t) {
                if (isAutoSubmitByKick) {
                    finishKickFlow(false, kickDeviceLabel);
                } else {
                    binding.examLoading.setVisibility(View.GONE);
                    Toast.makeText(StudentExamRoomActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
                    binding.examBtnSubmit.setEnabled(true);
                    isSubmitted = false;
                }
            }
        });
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
        super.onPause();
        if (sessionGuard != null) {
            sessionGuard.stop();
            sessionGuard = null;
        }
    }

    private void handleViolation(String type, String note, Long durationSecs, String returnedAtStr) {
        if (isSubmittingOrFinished) return;

        long now = System.currentTimeMillis();
        if ("SCREENSHOT".equals(type)) {
            if (now - lastScreenshotAt < 1500) return;
            lastScreenshotAt = now;
        } else if ("EXIT_APP".equals(type)) {
            if (now - lastExitViolationAt < 2000) return;
            lastExitViolationAt = now;
        }

        cheatCount++;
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
        if (isHandlingSessionKick || isSubmitted || hasFinishedKickFlow) return;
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
