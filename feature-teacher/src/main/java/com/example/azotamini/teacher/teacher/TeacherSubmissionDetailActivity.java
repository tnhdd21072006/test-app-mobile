package com.example.azotamini.teacher.teacher;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.model.CheatLog;
import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.model.SubmissionAnswer;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.teacher.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình xem Chi tiết bài nộp của Sinh viên dành cho Giáo viên (Teacher Submission Detail Activity).
 * Cho phép giáo viên theo dõi điểm số, xem lại toàn bộ câu hỏi/đáp án sinh viên đã làm và kiểm tra danh sách nhật ký vi phạm gian lận.
 */
public class TeacherSubmissionDetailActivity extends AppCompatActivity {

    private static final String TAG = "SubmissionDetailDebug";

    private SupabaseRestApi api;
    private SessionManager sessionManager;

    private String submissionId;
    private String examId;
    private String roomCode;
    private String studentId;
    private String startedAt;
    private String submittedAt;
    private int leaveCount = 0;

    private View layoutOverview;
    private View containerAnswers, containerCheatLogs;
    private RecyclerView rvAnswers, rvCheatLogs;
    private ProgressBar pbAnswers, pbCheatLogs;
    private TextView tvEmptyAnswers, tvEmptyCheatLogs;
    private TabLayout tabLayout;

    private TextView tvStudentName, tvStudentEmail, tvExamRoomInfo;
    private TextView tvScore, tvCorrectAnswers, tvIncorrectAnswers;
    private TextView tvStartedAt, tvSubmittedAt, tvDuration;
    private TextView tvTotalViolations, tvViolationExitApp, tvViolationSplitScreen, tvViolationScreenshot, tvViolationOtherDevice;

    private AnswerAdapter answerAdapter;
    private CheatLogAdapter cheatLogAdapter;
    private Submission currentSubmission;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        setContentView(R.layout.teacher_activity_submission_detail);

        View rootLayout = findViewById(R.id.rootLayout);
        EdgeToEdgeHelper.applyInsets(this, rootLayout != null ? rootLayout : findViewById(R.id.toolbar));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        sessionManager = new SessionManager(this);
        api = RetrofitClient.getInstance(this).getRestApi();

        submissionId = getIntent().getStringExtra("SUBMISSION_ID");
        if (submissionId == null) submissionId = getIntent().getStringExtra("submission_id");

        examId = getIntent().getStringExtra("EXAM_ID");
        if (examId == null) examId = getIntent().getStringExtra("exam_id");

        roomCode = getIntent().getStringExtra("ROOM_CODE");
        if (roomCode == null) roomCode = getIntent().getStringExtra("room_code");

        studentId = getIntent().getStringExtra("STUDENT_ID");
        if (studentId == null) studentId = getIntent().getStringExtra("student_id");

        startedAt = getIntent().getStringExtra("EXTRA_STARTED_AT");
        if (startedAt == null) startedAt = getIntent().getStringExtra("started_at");

        submittedAt = getIntent().getStringExtra("submitted_at");

        Log.d(TAG, "onCreate EXTRAS: submissionId=" + submissionId + ", examId=" + examId
                + ", roomCode=" + roomCode + ", studentId=" + studentId + ", startedAt=" + startedAt);

        layoutOverview = findViewById(R.id.layoutOverview);
        containerAnswers = findViewById(R.id.containerAnswers);
        containerCheatLogs = findViewById(R.id.containerCheatLogs);

        rvAnswers = findViewById(R.id.rvAnswers);
        pbAnswers = findViewById(R.id.pbAnswers);
        tvEmptyAnswers = findViewById(R.id.tvEmptyAnswers);

        rvCheatLogs = findViewById(R.id.rvCheatLogs);
        pbCheatLogs = findViewById(R.id.pbCheatLogs);
        tvEmptyCheatLogs = findViewById(R.id.tvEmptyCheatLogs);

        tabLayout = findViewById(R.id.tabLayout);

