package com.example.azotamini.student;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.model.CheatLog;
import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.model.SubmissionAnswer;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình xem Chi tiết bài nộp của Sinh viên (Student Submission Detail Activity).
 * Hiển thị 3 tab chính:
 * 1. Tổng quan: Điểm số, số câu đúng/sai, thời gian làm bài, tổng số vi phạm.
 * 2. Chi tiết câu hỏi: Xem lại các câu hỏi và đáp án đã chọn (nếu bài thi cho phép xem đáp án).
 * 3. Gian lận: Lịch sử ghi nhận các lượt rời ứng dụng/chuyển tab trong lúc thi.
 */
public class StudentSubmissionDetailActivity extends AppCompatActivity {

    private static final String TAG = "StudentSubDetail";

    private SupabaseRestApi api;
    private String submissionId;
    private String startedAt;
    private String submittedAt;
    private int leaveCount = 0;

    private View layoutOverview;
    private View containerAnswers, containerCheatLogs;
    private RecyclerView rvAnswers, rvCheatLogs;
    private android.widget.ProgressBar pbAnswers, pbCheatLogs;
    private TextView tvEmptyAnswers, tvEmptyCheatLogs;
    private TabLayout tabLayout;

    private TextView tvExamTitle, tvRoomCode;
    private TextView tvScore, tvCorrectAnswers, tvIncorrectAnswers;
    private TextView tvStartedAt, tvSubmittedAt, tvDuration;
    private TextView tvTotalViolations, tvViolationExitApp, tvViolationSplitScreen, tvViolationScreenshot, tvViolationOtherDevice;

    private AnswerAdapter answerAdapter;
    private CheatLogAdapter cheatLogAdapter;
    
    private boolean allowViewAnswers = false;
    private Submission currentSubmission;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        setContentView(R.layout.student_activity_submission_detail);

        View rootLayout = findViewById(R.id.rootLayout);
        EdgeToEdgeHelper.applyInsets(this, rootLayout != null ? rootLayout : findViewById(R.id.toolbar));

        submissionId = getIntent().getStringExtra("SUBMISSION_ID");
        if (submissionId == null) submissionId = getIntent().getStringExtra("submission_id");

        startedAt = getIntent().getStringExtra("EXTRA_STARTED_AT");
        if (startedAt == null) startedAt = getIntent().getStringExtra("STARTED_AT");
        if (startedAt == null) startedAt = getIntent().getStringExtra("started_at");

        submittedAt = getIntent().getStringExtra("EXTRA_SUBMITTED_AT");
        if (submittedAt == null) submittedAt = getIntent().getStringExtra("SUBMITTED_AT");
        if (submittedAt == null) submittedAt = getIntent().getStringExtra("submitted_at");

        leaveCount = getIntent().getIntExtra("LEAVE_COUNT", getIntent().getIntExtra("leave_count", 0));

        api = RetrofitClient.getInstance(this).getRestApi();

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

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

        tvExamTitle = findViewById(R.id.tvExamTitle);
        tvRoomCode = findViewById(R.id.tvRoomCode);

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
                if (layoutOverview != null) layoutOverview.setVisibility(View.GONE);
                if (containerAnswers != null) containerAnswers.setVisibility(View.GONE);
                else if (rvAnswers != null) rvAnswers.setVisibility(View.GONE);

                if (containerCheatLogs != null) containerCheatLogs.setVisibility(View.GONE);
                else if (rvCheatLogs != null) rvCheatLogs.setVisibility(View.GONE);

