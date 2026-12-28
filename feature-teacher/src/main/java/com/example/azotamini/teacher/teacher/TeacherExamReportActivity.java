package com.example.azotamini.teacher.teacher;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.core.utils.ListSortHelper;
import com.example.azotamini.core.utils.ListSortHelper.SortDirection;
import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.databinding.TeacherActivityExamReportBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình Báo cáo kết quả bài thi dành cho Giáo viên (Teacher Exam Report Activity).
 * Hiển thị danh sách kết quả lượt nộp bài của sinh viên và phân tích biểu đồ/thống kê điểm số.
 */
public class TeacherExamReportActivity extends AppCompatActivity {
    private TeacherActivityExamReportBinding binding;
    private SupabaseRestApi api;
    private SessionManager sessionManager;

    private String examId;
    private String examTitle;

    private ReportAdapter adapter;
    private List<Submission> fullList = new ArrayList<>();
    private List<Submission> displayList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = TeacherActivityExamReportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        sessionManager = new SessionManager(this);
        api = RetrofitClient.getInstance(this).getRestApi();

        examId = getIntent().getStringExtra("EXAM_ID");
        if (examId == null) examId = getIntent().getStringExtra("exam_id");
        
        examTitle = getIntent().getStringExtra("EXAM_TITLE");
        if (examTitle == null) examTitle = getIntent().getStringExtra("exam_title");

        setSupportActionBar(binding.teacherToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(examTitle != null ? examTitle : "Báo cáo bài làm");
        }
        binding.teacherToolbar.setNavigationOnClickListener(v -> finish());

        adapter = new ReportAdapter(displayList, sub -> openSubmissionDetail(sub));
        binding.teacherRvSubmissions.setLayoutManager(new LinearLayoutManager(this));
        binding.teacherRvSubmissions.setAdapter(adapter);

        binding.teacherSortBar.setShowScoreOption(false);
        binding.teacherSortBar.setOnSortChangeListener((field, direction) -> filterAndDisplay());

        binding.teacherSwipeRefresh.setOnRefreshListener(this::loadSubmissions);