        // Tab 0 Views
        tvStudentName = findViewById(R.id.tvStudentName);
        tvStudentEmail = findViewById(R.id.tvStudentEmail);
        tvExamRoomInfo = findViewById(R.id.tvExamRoomInfo);

        tvScore = findViewById(R.id.tvScore);
        tvCorrectAnswers = findViewById(R.id.tvCorrectAnswers);
        tvIncorrectAnswers = findViewById(R.id.tvIncorrectAnswers);

        tvStartedAt = findViewById(R.id.tvStartedAt);
        tvSubmittedAt = findViewById(R.id.tvSubmittedAt);
        tvDuration = findViewById(R.id.tvDuration);

        tvTotalViolations = findViewById(R.id.tvTotalViolations);
        tvViolationExitApp = findViewById(R.id.tvViolationExitApp);
        tvViolationSplitScreen = findViewById(R.id.tvViolationSplitScreen);
        tvViolationScreenshot = findViewById(R.id.tvViolationScreenshot);
        tvViolationOtherDevice = findViewById(R.id.tvViolationOtherDevice);

        rvAnswers.setLayoutManager(new LinearLayoutManager(this));
        answerAdapter = new AnswerAdapter();
        rvAnswers.setAdapter(answerAdapter);

        rvCheatLogs.setLayoutManager(new LinearLayoutManager(this));
        cheatLogAdapter = new CheatLogAdapter();
        rvCheatLogs.setAdapter(cheatLogAdapter);