                if (tab.getPosition() == 0) {
                    if (layoutOverview != null) layoutOverview.setVisibility(View.VISIBLE);
                } else if (tab.getPosition() == 1) {
                    if (containerAnswers != null) containerAnswers.setVisibility(View.VISIBLE);
                    else if (rvAnswers != null) rvAnswers.setVisibility(View.VISIBLE);
                } else if (tab.getPosition() == 2) {
                    if (containerCheatLogs != null) containerCheatLogs.setVisibility(View.VISIBLE);
                    else if (rvCheatLogs != null) rvCheatLogs.setVisibility(View.VISIBLE);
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
        tvSubmittedAt.setText("Nộp lúc: " + DateTimeUtils.formatVietnamDateTime(endIso, "HH:mm:ss - dd/MM/yyyy"));
        tvDuration.setText("Thời gian làm bài: " + DateTimeUtils.formatDurationBetween(startIso, endIso));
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

        if (tvTotalViolations != null) tvTotalViolations.setText("Tổng số lần vi phạm: " + total + " lần");
        if (tvViolationExitApp != null) tvViolationExitApp.setText("• Thoát app / mất focus: " + exitAppCount + " lần");
        if (tvViolationSplitScreen != null) tvViolationSplitScreen.setText("• Chia màn hình: " + splitScreenCount + " lần");
        if (tvViolationScreenshot != null) tvViolationScreenshot.setText("• Chụp màn hình: " + screenshotCount + " lần");
        if (tvViolationOtherDevice != null) tvViolationOtherDevice.setText("• Đăng nhập thiết bị khác: " + otherDeviceCount + " lần");
    }

    private void loadData() {
        String titleExtra = getIntent().getStringExtra("EXAM_TITLE");
        if (titleExtra == null) titleExtra = getIntent().getStringExtra("exam_title");
        if (titleExtra != null) tvExamTitle.setText(titleExtra);

        String roomCodeExtra = getIntent().getStringExtra("EXTRA_ROOM_CODE");
        if (roomCodeExtra == null) roomCodeExtra = getIntent().getStringExtra("ROOM_CODE");
        if (roomCodeExtra == null) roomCodeExtra = getIntent().getStringExtra("room_code");
        if (roomCodeExtra != null && !roomCodeExtra.trim().isEmpty()) {
            tvRoomCode.setText("Mã phòng: " + roomCodeExtra);
            tvRoomCode.setVisibility(View.VISIBLE);
        } else {
            tvRoomCode.setVisibility(View.GONE);
        }

        if (getIntent().hasExtra("SCORE") || getIntent().hasExtra("score")) {
            double s = getIntent().getDoubleExtra("SCORE", getIntent().getDoubleExtra("score", 0));
            tvScore.setText(s + "đ");
        }

        if (getIntent().hasExtra("TOTAL_CORRECT") || getIntent().hasExtra("total_correct")) {
            int tc = getIntent().getIntExtra("TOTAL_CORRECT", getIntent().getIntExtra("total_correct", 0));
            int tq = getIntent().getIntExtra("TOTAL_QUESTIONS", getIntent().getIntExtra("total_questions", 0));
            tvCorrectAnswers.setText(tc + "/" + tq);
            tvIncorrectAnswers.setText(String.valueOf(Math.max(0, tq - tc)));
        }

        updateTimeUI(startedAt, submittedAt);
        updateViolationCard(null);

        if (submissionId == null || submissionId.isEmpty()) return;
        
        api.studentResults(java.util.Collections.singletonMap("p_id", submissionId)).enqueue(new Callback<List<Submission>>() {
            @Override
            public void onResponse(Call<List<Submission>> call, Response<List<Submission>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    Submission sub = response.body().get(0);
                    currentSubmission = sub;

                    if (sub.score != null) tvScore.setText(sub.score + "đ");
                    int correct = sub.totalCorrect != null ? sub.totalCorrect : 0;
                    int total = sub.totalQuestions != null ? sub.totalQuestions : 0;
                    tvCorrectAnswers.setText(correct + "/" + total);
                    tvIncorrectAnswers.setText(String.valueOf(Math.max(0, total - correct)));

                    if (sub.leaveCount != null) leaveCount = sub.leaveCount;

                    if (sub.startedAt != null) startedAt = sub.startedAt;
                    if (sub.submittedAt != null) submittedAt = sub.submittedAt;
                    updateTimeUI(startedAt, submittedAt);

                    if (sub.getReviewSnapshot() != null && sub.getReviewSnapshot().size() > 0) {
                        String title = sub.getExamTitleSnapshot();
                        if (title == null || title.trim().isEmpty()) {
                            title = sub.getRoomNameSnapshot();
                        }
                        if (title == null || title.trim().isEmpty()) {
                            title = (sub.exam != null) ? sub.exam.title : "";
                        }
                        if (title != null && !title.isEmpty()) {
                            tvExamTitle.setText(title);
                        }

                        String code = sub.getRoomCodeSnapshot();
                        if (code == null || code.trim().isEmpty()) {
                            code = sub.roomCode;
                        }
                        if (code != null && !code.trim().isEmpty()) {
                            tvRoomCode.setText("Mã phòng: " + code);
                            tvRoomCode.setVisibility(View.VISIBLE);
                        }

                        allowViewAnswers = Boolean.TRUE.equals(sub.getAllowReviewSnapshot());
                        answerAdapter.setAllowViewAnswers(allowViewAnswers);

                        List<SubmissionAnswer> snapshotAnswers = parseReviewSnapshot(sub.getReviewSnapshot());
                        answerAdapter.setAnswers(snapshotAnswers);
                    } else {
                        if (sub.exam != null) {
                            tvExamTitle.setText(sub.exam.title != null ? sub.exam.title : "");
                            allowViewAnswers = Boolean.TRUE.equals(sub.getAllowReviewSnapshot());
                            answerAdapter.setAllowViewAnswers(allowViewAnswers);
                        }

                        if (sub.examId == null || sub.examId.trim().isEmpty()) {
                            List<SubmissionAnswer> emptyNoticeList = new ArrayList<>();
                            SubmissionAnswer noticeAns = new SubmissionAnswer();
                            noticeAns.question = new com.example.azotamini.core.model.Question();
                            noticeAns.question.content = "Đề thi gốc đã bị xóa nên không còn chi tiết từng câu của bài làm cũ này.";
                            emptyNoticeList.add(noticeAns);
                            answerAdapter.setAnswers(emptyNoticeList);
                        } else {
                            loadOldSubmissionAnswers(submissionId);
                        }
                    }

                    updateViolationCard(cheatLogAdapter.list);
                }
            }
            @Override
            public void onFailure(Call<List<Submission>> call, Throwable t) {
                Log.e(TAG, "getSubmissionDetails failure", t);
            }
        });

