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

import com.example.azotamini.core.model.ExamRoomResultStudent;
import com.example.azotamini.core.model.ExamRoomSession;
import com.example.azotamini.core.model.RoomParticipant;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.core.utils.ListSortHelper;
import com.example.azotamini.core.utils.ListSortHelper.SortDirection;
import com.example.azotamini.core.utils.ListSortHelper.SortField;
import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.databinding.TeacherActivityRoomResultDetailBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình Báo cáo & Kết quả Chi tiết của Phiên thi dành cho Giáo viên (Teacher Room Result Detail Activity).
 * Thống kê tổng quan phiên thi (điểm trung bình, cao nhất, thấp nhất, tổng số vi phạm),
 * hiển thị bảng danh sách điểm thi của từng sinh viên và hỗ trợ xuất báo cáo định dạng file Excel (.xlsx).
 */
public class TeacherRoomResultDetailActivity extends AppCompatActivity {
    private TeacherActivityRoomResultDetailBinding binding;
    private SupabaseRestApi api;
    private ReportViewModel reports;
    private String extremes = "";
    private final androidx.activity.result.ActivityResultLauncher<String> saveExcel = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.CreateDocument(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            uri -> reports.save(uri));
    private SessionManager sessionManager;

    private String sessionId;
    private String examId;
    private String examCode;
    private String examTitle;
    private String roomName;
    private String endedAt;

    private StudentResultAdapter adapter;
    private List<StudentResultItem> fullList = new ArrayList<>();
    private List<StudentResultItem> displayList = new ArrayList<>();
    private int selectedFilterId = R.id.teacher_chip_all;
    private String searchQuery = "";
    private boolean isSyncingSearchInput = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = TeacherActivityRoomResultDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        sessionManager = new SessionManager(this);
        api = RetrofitClient.getInstance(this).getRestApi();

        sessionId = getIntent().getStringExtra("SESSION_ID");
        if (sessionId == null) sessionId = getIntent().getStringExtra("session_id");

        examId = getIntent().getStringExtra("EXAM_ID");
        if (examId == null) examId = getIntent().getStringExtra("exam_id");

        examCode = getIntent().getStringExtra("ROOM_CODE");
        if (examCode == null) examCode = getIntent().getStringExtra("room_code");

        examTitle = getIntent().getStringExtra("EXAM_TITLE");
        if (examTitle == null) examTitle = getIntent().getStringExtra("exam_title");

        roomName = getIntent().getStringExtra("EXTRA_ROOM_NAME");
        if (roomName == null || roomName.trim().isEmpty()) {
            roomName = getIntent().getStringExtra("ROOM_NAME");
        }
        if (roomName == null || roomName.trim().isEmpty()) {
            roomName = examTitle;
        }

        endedAt = getIntent().getStringExtra("EXTRA_ENDED_AT");
        if (endedAt == null) endedAt = getIntent().getStringExtra("ENDED_AT");
        if (endedAt == null) endedAt = getIntent().getStringExtra("ended_at");

        setSupportActionBar(binding.teacherToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Chi tiết ca thi");
            String sub = (examTitle != null ? "Đề: " + examTitle : "") +
                    (examCode != null ? " • Mã: " + examCode : "");
            getSupportActionBar().setSubtitle(sub);
        }
        binding.teacherToolbar.setNavigationOnClickListener(v -> finish());

        binding.teacherTvExamTitle.setText(roomName != null ? roomName : "");
        binding.teacherTvRoomCode.setText(examCode != null ? examCode : "");
        binding.teacherTvEndedTime.setText("Kết thúc lúc: " + formatDateTime(endedAt));