        setupTabs();
        loadData();
    }

    private void setupTabs() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                layoutOverview.setVisibility(View.GONE);
                containerAnswers.setVisibility(View.GONE);
                containerCheatLogs.setVisibility(View.GONE);

                Log.d(TAG, "Tab selected: position=" + tab.getPosition());
                if (tab.getPosition() == 0) {
                    layoutOverview.setVisibility(View.VISIBLE);
                } else if (tab.getPosition() == 1) {
                    containerAnswers.setVisibility(View.VISIBLE);
                } else if (tab.getPosition() == 2) {
                    containerCheatLogs.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}
            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void updateTimeUI(String startIso, String endIso) {
        tvStartedAt.setText("Bắt đầu lúc: " + DateTimeUtils.formatVietnamDateTime(startIso, "HH:mm:ss - dd/MM/yyyy"));
        tvSubmittedAt.setText("Kết thúc lúc: " + DateTimeUtils.formatVietnamDateTime(endIso, "HH:mm:ss - dd/MM/yyyy"));
        tvDuration.setText("Thời gian làm bài: " + DateTimeUtils.formatDurationBetween(startIso, endIso));
    }

    private void loadData() {
        String studentName = getIntent().getStringExtra("student_name");
        if (studentName == null) studentName = getIntent().getStringExtra("STUDENT_NAME");
        tvStudentName.setText("Sinh viên: " + (studentName != null ? studentName : "Học sinh"));

        String studentEmail = getIntent().getStringExtra("student_email");
        if (studentEmail != null && !studentEmail.trim().isEmpty()) {
            tvStudentEmail.setText("Email: " + studentEmail);
            tvStudentEmail.setVisibility(View.VISIBLE);
        } else {
            tvStudentEmail.setVisibility(View.GONE);
        }

        String roomName = getIntent().getStringExtra("EXTRA_ROOM_NAME");
        if (roomName == null || roomName.trim().isEmpty()) roomName = getIntent().getStringExtra("exam_title");
        tvExamRoomInfo.setText("Phòng: " + (roomName != null ? roomName : "") + (roomCode != null ? " (" + roomCode + ")" : ""));

        double s = getIntent().getDoubleExtra("score", 0);
        tvScore.setText(s + "đ");

        int tc = getIntent().getIntExtra("total_correct", 0);
        int tq = getIntent().getIntExtra("total_questions", 0);
        tvCorrectAnswers.setText(tc + "/" + tq);
        tvIncorrectAnswers.setText(String.valueOf(Math.max(0, tq - tc)));

        leaveCount = getIntent().getIntExtra("leave_count", 0);

        updateTimeUI(startedAt, submittedAt);

        if (submissionId != null && !submissionId.isEmpty()) {
            api.getSubmissionDetails("eq." + submissionId).enqueue(new Callback<List<Submission>>() {
                @Override
                public void onResponse(Call<List<Submission>> call, Response<List<Submission>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        Submission sub = response.body().get(0);
                        currentSubmission = sub;
                        if (sub.profile != null && sub.profile.fullName != null) {
                            tvStudentName.setText("Sinh viên: " + sub.profile.fullName);
                            if (sub.profile.email != null && !sub.profile.email.isEmpty()) {
                                tvStudentEmail.setText("Email: " + sub.profile.email);
                                tvStudentEmail.setVisibility(View.VISIBLE);
                            }
                        }

                        String snapTitle = sub.getExamTitleSnapshot();
                        String snapRoomName = sub.getRoomNameSnapshot();
                        String snapRoomCode = sub.getRoomCodeSnapshot();

                        String displayRoomName = (snapRoomName != null && !snapRoomName.trim().isEmpty()) ? snapRoomName :
                                ((sub.roomName != null && !sub.roomName.trim().isEmpty()) ? sub.roomName :
                                ((snapTitle != null && !snapTitle.trim().isEmpty()) ? snapTitle :
                                ((sub.exam != null) ? sub.exam.title : "")));

                        String displayCode = (snapRoomCode != null && !snapRoomCode.trim().isEmpty()) ? snapRoomCode :
                                ((sub.roomCode != null && !sub.roomCode.trim().isEmpty()) ? sub.roomCode : roomCode);

                        if (displayRoomName != null && !displayRoomName.isEmpty()) {
                            tvExamRoomInfo.setText("Phòng: " + displayRoomName + (displayCode != null && !displayCode.isEmpty() ? " (" + displayCode + ")" : ""));
                        }

                        if (sub.score != null) tvScore.setText(sub.score + "đ");
                        int correct = sub.totalCorrect != null ? sub.totalCorrect : 0;
                        int total = sub.totalQuestions != null ? sub.totalQuestions : 0;
                        tvCorrectAnswers.setText(correct + "/" + total);
                        tvIncorrectAnswers.setText(String.valueOf(Math.max(0, total - correct)));

                        if (sub.leaveCount != null) leaveCount = sub.leaveCount;

                        if (sub.startedAt != null) startedAt = sub.startedAt;
                        if (sub.submittedAt != null) submittedAt = sub.submittedAt;
                        updateTimeUI(startedAt, submittedAt);

                        if (examId == null) examId = sub.examId;
                        if (roomCode == null) roomCode = sub.roomCode;
                        if (studentId == null) studentId = sub.studentId;

                        if (sub.getReviewSnapshot() != null && sub.getReviewSnapshot().size() > 0) {
                            List<SubmissionAnswer> answersFromReviewSnap = parseReviewSnapshot(sub.getReviewSnapshot());
                            showAnswers(answersFromReviewSnap);
                        } else {
                            loadAnswersFallback();
                        }
                    } else {
                        loadAnswersFallback();
                    }
                }

                @Override
                public void onFailure(Call<List<Submission>> call, Throwable t) {
                    Log.e(TAG, "getSubmissionDetails failure", t);
                    loadAnswersFallback();
                }
            });
        } else {
            loadAnswersFallback();
        }

        // --- Load Cheat Logs ---
        List<CheatLog> cheatLogsFromSnapshot = null;
        String cheatLogsJson = getIntent().getStringExtra("EXTRA_CHEAT_LOGS_JSON");
        if (cheatLogsJson != null && !cheatLogsJson.trim().isEmpty() && !"[]".equals(cheatLogsJson.trim()) && !"null".equals(cheatLogsJson.trim())) {
            try {
                java.lang.reflect.Type listType = new com.google.gson.reflect.TypeToken<List<CheatLog>>(){}.getType();
                List<CheatLog> parsed = new com.google.gson.Gson().fromJson(cheatLogsJson, listType);
                if (parsed != null && !parsed.isEmpty()) {
                    cheatLogsFromSnapshot = parsed;
                }
            } catch (Exception e) {
                Log.w(TAG, "Error parsing EXTRA_CHEAT_LOGS_JSON", e);
            }
        }

        if (cheatLogsFromSnapshot != null) {
            Log.d(TAG, "Using cheat logs from snapshot JSON, size=" + cheatLogsFromSnapshot.size());
            showCheatLogs(cheatLogsFromSnapshot);
        } else {
            Log.w(TAG, "Snapshot cheat logs JSON is empty/null/invalid. Fallback to live API.");
            loadCheatLogsFromApi();
        }
    }

    private List<SubmissionAnswer> parseReviewSnapshot(com.google.gson.JsonArray reviewArray) {
        List<SubmissionAnswer> answers = new ArrayList<>();
        if (reviewArray == null) return answers;

        for (int i = 0; i < reviewArray.size(); i++) {
            if (!reviewArray.get(i).isJsonObject()) continue;
            com.google.gson.JsonObject qObj = reviewArray.get(i).getAsJsonObject();

            Question q = new Question();
            q.id = qObj.has("question_id") && !qObj.get("question_id").isJsonNull() ? qObj.get("question_id").getAsString() : "";
            q.content = qObj.has("content") && !qObj.get("content").isJsonNull() ? qObj.get("content").getAsString() : "";

            String selectedOptId = qObj.has("selected_option_id") && !qObj.get("selected_option_id").isJsonNull() ? qObj.get("selected_option_id").getAsString() : null;
            boolean isCorrect = qObj.has("is_correct") && !qObj.get("is_correct").isJsonNull() && qObj.get("is_correct").getAsBoolean();

            List<Option> optList = new ArrayList<>();
            if (qObj.has("options") && qObj.get("options").isJsonArray()) {
                com.google.gson.JsonArray optsArr = qObj.getAsJsonArray("options");
                for (int j = 0; j < optsArr.size(); j++) {
                    if (!optsArr.get(j).isJsonObject()) continue;
                    com.google.gson.JsonObject oObj = optsArr.get(j).getAsJsonObject();
                    Option opt = new Option();
                    opt.id = oObj.has("id") && !oObj.get("id").isJsonNull() ? oObj.get("id").getAsString() : "";
                    opt.content = oObj.has("content") && !oObj.get("content").isJsonNull() ? oObj.get("content").getAsString() : "";
                    opt.isCorrect = oObj.has("is_correct") && !oObj.get("is_correct").isJsonNull() && oObj.get("is_correct").getAsBoolean();
                    optList.add(opt);
                }
            }
            q.options = optList;

            SubmissionAnswer ans = new SubmissionAnswer();
            ans.questionId = q.id;
            ans.selectedOptionId = selectedOptId;
            ans.isCorrect = isCorrect;
            ans.question = q;

            answers.add(ans);
        }

        return answers;
    }

    private void loadAnswersFallback() {
        List<SubmissionAnswer> answersFromSnapshot = null;
        String answersJson = getIntent().getStringExtra("EXTRA_ANSWERS_JSON");
        if (answersJson != null && !answersJson.trim().isEmpty() && !"[]".equals(answersJson.trim()) && !"null".equals(answersJson.trim())) {
            try {
                java.lang.reflect.Type listType = new com.google.gson.reflect.TypeToken<List<SubmissionAnswer>>(){}.getType();
                List<SubmissionAnswer> parsed = new com.google.gson.Gson().fromJson(answersJson, listType);
                if (parsed != null && !parsed.isEmpty()) {
                    answersFromSnapshot = parsed;
                }
            } catch (Exception e) {
                Log.w(TAG, "Error parsing EXTRA_ANSWERS_JSON", e);
            }
        }

        if (answersFromSnapshot != null) {
            Log.d(TAG, "Using answers from snapshot JSON, size=" + answersFromSnapshot.size());
            showAnswers(answersFromSnapshot);
        } else {
            Log.w(TAG, "Snapshot answers JSON is empty/null/invalid. Fallback to live API getSubmissionAnswers.");
            loadAnswersFromApi();
        }
    }

    private void showAnswers(List<SubmissionAnswer> answers) {
        pbAnswers.setVisibility(View.GONE);
        if (answers == null || answers.isEmpty()) {
            rvAnswers.setVisibility(View.GONE);
            tvEmptyAnswers.setVisibility(View.VISIBLE);
        } else {
            tvEmptyAnswers.setVisibility(View.GONE);
            rvAnswers.setVisibility(View.VISIBLE);
            answerAdapter.setAnswers(answers);
        }
    }

    private void loadAnswersFromApi() {
        if (submissionId == null || submissionId.isEmpty()) {
            Log.w(TAG, "loadAnswersFromApi: submissionId is null or empty");
            showAnswers(new ArrayList<>());
            return;
        }

        pbAnswers.setVisibility(View.VISIBLE);
        rvAnswers.setVisibility(View.GONE);
        tvEmptyAnswers.setVisibility(View.GONE);

        api.getSubmissionAnswers("eq." + submissionId).enqueue(new Callback<List<SubmissionAnswer>>() {
            @Override
            public void onResponse(Call<List<SubmissionAnswer>> call, Response<List<SubmissionAnswer>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<SubmissionAnswer> answers = response.body();
                    Log.d(TAG, "getSubmissionAnswers API success, count=" + answers.size());

                    boolean needsQuestions = false;
                    for (SubmissionAnswer ans : answers) {
                        if (ans.question == null) {
                            needsQuestions = true;
                            break;
                        }
                    }

                    if (needsQuestions && examId != null && !examId.isEmpty()) {
                        Log.d(TAG, "Question embedding was null, fetching questions separately by examId=" + examId);
                        api.getQuestionsWithOptions("eq." + examId).enqueue(new Callback<List<Question>>() {
                            @Override
                            public void onResponse(Call<List<Question>> cQ, Response<List<Question>> rQ) {
                                if (rQ.isSuccessful() && rQ.body() != null) {
                                    Map<String, Question> qMap = new HashMap<>();
                                    for (Question q : rQ.body()) {
                                        if (q.id != null) qMap.put(q.id, q);
                                    }
                                    for (SubmissionAnswer ans : answers) {
                                        if (ans.question == null && ans.questionId != null) {
                                            ans.question = qMap.get(ans.questionId);
                                        }
                                    }
                                }
                                showAnswers(answers);
                            }

                            @Override
                            public void onFailure(Call<List<Question>> cQ, Throwable t) {
                                showAnswers(answers);
                            }
                        });
                    } else {
                        showAnswers(answers);
                    }
                } else {
                    pbAnswers.setVisibility(View.GONE);
                    Log.w(TAG, "getSubmissionAnswers HTTP error: code=" + response.code());
                    handleApiError("submission_answers", response);
                }
            }

            @Override
            public void onFailure(Call<List<SubmissionAnswer>> call, Throwable t) {
                pbAnswers.setVisibility(View.GONE);
                Log.e(TAG, "getSubmissionAnswers failure", t);
                showNetworkError("submission_answers");
            }
        });
    }

    private void updateViolationCard(List<CheatLog> logs) {
        int logCount = logs != null ? logs.size() : 0;
        int total = Math.max(leaveCount, logCount);

        int exitAppCount = 0;
        int splitScreenCount = 0;
        int screenshotCount = 0;
        int otherDeviceCount = 0;

        if (logs != null) {
            for (CheatLog log : logs) {
                String type = log.violationType != null ? log.violationType.toUpperCase() : "";
                if (type.contains("OTHER_DEVICE") || type.contains("DANG_NHAP") || type.contains("THIET_BI")) {
                    otherDeviceCount++;
                } else if (type.contains("SPLIT") || type.contains("CHIA")) {
                    splitScreenCount++;
                } else if (type.contains("SCREENSHOT") || type.contains("CHUP")) {
                    screenshotCount++;
                } else {
                    exitAppCount++;
                }
            }
        }

        if (logs == null || logs.isEmpty()) {
            exitAppCount = total;
        }

        tvTotalViolations.setText("Tổng số lần vi phạm: " + total + " lần");
        tvViolationExitApp.setText("• Thoát app / mất focus: " + exitAppCount + " lần");
        tvViolationSplitScreen.setText("• Chia màn hình: " + splitScreenCount + " lần");
        tvViolationScreenshot.setText("• Chụp màn hình: " + screenshotCount + " lần");
        if (tvViolationOtherDevice != null) tvViolationOtherDevice.setText("• Đăng nhập thiết bị khác: " + otherDeviceCount + " lần");
    }

    private void showCheatLogs(List<CheatLog> logs) {
        if (pbCheatLogs != null) pbCheatLogs.setVisibility(View.GONE);
        updateViolationCard(logs);

        if (logs != null && !logs.isEmpty()) {
            if (tvEmptyCheatLogs != null) tvEmptyCheatLogs.setVisibility(View.GONE);
            if (rvCheatLogs != null) {
                rvCheatLogs.setVisibility(View.VISIBLE);
                cheatLogAdapter.setLogs(logs);
            }
        } else {
            if (rvCheatLogs != null) rvCheatLogs.setVisibility(View.GONE);
            if (tvEmptyCheatLogs != null) {
                tvEmptyCheatLogs.setVisibility(View.VISIBLE);
                if (leaveCount > 0) {
                    tvEmptyCheatLogs.setText("Ghi nhận " + leaveCount + " lần vi phạm rời ứng dụng\n(Không tải được chi tiết từng mốc thời gian)");
                } else {
                    tvEmptyCheatLogs.setText("Không ghi nhận hành vi gian lận");
                }
            }
        }
    }

    private void loadCheatLogsFromApi() {
        if (pbCheatLogs != null) pbCheatLogs.setVisibility(View.VISIBLE);
        if (rvCheatLogs != null) rvCheatLogs.setVisibility(View.GONE);
        if (tvEmptyCheatLogs != null) tvEmptyCheatLogs.setVisibility(View.GONE);

        if (submissionId == null || submissionId.isEmpty()) {
            showCheatLogs(new ArrayList<>());
            return;
        }

        api.getCheatLogs("eq." + submissionId).enqueue(new Callback<List<CheatLog>>() {
            @Override
            public void onResponse(Call<List<CheatLog>> call, Response<List<CheatLog>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    showCheatLogs(response.body());
                } else {
                    showCheatLogs(new ArrayList<>());
                }
            }

            @Override
            public void onFailure(Call<List<CheatLog>> call, Throwable t) {
                showCheatLogs(new ArrayList<>());
            }
        });
    }

    private void handleApiError(String apiName, Response<?> response) {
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
            try {
                if (response.errorBody() != null) {
                    error = response.errorBody().string();
                }
            } catch (Exception ignored) {}
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Lỗi tải " + apiName)
                    .setMessage("Mã lỗi: " + response.code() + "\n" + error)
                    .setPositiveButton("Đóng", null)
                    .show();
        }
    }

    private void showNetworkError(String apiName) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Lỗi mạng")
                .setMessage("Không thể kết nối máy chủ để tải " + apiName + ".")
                .setPositiveButton("Đóng", null)
                .show();
    }

    class AnswerAdapter extends RecyclerView.Adapter<AnswerAdapter.VH> {
        private List<SubmissionAnswer> list = new ArrayList<>();

        void setAnswers(List<SubmissionAnswer> answers) {
            this.list = answers != null ? answers : new ArrayList<>();
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.teacher_item_answer_detail, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SubmissionAnswer ans = list.get(position);
            holder.tvQuestionNumber.setText("Câu " + (position + 1) + ":");

            if (ans.question != null) {
                holder.tvContent.setText(ans.question.content);
                holder.layoutOptions.removeAllViews();
                if (ans.question.options != null) {
                    for (Option opt : ans.question.options) {
                        TextView tvOpt = new TextView(holder.itemView.getContext());
                        tvOpt.setText(opt.content);
                        tvOpt.setPadding(0, 4, 0, 4);
                        if (opt.id != null && opt.id.equals(ans.selectedOptionId)) {
                            tvOpt.setTypeface(null, android.graphics.Typeface.BOLD);
                            if (Boolean.TRUE.equals(ans.isCorrect)) {
                                tvOpt.setTextColor(0xFF4CAF50); // Green
                            } else {
                                tvOpt.setTextColor(0xFFF44336); // Red
                            }
                        } else if (Boolean.TRUE.equals(opt.isCorrect)) {
                            tvOpt.setTextColor(0xFF4CAF50); // Green
                        }
                        holder.layoutOptions.addView(tvOpt);
                    }
                }
            } else {
                holder.tvContent.setText("Không có nội dung câu hỏi (ID: " + (ans.questionId != null ? ans.questionId : "rỗng") + ")");
                holder.layoutOptions.removeAllViews();
            }

            if (Boolean.TRUE.equals(ans.isFlagged)) {
                holder.ivFlag.setImageResource(android.R.drawable.ic_menu_help);
                holder.ivFlag.setVisibility(View.VISIBLE);
            } else {
                holder.ivFlag.setVisibility(View.GONE);
            }
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvQuestionNumber, tvContent;
            ImageView ivFlag;
            LinearLayout layoutOptions;

            public VH(@NonNull View itemView) {
                super(itemView);
                tvQuestionNumber = itemView.findViewById(R.id.tvQuestionNumber);
                tvContent = itemView.findViewById(R.id.tvQuestionContent);
                ivFlag = itemView.findViewById(R.id.ivCorrectFlag);
                layoutOptions = itemView.findViewById(R.id.layoutOptions);
            }
        }
    }

    class CheatLogAdapter extends RecyclerView.Adapter<CheatLogAdapter.VH> {
        private List<CheatLog> list = new ArrayList<>();

        void setLogs(List<CheatLog> logs) {
            this.list = logs != null ? logs : new ArrayList<>();
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.teacher_item_cheat_log, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            CheatLog log = list.get(position);
            String type = log.violationType != null ? log.violationType.toUpperCase() : "";

            if (type.contains("OTHER_DEVICE") || type.contains("DANG_NHAP")) {
                holder.tvType.setText("Đăng nhập thiết bị khác");
                holder.tvType.setTextColor(android.graphics.Color.parseColor("#7C3AED"));
                holder.tvDuration.setVisibility(View.GONE);
            } else if (type.contains("SPLIT")) {
                holder.tvType.setText("Chia đôi màn hình");
                holder.tvType.setTextColor(android.graphics.Color.parseColor("#E65100"));
                holder.tvDuration.setVisibility(View.VISIBLE);
                holder.tvDuration.setText(log.durationSeconds != null ? log.durationSeconds + " giây" : "");
            } else if (type.contains("SCREENSHOT")) {
                holder.tvType.setText("Chụp màn hình");
                holder.tvType.setTextColor(android.graphics.Color.parseColor("#C62828"));
                holder.tvDuration.setVisibility(View.VISIBLE);
                holder.tvDuration.setText(log.durationSeconds != null ? log.durationSeconds + " giây" : "");
            } else {
                holder.tvType.setText(log.violationType != null ? log.violationType : "Thoát ứng dụng");
                holder.tvType.setTextColor(android.graphics.Color.parseColor("#C62828"));
                holder.tvDuration.setVisibility(View.VISIBLE);
                holder.tvDuration.setText(log.durationSeconds != null ? log.durationSeconds + " giây" : "");
            }

            holder.tvNote.setText(log.note != null ? log.note : "");
            holder.tvTime.setText(DateTimeUtils.formatVietnamDateTime(log.createdAt != null ? log.createdAt : log.leftAt, "HH:mm:ss - dd/MM/yyyy"));
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvType, tvNote, tvDuration, tvTime;

            public VH(@NonNull View itemView) {
                super(itemView);
                tvType = itemView.findViewById(R.id.tvType);
                tvNote = itemView.findViewById(R.id.tvNote);
                tvDuration = itemView.findViewById(R.id.tvDuration);
                tvTime = itemView.findViewById(R.id.tvTime);
            }
        }
    }
}