        loadCheatLogsFromApi();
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

        api.getCheatLogsBySubmission("eq." + submissionId).enqueue(new Callback<List<CheatLog>>() {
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

    private List<SubmissionAnswer> parseReviewSnapshot(com.google.gson.JsonArray reviewArray) {
        List<SubmissionAnswer> answers = new ArrayList<>();
        if (reviewArray == null) return answers;

        for (int i = 0; i < reviewArray.size(); i++) {
            if (!reviewArray.get(i).isJsonObject()) continue;
            com.google.gson.JsonObject qObj = reviewArray.get(i).getAsJsonObject();

            com.example.azotamini.core.model.Question q = new com.example.azotamini.core.model.Question();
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

    private void loadOldSubmissionAnswers(String subId) {
        api.getSubmissionAnswers("eq." + subId).enqueue(new Callback<List<SubmissionAnswer>>() {
            @Override
            public void onResponse(Call<List<SubmissionAnswer>> call, Response<List<SubmissionAnswer>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    answerAdapter.setAnswers(response.body());
                } else {
                    List<SubmissionAnswer> emptyNoticeList = new ArrayList<>();
                    SubmissionAnswer noticeAns = new SubmissionAnswer();
                    noticeAns.question = new com.example.azotamini.core.model.Question();
                    noticeAns.question.content = "Đề thi gốc đã bị xóa nên không còn chi tiết từng câu của bài làm cũ này.";
                    emptyNoticeList.add(noticeAns);
                    answerAdapter.setAnswers(emptyNoticeList);
                }
            }
            @Override
            public void onFailure(Call<List<SubmissionAnswer>> call, Throwable t) {
                List<SubmissionAnswer> emptyNoticeList = new ArrayList<>();
                SubmissionAnswer noticeAns = new SubmissionAnswer();
                noticeAns.question = new com.example.azotamini.core.model.Question();
                noticeAns.question.content = "Đề thi gốc đã bị xóa nên không còn chi tiết từng câu của bài làm cũ này.";
                emptyNoticeList.add(noticeAns);
                answerAdapter.setAnswers(emptyNoticeList);
            }
        });
    }

    class AnswerAdapter extends RecyclerView.Adapter<AnswerAdapter.VH> {
        List<SubmissionAnswer> list = new ArrayList<>();
        boolean allowViewAnswers = false;
        
        void setAnswers(List<SubmissionAnswer> answers) {
            this.list = answers != null ? answers : new ArrayList<>();
            notifyDataSetChanged();
        }
        
        void setAllowViewAnswers(boolean allowViewAnswers) {
            this.allowViewAnswers = allowViewAnswers;
            notifyDataSetChanged();
        }
        
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.student_item_answer_detail, parent, false);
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
                            if (allowViewAnswers) {
                                if (Boolean.TRUE.equals(ans.isCorrect)) {
                                    tvOpt.setTextColor(0xFF4CAF50); // Green
                                } else {
                                    tvOpt.setTextColor(0xFFF44336); // Red
                                }
                            }
                        } else if (allowViewAnswers && Boolean.TRUE.equals(opt.isCorrect)) {
                            tvOpt.setTextColor(0xFF4CAF50); // Green
                        }
                        holder.layoutOptions.addView(tvOpt);
                    }
                }
            } else {
                holder.tvContent.setText("Không có nội dung câu hỏi");
                holder.layoutOptions.removeAllViews();
            }
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvQuestionNumber, tvContent;
            LinearLayout layoutOptions;
            public VH(@NonNull View itemView) {
                super(itemView);
                tvQuestionNumber = itemView.findViewById(R.id.tvQuestionNumber);
                tvContent = itemView.findViewById(R.id.tvQuestionContent);
                layoutOptions = itemView.findViewById(R.id.layoutOptions);
            }
        }
    }

    class CheatLogAdapter extends RecyclerView.Adapter<CheatLogAdapter.VH> {
        List<CheatLog> list = new ArrayList<>();

        void setLogs(List<CheatLog> logs) {
            this.list = logs != null ? logs : new ArrayList<>();
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.student_item_cheat_log, parent, false);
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
                holder.tvDuration.setText("Thời gian: " + (log.durationSeconds != null ? log.durationSeconds : 0) + "s");
            } else if (type.contains("SCREENSHOT")) {
                holder.tvType.setText("Chụp màn hình");
                holder.tvType.setTextColor(android.graphics.Color.parseColor("#C62828"));
                holder.tvDuration.setVisibility(View.VISIBLE);
                holder.tvDuration.setText("Thời gian: " + (log.durationSeconds != null ? log.durationSeconds : 0) + "s");
            } else {
                holder.tvType.setText(log.violationType != null ? log.violationType : "Thoát ứng dụng");
                holder.tvType.setTextColor(android.graphics.Color.parseColor("#C62828"));
                holder.tvDuration.setVisibility(View.VISIBLE);
                holder.tvDuration.setText("Thời gian: " + (log.durationSeconds != null ? log.durationSeconds : 0) + "s");
            }

            holder.tvNote.setText(log.note != null ? log.note : "");
            holder.tvTime.setText(DateTimeUtils.formatVietnamDateTime(log.createdAt != null ? log.createdAt : log.leftAt, "HH:mm:ss - dd/MM/yyyy"));
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvType, tvTime, tvNote, tvDuration;
            public VH(@NonNull View itemView) {
                super(itemView);
                tvType = itemView.findViewById(R.id.tvType);
                tvTime = itemView.findViewById(R.id.tvTime);
                tvNote = itemView.findViewById(R.id.tvNote);
                tvDuration = itemView.findViewById(R.id.tvDuration);
            }
        }
    }
}