        loadSubmissions();
    }

    private void loadSubmissions() {
        if (examId == null) return;
        binding.teacherSwipeRefresh.setRefreshing(true);

        api.getClassReport("eq." + examId).enqueue(new Callback<List<Submission>>() {
            @Override
            public void onResponse(Call<List<Submission>> call, Response<List<Submission>> response) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    fullList.clear();
                    fullList.addAll(response.body());
                    updateSummaryCard();
                    filterAndDisplay();
                } else {
                    if (response.code() == 401) {
                        sessionManager.clearSession();
                        Toast.makeText(TeacherExamReportActivity.this, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.", Toast.LENGTH_LONG).show();
                        try {
                            Intent intent = new Intent(TeacherExamReportActivity.this, Class.forName("com.example.azotamini.core.auth.LoginActivity"));
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        } catch (ClassNotFoundException e) {
                            e.printStackTrace();
                        }
                    } else {
                        String error = "";
                        try { if (response.errorBody() != null) error = response.errorBody().string(); } catch (Exception ignored) {}
                        new MaterialAlertDialogBuilder(TeacherExamReportActivity.this)
                                .setTitle("Lỗi tải báo cáo")
                                .setMessage("Mã lỗi: " + response.code() + "\n" + error)
                                .setPositiveButton("Đóng", null)
                                .show();
                    }
                }
            }

            @Override
            public void onFailure(Call<List<Submission>> call, Throwable t) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                Toast.makeText(TeacherExamReportActivity.this, "Lỗi kết nối mạng khi tải báo cáo", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateSummaryCard() {
        int totalSubmissions = fullList.size();
        int violationSubmissions = 0;

        for (Submission s : fullList) {
            if (s.leaveCount != null && s.leaveCount > 0) {
                violationSubmissions++;
            }
        }

        String summaryText = "Tổng bài nộp: " + totalSubmissions +
                " | Bài có vi phạm: " + violationSubmissions;
        binding.teacherTvSummary.setText(summaryText);
    }

    private void filterAndDisplay() {
        displayList.clear();
        displayList.addAll(fullList);

        SortDirection dir = binding.teacherSortBar.getCurrentDirection();
        displayList.sort((sub1, sub2) -> {
            Long t1 = DateTimeUtils.parseIsoToEpochMillis(sub1.submittedAt != null ? sub1.submittedAt : sub1.startedAt);
            Long t2 = DateTimeUtils.parseIsoToEpochMillis(sub2.submittedAt != null ? sub2.submittedAt : sub2.startedAt);
            long id1 = 0, id2 = 0;
            try { if (sub1.id != null) id1 = Long.parseLong(sub1.id); } catch (Exception ignored) {}
            try { if (sub2.id != null) id2 = Long.parseLong(sub2.id); } catch (Exception ignored) {}
            return ListSortHelper.compareNullableLong(t1, t2, dir, id1, id2);
        });

        adapter.notifyDataSetChanged();
        binding.teacherLlEmpty.setVisibility(displayList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openSubmissionDetail(Submission s) {
        String studentName = (s.profile != null && s.profile.fullName != null && !s.profile.fullName.isEmpty())
                ? s.profile.fullName : (s.studentId != null ? s.studentId : "Học sinh");
        String studentEmail = (s.profile != null && s.profile.email != null) ? s.profile.email : "";

        Intent intent = new Intent(this, TeacherSubmissionDetailActivity.class);
        intent.putExtra("submission_id", s.id);
        intent.putExtra("SUBMISSION_ID", s.id);
        intent.putExtra("exam_id", s.examId != null ? s.examId : examId);
        intent.putExtra("EXAM_ID", s.examId != null ? s.examId : examId);
        intent.putExtra("room_code", s.roomCode);
        intent.putExtra("ROOM_CODE", s.roomCode);
        intent.putExtra("student_id", s.studentId);
        intent.putExtra("STUDENT_ID", s.studentId);
        intent.putExtra("student_name", studentName);
        intent.putExtra("student_email", studentEmail);
        intent.putExtra("exam_title", examTitle);
        intent.putExtra("score", s.score != null ? s.score : 0.0);
        intent.putExtra("total_correct", s.totalCorrect != null ? s.totalCorrect : 0);
        intent.putExtra("total_questions", s.totalQuestions != null ? s.totalQuestions : 0);
        intent.putExtra("leave_count", s.leaveCount != null ? s.leaveCount : 0);
        intent.putExtra("submitted_at", s.submittedAt);
        startActivity(intent);
    }

    interface OnSubmissionClickListener {
        void onClick(Submission submission);
    }

    static class ReportAdapter extends RecyclerView.Adapter<ReportAdapter.VH> {
        private final List<Submission> list;
        private final OnSubmissionClickListener listener;

        ReportAdapter(List<Submission> list, OnSubmissionClickListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.teacher_item_submission_report, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Submission s = list.get(position);

            String name = (s.profile != null && s.profile.fullName != null && !s.profile.fullName.isEmpty())
                    ? s.profile.fullName : (s.studentId != null ? s.studentId : "Học sinh");
            String email = (s.profile != null && s.profile.email != null) ? s.profile.email : "";

            holder.tvName.setText(name);
            holder.tvEmail.setText(email);
            if (name.length() > 0) {
                holder.tvAvatar.setText(name.substring(0, 1).toUpperCase(Locale.US));
            } else {
                holder.tvAvatar.setText("H");
            }

            holder.tvScore.setText((s.score != null ? s.score : 0.0) + "đ");
            holder.tvCorrect.setText("Đúng: " + (s.totalCorrect != null ? s.totalCorrect : 0) + "/" + (s.totalQuestions != null ? s.totalQuestions : 0));
            holder.tvRoomCode.setText("Phòng: " + (s.roomCode != null ? s.roomCode : "--"));
            holder.tvTime.setText(formatDateTime(s.submittedAt));
            holder.tvCheatBadge.setVisibility(View.GONE);

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onClick(s);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        private String formatDateTime(String isoString) {
            return DateTimeUtils.formatVietnamDateTime(isoString, "HH:mm - dd/MM/yyyy");
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvAvatar, tvName, tvEmail, tvScore, tvCorrect, tvRoomCode, tvTime, tvCheatBadge;

            VH(@NonNull View itemView) {
                super(itemView);
                tvAvatar = itemView.findViewById(R.id.teacher_tv_student_avatar);
                tvName = itemView.findViewById(R.id.teacher_tv_student_name);
                tvEmail = itemView.findViewById(R.id.teacher_tv_student_email);
                tvScore = itemView.findViewById(R.id.teacher_tv_score);
                tvCorrect = itemView.findViewById(R.id.teacher_tv_correct);
                tvRoomCode = itemView.findViewById(R.id.teacher_tv_room_code);
                tvTime = itemView.findViewById(R.id.teacher_tv_time);
                tvCheatBadge = itemView.findViewById(R.id.teacher_tv_cheat_badge);
            }
        }
    }
}