        if ((endedAt == null || endedAt.trim().isEmpty() || endedAt.equals("--")) && sessionId != null && !sessionId.isEmpty()) {
            api.getSessionById("eq." + sessionId).enqueue(new Callback<List<ExamRoomSession>>() {
                @Override
                public void onResponse(Call<List<ExamRoomSession>> call, Response<List<ExamRoomSession>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        ExamRoomSession session = response.body().get(0);
                        if (session.endedAt != null) {
                            endedAt = session.endedAt;
                            binding.teacherTvEndedTime.setText("Kết thúc lúc: " + formatDateTime(endedAt));
                        }
                    }
                }
                @Override public void onFailure(Call<List<ExamRoomSession>> call, Throwable t) {}
            });
        }

        adapter = new StudentResultAdapter(displayList, item -> handleStudentClick(item));
        binding.teacherRvStudents.setLayoutManager(new LinearLayoutManager(this));
        binding.teacherRvStudents.setAdapter(adapter);

        binding.teacherSwipeRefresh.setOnRefreshListener(this::loadRoomData);

        binding.teacherChipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                selectedFilterId = checkedIds.get(0);
                filterAndDisplay();
            }
        });

        binding.teacherSortBar.setShowScoreOption(true);
        binding.teacherSortBar.setOnSortChangeListener((field, direction) -> filterAndDisplay());

        reports = new androidx.lifecycle.ViewModelProvider(this).get(ReportViewModel.class);
        reports.state.observe(this, this::onReportState);
        binding.teacherBtnStats.setOnClickListener(v -> prepareReport(false));
        binding.teacherBtnExcel.setOnClickListener(v -> prepareReport(true));
        binding.teacherBtnDeleteSession.setOnClickListener(v -> confirmDeleteSession());

        setupSearchBar();
        loadRoomData();
    }

    private void loadRoomData() {
        if (sessionId == null && (examId == null || examCode == null)) return;
        binding.teacherSwipeRefresh.setRefreshing(true);
        updateReportButtons();

        if (sessionId != null) {
            api.getExamRoomResultStudents("eq." + sessionId).enqueue(new Callback<List<ExamRoomResultStudent>>() {
                @Override
                public void onResponse(Call<List<ExamRoomResultStudent>> call, Response<List<ExamRoomResultStudent>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        binding.teacherSwipeRefresh.setRefreshing(false);
                        processSnapshotData(response.body());
                    } else if (examId != null && examCode != null) {
                        loadLiveRoomData();
                    } else {
                        binding.teacherSwipeRefresh.setRefreshing(false);
                        if (!response.isSuccessful()) handleError(response);
                    }
                }

                @Override
                public void onFailure(Call<List<ExamRoomResultStudent>> call, Throwable t) {
                    if (examId != null && examCode != null) {
                        loadLiveRoomData();
                    } else {
                        binding.teacherSwipeRefresh.setRefreshing(false);
                        Toast.makeText(TeacherRoomResultDetailActivity.this, "Lỗi kết nối mạng", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        } else {
            loadLiveRoomData();
        }
    }

    private void loadLiveRoomData() {
        api.getRoomParticipants("eq." + examId, "eq." + examCode, "joined_at.asc").enqueue(new Callback<List<RoomParticipant>>() {
            @Override
            public void onResponse(Call<List<RoomParticipant>> call, Response<List<RoomParticipant>> responseP) {
                if (!responseP.isSuccessful()) {
                    handleError(responseP);
                    return;
                }
                List<RoomParticipant> participants = responseP.body() != null ? responseP.body() : new ArrayList<>();

                api.getSubmissionsByRoom("eq." + examId, "eq." + examCode).enqueue(new Callback<List<Submission>>() {
                    @Override
                    public void onResponse(Call<List<Submission>> call2, Response<List<Submission>> responseS) {
                        binding.teacherSwipeRefresh.setRefreshing(false);
                        if (!responseS.isSuccessful()) {
                            handleError(responseS);
                            return;
                        }
                        List<Submission> submissions = responseS.body() != null ? responseS.body() : new ArrayList<>();
                        processAndDisplayData(participants, submissions);
                    }

                    @Override
                    public void onFailure(Call<List<Submission>> call2, Throwable t) {
                        binding.teacherSwipeRefresh.setRefreshing(false);
                        Toast.makeText(TeacherRoomResultDetailActivity.this, "Lỗi kết nối mạng tải bài nộp", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onFailure(Call<List<RoomParticipant>> call, Throwable t) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                Toast.makeText(TeacherRoomResultDetailActivity.this, "Lỗi kết nối mạng tải học sinh", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void processSnapshotData(List<ExamRoomResultStudent> snapshotList) {
        fullList.clear();
        for (ExamRoomResultStudent s : snapshotList) {
            StudentResultItem item = new StudentResultItem();
            item.studentId = s.studentId;
            item.studentName = (s.studentName != null && !s.studentName.isEmpty()) ? s.studentName : s.studentId;
            item.studentEmail = s.studentEmail != null ? s.studentEmail : "";
            item.participantStatus = s.status;
            item.snapshotSubmissionId = s.submissionId;
            item.snapshotScore = s.score;
            item.snapshotTotalCorrect = s.totalCorrect;
            item.snapshotTotalQuestions = s.totalQuestions;
            item.snapshotStartedAt = s.startedAt;
            item.snapshotSubmittedAt = s.submittedAt;
            item.cheatLogsJsonStr = s.cheatLogsJson != null ? s.cheatLogsJson.toString() : null;
            item.answersJsonStr = s.answersJson != null ? s.answersJson.toString() : null;

            item.snapshotViolations = s.leaveCount;
            fullList.add(item);
        }
        renderSummary();
    }

    private void processAndDisplayData(List<RoomParticipant> participants, List<Submission> submissions) {
        Map<String, Submission> submissionMap = new HashMap<>();
        for (Submission s : submissions) {
            if (s.studentId != null) {
                submissionMap.put(s.studentId, s);
            }
        }

        Map<String, StudentResultItem> itemMap = new HashMap<>();
        for (RoomParticipant p : participants) {
            if (p.studentId != null) {
                StudentResultItem item = new StudentResultItem();
                item.studentId = p.studentId;
                item.studentName = (p.studentName != null && !p.studentName.isEmpty()) ? p.studentName : p.studentId;
                item.studentEmail = p.studentEmail != null ? p.studentEmail : "";
                item.participantStatus = p.status;
                item.submission = submissionMap.get(p.studentId);
                itemMap.put(p.studentId, item);
            }
        }

        for (Submission s : submissions) {
            if (s.studentId != null && !itemMap.containsKey(s.studentId)) {
                StudentResultItem item = new StudentResultItem();
                item.studentId = s.studentId;
                String name = (s.profile != null && s.profile.fullName != null) ? s.profile.fullName : s.studentId;
                String email = (s.profile != null && s.profile.email != null) ? s.profile.email : "";
                item.studentName = name;
                item.studentEmail = email;
                item.participantStatus = "SUBMITTED";
                item.submission = s;
                itemMap.put(s.studentId, item);
            }
        }

        fullList.clear();
        fullList.addAll(itemMap.values());

        renderSummary();
    }

    private void renderSummary() {
        int submitted = 0;
        double sum = 0;
        List<StudentResultItem> scored = new ArrayList<>();
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (StudentResultItem item : fullList) {
            if (!item.isSubmitted()) continue;
            submitted++;
            Double score = item.getScore();
            if (score == null) continue;
            scored.add(item);
            sum += score;
            min = Math.min(min, score);
            max = Math.max(max, score);
        }
        int size = fullList.size();
        int percent = size == 0 ? 0 : Math.round(submitted * 100f / size);
        binding.teacherTvSummaryCounts.setText(submitted + "/" + size + " đã nộp  •  "
                + (size - submitted) + " chưa nộp");
        String avg = scored.isEmpty() ? "—" : String.format(Locale.getDefault(), "%.2f", sum / scored.size());
        binding.teacherTvSummaryScores.setText("Điểm TB " + avg + "  •  Hoàn thành " + percent + "%");
        binding.teacherCompletion.setProgressCompat(percent, false);
        extremes = scored.isEmpty() ? "Chưa có điểm" : formatTopStudentsString("Cao nhất", scored, max)
                + "\n" + formatTopStudentsString("Thấp nhất", scored, min);
        updateReportButtons();
        filterAndDisplay();
    }

    private void updateReportButtons() {
        boolean enabled = !fullList.isEmpty() && !binding.teacherSwipeRefresh.isRefreshing()
                && reports.state.getValue() == ReportViewModel.State.IDLE;
        binding.teacherBtnStats.setEnabled(enabled);
        binding.teacherBtnExcel.setEnabled(enabled);
    }

    private void prepareReport(boolean excel) {
        reports.prepare(api, roomName == null ? examTitle : roomName, examCode, fullList, excel);
    }

    private void onReportState(ReportViewModel.State state) {
        updateReportButtons();
        binding.teacherBtnExcel.setText(state == ReportViewModel.State.WRITING ? "Đang lưu…"
                : state == ReportViewModel.State.LOADING ? "Đang tải…" : "Xuất Excel");
        switch (state) {
            case DISPLAY:
                showStatistics(reports.report);
                break;
            case PICK_FILE:
                reports.state.setValue(ReportViewModel.State.PICKING);
                try {
                    String code = examCode == null ? "ca-thi" : examCode.replaceAll("[^a-zA-Z0-9_-]", "_");
                    saveExcel.launch("Bang-diem-" + code + ".xlsx");
                } catch (android.content.ActivityNotFoundException e) {
                    reports.state.setValue(ReportViewModel.State.WRITE_FAILED);
                }
                return;
            case SAVED:
                Toast.makeText(this, "Đã lưu bảng điểm Excel", Toast.LENGTH_SHORT).show();
                break;
            case LOAD_FAILED:
                Toast.makeText(this, "Không tải được chi tiết bài thi. Hãy thử lại.", Toast.LENGTH_LONG).show();
                break;
            case WRITE_FAILED:
                Toast.makeText(this, "Không ghi được tệp Excel. Hãy chọn lại vị trí lưu.", Toast.LENGTH_LONG).show();
                break;
            default:
                return;
        }
        reports.state.setValue(ReportViewModel.State.IDLE);
    }

    private void showStatistics(RoomReport report) {
        StringBuilder text = new StringBuilder(extremes).append("\n\nPhân bố điểm");
        for (int i = 0; i < report.bands.length; i++) {
            text.append("\n").append(RoomReport.BAND_NAMES[i]).append("   ·   ")
                    .append(report.bands[i]).append(" bài");
        }
        text.append("\n\nChi tiết ").append(report.detailed).append("/").append(report.submitted)
                .append(" bài đã nộp");
        if (!report.questions.isEmpty()) text.append("\nSắp xếp từ tỷ lệ đúng thấp nhất");
        for (RoomReport.QuestionStat q : report.hardestFirst()) {
            text.append("\n\n").append(q.label).append("\n")
                    .append(String.format(Locale.getDefault(), "%.1f%% đúng", q.percent()))
                    .append("   ·   ").append(q.correct).append(" đúng, ").append(q.wrong())
                    .append(" sai, ").append(q.blank).append(" bỏ trống");
        }
        android.widget.LinearLayout content = new android.widget.LinearLayout(this);
        content.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        content.setPadding(pad, 0, pad, pad);
        TextView summary = new TextView(this);
        summary.setText(text);
        content.addView(summary);
        content.addView(new ScoreDistributionChart(this, report.bands));
        new MaterialAlertDialogBuilder(this)
                .setTitle("Thống kê cả phòng")
                .setView(content)
                .setPositiveButton("Đóng", null)
                .show();
    }

    private static final class ScoreDistributionChart extends View {
        private static final String[] LABELS = {"< 5", "5 – 6,4", "6,5 – 7,9", "8 – 10"};
        private final int[] counts;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final float density;
        ScoreDistributionChart(android.content.Context context, int[] counts) {
            super(context);
            this.counts = counts.clone();
            density = getResources().getDisplayMetrics().density;
            setContentDescription("Biểu đồ phân bố điểm: " + counts[0] + ", " + counts[1] + ", " + counts[2] + ", " + counts[3] + " bài");
        }
        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, android.view.View.MeasureSpec.makeMeasureSpec((int) (164 * density), android.view.View.MeasureSpec.EXACTLY));
        }
        @Override protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            int max = 1;
            for (int count : counts) max = Math.max(max, count);
            float labelWidth = 72 * density;
            float right = getWidth() - 32 * density;
            float row = 38 * density;
            int[] colors = {0xffdc2626, 0xfff59e0b, 0xff2563eb, 0xff16a34a};
            for (int i = 0; i < counts.length; i++) {
                float y = (22 + i * row) * density;
                paint.setColor(0xff334155);
                paint.setTextSize(12 * density);
                canvas.drawText(LABELS[i], 0, y + 4 * density, paint);
                float left = labelWidth;
                float available = Math.max(8, right - left);
                paint.setColor(0xffe8ecf4);
                canvas.drawRoundRect(left, y - 9 * density, right, y + 9 * density, 8 * density, 8 * density, paint);
                paint.setColor(colors[i]);
                float barRight = left + available * counts[i] / max;
                if (counts[i] > 0) canvas.drawRoundRect(left, y - 9 * density, barRight, y + 9 * density, 8 * density, 8 * density, paint);
                paint.setColor(0xff334155);
                canvas.drawText(String.valueOf(counts[i]), right + 6 * density, y + 4 * density, paint);
            }
        }
    }

    private String getDisplayName(StudentResultItem item) {
        if (item.studentName != null && !item.studentName.trim().isEmpty()) {
            return item.studentName.trim();
        }
        if (item.studentEmail != null && !item.studentEmail.trim().isEmpty()) {
            return item.studentEmail.trim();
        }
        if (item.studentId != null && !item.studentId.trim().isEmpty()) {
            return item.studentId.trim();
        }
        return "Sinh viên";
    }

    private String formatTopStudentsString(String label, List<StudentResultItem> items, double targetScore) {
        List<String> names = new ArrayList<>();
        for (StudentResultItem item : items) {
            Double score = item.getScore();
            if (score != null && Math.abs(score - targetScore) < 0.001) {
                names.add(getDisplayName(item));
            }
        }

        if (names.isEmpty()) {
            return label + ": --";
        }

        String scoreText = (targetScore == (long) targetScore ? String.format(Locale.US, "%d", (long) targetScore) : String.format(Locale.US, "%.1f", targetScore)) + "đ";

        if (names.size() == 1) {
            return label + ": " + names.get(0) + " (" + scoreText + ")";
        } else if (names.size() == 2) {
            return label + ": " + names.get(0) + ", " + names.get(1) + " (" + scoreText + ")";
        } else {
            int otherCount = names.size() - 2;
            return label + ": " + names.get(0) + ", " + names.get(1) + " và " + otherCount + " SV khác (" + scoreText + ")";
        }
    }

    private void setupSearchBar() {
        binding.etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (isSyncingSearchInput) return;

                searchQuery = s.toString();
                binding.btnClearSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                filterAndDisplay();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });

        binding.btnClearSearch.setOnClickListener(v -> {
            binding.etSearch.setText("");
            searchQuery = "";
            filterAndDisplay();
        });

        binding.etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                binding.etSearch.clearFocus();
                return true;
            }
            return false;
        });
    }

    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    private String normalizeSearchText(String s) {
        if (s == null) return "";
        String normalized = java.text.Normalizer.normalize(s.trim(), java.text.Normalizer.Form.NFD);
        normalized = normalized.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        normalized = normalized.replace('đ', 'd').replace('Đ', 'D');
        return normalized.toLowerCase(Locale.ROOT);
    }

    private void filterAndDisplay() {
        displayList.clear();
        String normQuery = normalizeSearchText(searchQuery);

        for (StudentResultItem item : fullList) {
            boolean isSubmitted = item.isSubmitted();

            boolean passStatus = true;
            if (selectedFilterId == R.id.teacher_chip_submitted) {
                passStatus = isSubmitted;
            } else if (selectedFilterId == R.id.teacher_chip_unsubmitted) {
                passStatus = !isSubmitted;
            }

            if (!passStatus) continue;

            if (!normQuery.isEmpty()) {
                String name = normalizeSearchText(item.studentName);
                String email = normalizeSearchText(item.studentEmail);
                if (!name.contains(normQuery) && !email.contains(normQuery)) {
                    continue;
                }
            }

            displayList.add(item);
        }

        SortField field = binding.teacherSortBar.getCurrentField();
        SortDirection dir = binding.teacherSortBar.getCurrentDirection();

        displayList.sort((i1, i2) -> {
            boolean s1 = i1.isSubmitted();
            boolean s2 = i2.isSubmitted();

            // Unsubmitted students ALWAYS at the bottom
            if (s1 != s2) {
                return s1 ? -1 : 1;
            }

            if (!s1) {
                // Both unsubmitted: sort A-Z by student name
                String n1 = i1.studentName != null ? i1.studentName : "";
                String n2 = i2.studentName != null ? i2.studentName : "";
                return n1.compareToIgnoreCase(n2);
            }

            // Both submitted: sort by field
            Long time1 = DateTimeUtils.parseIsoToEpochMillis(i1.getSubmittedAt());
            if (time1 == null) time1 = DateTimeUtils.parseIsoToEpochMillis(i1.getStartedAt());

            Long time2 = DateTimeUtils.parseIsoToEpochMillis(i2.getSubmittedAt());
            if (time2 == null) time2 = DateTimeUtils.parseIsoToEpochMillis(i2.getStartedAt());

            long id1 = 0, id2 = 0;
            try { if (i1.studentId != null) id1 = Long.parseLong(i1.studentId); } catch (Exception ignored) {}
            try { if (i2.studentId != null) id2 = Long.parseLong(i2.studentId); } catch (Exception ignored) {}

            if (field == SortField.TIME) {
                return ListSortHelper.compareNullableLong(time1, time2, dir, id1, id2);
            } else { // SCORE
                Double score1 = i1.getScore();
                Double score2 = i2.getScore();
                return ListSortHelper.compareNullableDouble(score1, score2, dir, time1, time2);
            }
        });

        adapter.notifyDataSetChanged();

        if (displayList.isEmpty()) {
            binding.teacherLlEmpty.setVisibility(View.VISIBLE);
            if (!fullList.isEmpty() && !searchQuery.trim().isEmpty()) {
                binding.teacherTvEmptyTitle.setText("Không tìm thấy sinh viên phù hợp");
            } else {
                binding.teacherTvEmptyTitle.setText("Không có sinh viên nào");
            }
        } else {
            binding.teacherLlEmpty.setVisibility(View.GONE);
        }
    }

    private void handleStudentClick(StudentResultItem item) {
        boolean isSubmitted = item.submission != null || "SUBMITTED".equalsIgnoreCase(item.participantStatus) || item.snapshotScore != null;
        if (isSubmitted) {
            String subId = item.submission != null ? item.submission.id : item.snapshotSubmissionId;
            Double score = item.submission != null ? item.submission.score : item.snapshotScore;
            Integer totalCorrect = item.submission != null ? item.submission.totalCorrect : item.snapshotTotalCorrect;
            Integer totalQuestions = item.submission != null ? item.submission.totalQuestions : item.snapshotTotalQuestions;
            Integer leaveCount = item.submission != null ? item.submission.leaveCount : 0;
            String startedAt = item.submission != null ? item.submission.startedAt : item.snapshotStartedAt;
            String submittedAt = item.submission != null ? item.submission.submittedAt : item.snapshotSubmittedAt;

            Intent intent = new Intent(this, TeacherSubmissionDetailActivity.class);
            if (subId != null) {
                intent.putExtra("submission_id", subId);
                intent.putExtra("SUBMISSION_ID", subId);
            }
            intent.putExtra("exam_id", examId);
            intent.putExtra("EXAM_ID", examId);
            intent.putExtra("room_code", examCode);
            intent.putExtra("ROOM_CODE", examCode);
            intent.putExtra("student_id", item.studentId);
            intent.putExtra("STUDENT_ID", item.studentId);
            intent.putExtra("student_name", item.studentName);
            intent.putExtra("student_email", item.studentEmail);
            intent.putExtra("exam_title", examTitle);
            intent.putExtra("EXTRA_ROOM_NAME", roomName);
            intent.putExtra("score", score != null ? score : 0.0);
            intent.putExtra("total_correct", totalCorrect != null ? totalCorrect : 0);
            intent.putExtra("total_questions", totalQuestions != null ? totalQuestions : 0);
            intent.putExtra("leave_count", leaveCount != null ? leaveCount : 0);
            intent.putExtra("started_at", startedAt);
            intent.putExtra("EXTRA_STARTED_AT", startedAt);
            intent.putExtra("submitted_at", submittedAt);

            if (item.cheatLogsJsonStr != null && !item.cheatLogsJsonStr.isEmpty()) {
                intent.putExtra("EXTRA_CHEAT_LOGS_JSON", item.cheatLogsJsonStr);
            }
            if (item.answersJsonStr != null && !item.answersJsonStr.isEmpty()) {
                intent.putExtra("EXTRA_ANSWERS_JSON", item.answersJsonStr);
            }
            startActivity(intent);
        } else {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Chưa nộp bài")
                    .setMessage("Sinh viên này chưa nộp bài trong phòng thi " + (examCode != null ? examCode : "") + ".")
                    .setPositiveButton("Đóng", null)
                    .show();
        }
    }

    private void confirmDeleteSession() {
        if (sessionId == null || sessionId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy ID ca thi", Toast.LENGTH_SHORT).show();
            return;
        }

        String roomNameOrTitle = (roomName != null && !roomName.trim().isEmpty()) ? roomName : (examTitle != null ? examTitle : "ca thi");

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Xóa kết quả ca thi")
                .setMessage("Bạn có chắc muốn xóa kết quả ca thi \"" + roomNameOrTitle + "\"? Toàn bộ điểm số và lịch sử bài làm trong ca thi này sẽ bị xóa vĩnh viễn.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", (d, which) -> {
                    if (binding.teacherBtnDeleteSession != null) {
                        binding.teacherBtnDeleteSession.setEnabled(false);
                    }
                    deleteSessionData();
                })
                .show();

        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setTextColor(android.graphics.Color.parseColor("#C62828"));
    }

    private void deleteSessionData() {
        api.deleteExamRoomResultStudents("eq." + sessionId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.code() == 401) {
                    handleAuthExpired();
                    return;
                }
                deleteSessionRecord();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                deleteSessionRecord();
            }
        });
    }

    private void deleteSessionRecord() {
        api.deleteExamRoomSession("eq." + sessionId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.code() == 401) {
                    handleAuthExpired();
                    return;
                }
                if (response.isSuccessful()) {
                    Toast.makeText(TeacherRoomResultDetailActivity.this, "Đã xóa kết quả ca thi", Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    if (binding.teacherBtnDeleteSession != null) {
                        binding.teacherBtnDeleteSession.setEnabled(true);
                    }
                    Toast.makeText(TeacherRoomResultDetailActivity.this, "Lỗi khi xóa ca thi (Mã: " + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                if (binding.teacherBtnDeleteSession != null) {
                    binding.teacherBtnDeleteSession.setEnabled(true);
                }
                Toast.makeText(TeacherRoomResultDetailActivity.this, "Lỗi kết nối khi xóa ca thi", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void handleAuthExpired() {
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
    }

    private void handleError(Response<?> response) {
        binding.teacherSwipeRefresh.setRefreshing(false);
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
                    .setTitle("Lỗi kết nối")
                    .setMessage("Mã lỗi: " + response.code() + "\n" + error)
                    .setPositiveButton("Đóng", null)
                    .show();
        }
    }

    private String formatDateTime(String isoString) {
        return DateTimeUtils.formatVietnamDateTime(isoString, "HH:mm - dd/MM/yyyy");
    }

    static class StudentResultItem {
        String studentId;
        String studentName;
        String studentEmail;
        String participantStatus;
        Submission submission;

        String snapshotSubmissionId;
        Double snapshotScore;
        Integer snapshotTotalCorrect;
        Integer snapshotTotalQuestions;
        Integer snapshotViolations;
        String snapshotStartedAt;
        String snapshotSubmittedAt;
        String cheatLogsJsonStr;
        String answersJsonStr;

        Double getScore() {
            if (submission != null && submission.score != null) return submission.score;
            return snapshotScore;
        }

        boolean isSubmitted() {
            return submission != null ? !"IN_PROGRESS".equals(submission.status)
                    : "SUBMITTED".equalsIgnoreCase(participantStatus) || snapshotScore != null;
        }

        String getStartedAt() {
            if (submission != null && submission.startedAt != null) return submission.startedAt;
            return snapshotStartedAt;
        }

        String getSubmittedAt() {
            if (submission != null && submission.submittedAt != null) return submission.submittedAt;
            return snapshotSubmittedAt;
        }
    }

    interface OnItemClickListener {
        void onClick(StudentResultItem item);
    }

    static class StudentResultAdapter extends RecyclerView.Adapter<StudentResultAdapter.VH> {
        private final List<StudentResultItem> list;
        private final OnItemClickListener listener;

        StudentResultAdapter(List<StudentResultItem> list, OnItemClickListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.teacher_item_room_result_student, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            StudentResultItem item = list.get(position);

            holder.tvName.setText(item.studentName);
            holder.tvEmail.setText(item.studentEmail);

            if (item.studentName != null && !item.studentName.isEmpty()) {
                holder.tvAvatar.setText(item.studentName.substring(0, 1).toUpperCase(Locale.US));
            } else {
                holder.tvAvatar.setText("S");
            }

            boolean isSubmitted = item.submission != null || "SUBMITTED".equalsIgnoreCase(item.participantStatus) || item.snapshotScore != null;
            if (isSubmitted) {
                holder.tvStatusBadge.setText("Đã nộp");
                holder.tvStatusBadge.setBackgroundResource(R.drawable.teacher_bg_badge_open);
                holder.tvStatusBadge.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.teacher_badge_open_text));

                double score = item.submission != null && item.submission.score != null ? item.submission.score : (item.snapshotScore != null ? item.snapshotScore : 0.0);
                int correct = item.submission != null && item.submission.totalCorrect != null ? item.submission.totalCorrect : (item.snapshotTotalCorrect != null ? item.snapshotTotalCorrect : 0);
                int totalQ = item.submission != null && item.submission.totalQuestions != null ? item.submission.totalQuestions : (item.snapshotTotalQuestions != null ? item.snapshotTotalQuestions : 0);
                int incorrect = Math.max(0, totalQ - correct);

                holder.llScoreDetails.setVisibility(View.VISIBLE);
                holder.tvScore.setText(score + "đ");
                holder.tvCorrectIncorrect.setText("Đúng: " + correct + " | Sai: " + incorrect);
                holder.tvCheatBadge.setVisibility(View.GONE);
            } else {
                holder.llScoreDetails.setVisibility(View.GONE);
                if ("IN_PROGRESS".equalsIgnoreCase(item.participantStatus)) {
                    holder.tvStatusBadge.setText("Đang làm - chưa nộp");
                    holder.tvStatusBadge.setBackgroundResource(R.drawable.teacher_bg_badge_closed);
                    holder.tvStatusBadge.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.teacher_badge_closed_text));
                } else {
                    holder.tvStatusBadge.setText("Chưa nộp");
                    holder.tvStatusBadge.setBackgroundResource(R.drawable.teacher_bg_badge_draft);
                    holder.tvStatusBadge.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.teacher_badge_draft_text));
                }
            }

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onClick(item);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvAvatar, tvName, tvEmail, tvStatusBadge, tvScore, tvCorrectIncorrect, tvCheatBadge;
            View llScoreDetails;

            VH(@NonNull View itemView) {
                super(itemView);
                tvAvatar = itemView.findViewById(R.id.teacher_tv_student_avatar);
                tvName = itemView.findViewById(R.id.teacher_tv_student_name);
                tvEmail = itemView.findViewById(R.id.teacher_tv_student_email);
                tvStatusBadge = itemView.findViewById(R.id.teacher_tv_status_badge);
                tvScore = itemView.findViewById(R.id.teacher_tv_score);
                tvCorrectIncorrect = itemView.findViewById(R.id.teacher_tv_correct_incorrect);
                tvCheatBadge = itemView.findViewById(R.id.teacher_tv_cheat_badge);
                llScoreDetails = itemView.findViewById(R.id.teacher_ll_score_details);
            }
        }
    }
}
