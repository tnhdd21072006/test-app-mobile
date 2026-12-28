package com.example.azotamini.teacher.teacher;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.auth.LogoutHelper;
import com.example.azotamini.core.model.Exam;
import com.example.azotamini.core.model.ExamRoom;
import com.example.azotamini.core.model.ExamRoomSession;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.core.utils.ListSortHelper;
import com.example.azotamini.core.utils.ListSortHelper.SortDirection;
import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.databinding.TeacherActivityDashboardBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình Bảng điều khiển dành cho Giáo viên (Teacher Dashboard Activity).
 * Quản lý danh sách đề thi (tạo đề thi mới, chỉnh sửa, xóa đề thi),
 * quản lý danh sách phòng thi đã đóng (xem báo cáo kết quả phiên) và tìm kiếm/sắp xếp đề thi.
 */
public class TeacherDashboardActivity extends AppCompatActivity {
    private TeacherActivityDashboardBinding binding;
    private SessionManager sessionManager;
    private SupabaseRestApi api;

    private TeacherExamAdapter adapter;
    private List<Exam> examList = new ArrayList<>();
    private List<Exam> filteredExamList = new ArrayList<>();
    private List<ExamRoom> roomList = new ArrayList<>();

    private RoomSessionAdapter sessionAdapter;
    private List<ExamRoomSession> sessionList = new ArrayList<>();
    private List<ExamRoomSession> filteredSessionList = new ArrayList<>();

    private String examSearchQuery = "";
    private String resultSearchQuery = "";
    private boolean isSyncingSearchInput = false;

    private int currentTab = 0; // 0 = Đề thi, 1 = Phòng thi, 2 = Kết quả
    private com.example.azotamini.core.session.SingleSessionGuard sessionGuard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        
        binding = TeacherActivityDashboardBinding.inflate(getLayoutInflater());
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
        api = RetrofitClient.getInstance(this).getRestApi();
        sessionAdapter = new RoomSessionAdapter(filteredSessionList, session -> openSessionResult(session));

        binding.teacherCardAvatar.setOnClickListener(v -> startActivity(new Intent(this, com.example.azotamini.core.ui.ProfileActivity.class)));
        loadUserProfile();

        binding.teacherBtnLogout.setOnClickListener(v -> confirmLogout());

        adapter = new TeacherExamAdapter(filteredExamList, new TeacherExamAdapter.OnExamClickListener() {
            @Override
            public void onExamClick(Exam exam) {
                Intent intent = new Intent(TeacherDashboardActivity.this, TeacherExamDetailActivity.class);
                intent.putExtra("EXTRA_IS_ROOM_VIEW", false);
                intent.putExtra("EXAM_ID", exam.id);
                intent.putExtra("EXAM_CODE", exam.examCode);
                intent.putExtra("EXAM_TITLE", exam.title);
                intent.putExtra("EXAM_STATUS", exam.status);
                startActivity(intent);
            }

            @Override
            public void onDeleteClick(Exam exam) {
            }

            @Override
            public void onRoomClick(ExamRoom room) {
                Intent intent = new Intent(TeacherDashboardActivity.this, TeacherRoomLobbyActivity.class);
                intent.putExtra("EXTRA_ROOM_ID", room.id);
                intent.putExtra("ROOM_ID", room.id);
                intent.putExtra("EXAM_ID", room.examId);
                intent.putExtra("EXAM_CODE", room.roomCode);
                intent.putExtra("EXAM_TITLE", room.examTitle);
                intent.putExtra("ROOM_NAME", room.roomName != null ? room.roomName : room.examTitle);
                intent.putExtra("EXTRA_ROOM_NAME", room.roomName != null ? room.roomName : room.examTitle);
                intent.putExtra("EXAM_STATUS", room.status);
                intent.putExtra("IS_ROOM_OPEN", room.isRoomOpen());
                intent.putExtra("IS_STARTED", room.isStarted());
                intent.putExtra("DURATION_MINUTES", room.durationMinutes);
                intent.putExtra("SHUFFLE_QUESTIONS", room.shuffleQuestions);
                intent.putExtra("SHUFFLE_OPTIONS", room.shuffleOptions);
                intent.putExtra("ALLOW_VIEW_ANSWERS", room.allowViewAnswers);
                startActivity(intent);
            }
        });

        binding.teacherRvExams.setLayoutManager(new LinearLayoutManager(this));
        binding.teacherRvExams.setAdapter(adapter);

        binding.teacherSwipeRefresh.setOnRefreshListener(() -> {
            if (currentTab == 2) {
                loadSessions();
            } else {
                loadExams();
            }
        });

        binding.btnAddExam.setOnClickListener(v -> startActivity(new Intent(this, TeacherCreateExamActivity.class)));
        binding.btnAddRoom.setOnClickListener(v -> showOpenRoomDialog());
        
        binding.btnQuickExams.setOnClickListener(v -> switchTab(0));
        binding.btnQuickRooms.setOnClickListener(v -> switchTab(1));
        binding.btnQuickResults.setOnClickListener(v -> switchTab(2));

        binding.cardAction.setClickable(false);
        binding.cardAction.setFocusable(false);
        binding.cardAction.setLongClickable(false);
        binding.llSummaryBanner.setClickable(false);
        binding.llSummaryBanner.setFocusable(false);
        binding.llSummaryBanner.setLongClickable(false);
        binding.llStatTotal.setClickable(false);
        binding.llStatTotal.setFocusable(false);
        binding.llStatTotal.setLongClickable(false);
        binding.llStatOpen.setClickable(false);
        binding.llStatOpen.setFocusable(false);
        binding.llStatOpen.setLongClickable(false);
        binding.llStatusBar.setClickable(false);
        binding.llStatusBar.setFocusable(false);
        binding.llStatusBar.setLongClickable(false);

        binding.teacherSortBar.setShowScoreOption(false);
        binding.teacherSortBar.setOnSortChangeListener((field, direction) -> {
            if (currentTab == 2) {
                applySessionSort();
            }
        });
        
        setupSearchBar();
        
        // Seasonal header logic
        binding.ivSeasonalOverlay.setVisibility(com.example.azotamini.core.ui.UiThemeConfig.ENABLE_SEASONAL_HEADER ? android.view.View.VISIBLE : android.view.View.GONE);
        binding.tvGreeting.setText(com.example.azotamini.core.ui.UiThemeConfig.ENABLE_SEASONAL_HEADER ? "Chào mừng mùa lễ hội," : "Xin chào,");

        switchTab(0);
    }
    
    private void switchTab(int tabIndex) {
        currentTab = tabIndex;
        updateUIForTab();
    }

    private void loadUserProfile() {
        String name = sessionManager.getFullName();
        binding.teacherTvName.setText(name != null ? name : "");
        com.example.azotamini.core.utils.AvatarLoader.loadAvatar(
                binding.teacherIvAvatar,
                binding.teacherTvAvatar,
                sessionManager.getAvatarUrl(),
                name
        );

        String userId = sessionManager.getUserId();
        if (userId != null && !userId.isEmpty() && api != null) {
            api.getProfile("eq." + userId).enqueue(new Callback<List<com.example.azotamini.core.model.UserProfile>>() {
                @Override
                public void onResponse(Call<List<com.example.azotamini.core.model.UserProfile>> call, Response<List<com.example.azotamini.core.model.UserProfile>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        com.example.azotamini.core.model.UserProfile profile = response.body().get(0);
                        sessionManager.updateProfileInfo(profile.fullName, profile.avatarUrl);
                        binding.teacherTvName.setText(profile.fullName != null ? profile.fullName : "");
                        com.example.azotamini.core.utils.AvatarLoader.loadAvatar(
                                binding.teacherIvAvatar,
                                binding.teacherTvAvatar,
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

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionGuard != null) sessionGuard.stop();
        sessionGuard = new com.example.azotamini.core.session.SingleSessionGuard(this, sessionManager, deviceLabel -> handleSessionKicked(deviceLabel));
        sessionGuard.start();

        loadUserProfile();
        loadExams();
        if (currentTab == 2) {
            loadSessions();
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

    private void setupSearchBar() {
        binding.etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (isSyncingSearchInput) return;

                String query = s.toString();
                binding.btnClearSearch.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);

                if (currentTab == 0) {
                    examSearchQuery = query;
                    applyExamSearch();
                } else if (currentTab == 2) {
                    resultSearchQuery = query;
                    applyResultSearchAndSort();
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });

        binding.btnClearSearch.setOnClickListener(v -> {
            binding.etSearch.setText("");
            if (currentTab == 0) {
                examSearchQuery = "";
                applyExamSearch();
            } else if (currentTab == 2) {
                resultSearchQuery = "";
                applyResultSearchAndSort();
            }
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
        return normalized.toLowerCase(java.util.Locale.ROOT);
    }

    private void applyExamSearch() {
        filteredExamList.clear();
        String normQuery = normalizeSearchText(examSearchQuery);

        if (normQuery.isEmpty()) {
            filteredExamList.addAll(examList);
        } else {
            for (Exam e : examList) {
                String title = normalizeSearchText(e.title);
                if (title.contains(normQuery)) {
                    filteredExamList.add(e);
                }
            }
        }

        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }

        updateEmptyView();
    }

    private void applyResultSearchAndSort() {
        filteredSessionList.clear();
        String normQuery = normalizeSearchText(resultSearchQuery);

        if (normQuery.isEmpty()) {
            filteredSessionList.addAll(sessionList);
        } else {
            for (ExamRoomSession s : sessionList) {
                String roomName = normalizeSearchText(s.roomName);
                String examTitle = normalizeSearchText(s.examTitle);
                String roomCode = normalizeSearchText(s.roomCode);

                if (roomName.contains(normQuery) || examTitle.contains(normQuery) || roomCode.contains(normQuery)) {
                    filteredSessionList.add(s);
                }
            }
        }

        SortDirection dir = binding.teacherSortBar.getCurrentDirection();
        filteredSessionList.sort((s1, s2) -> {
            Long t1 = DateTimeUtils.parseIsoToEpochMillis(s1.endedAt);
            Long t2 = DateTimeUtils.parseIsoToEpochMillis(s2.endedAt);
            long id1 = 0, id2 = 0;
            try { if (s1.id != null) id1 = Long.parseLong(s1.id); } catch (Exception ignored) {}
            try { if (s2.id != null) id2 = Long.parseLong(s2.id); } catch (Exception ignored) {}
            return ListSortHelper.compareNullableLong(t1, t2, dir, id1, id2);
        });

        if (sessionAdapter != null) {
            sessionAdapter.notifyDataSetChanged();
        }

        updateEmptyView();
    }

    private void loadExams() {
        binding.teacherSwipeRefresh.setRefreshing(true);
        String userId = sessionManager.getUserId();

        RetrofitClient.getInstance(this).getRestApi().getExamsByTeacher("eq." + userId).enqueue(new Callback<List<Exam>>() {
            @Override
            public void onResponse(Call<List<Exam>> call, Response<List<Exam>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    examList.clear();
                    examList.addAll(response.body());
                    applyExamSearch();
                    loadRooms();
                } else {
                    binding.teacherSwipeRefresh.setRefreshing(false);
                    if (response.code() == 401) {
                        sessionManager.clearSession();
                        Toast.makeText(TeacherDashboardActivity.this, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.", Toast.LENGTH_LONG).show();
                        try {
                            Intent intent = new Intent(TeacherDashboardActivity.this, Class.forName("com.example.azotamini.core.auth.LoginActivity"));
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        } catch (ClassNotFoundException e) {
                            e.printStackTrace();
                        }
                    } else {
                        Toast.makeText(TeacherDashboardActivity.this, "Lỗi khi tải danh sách: " + response.code(), Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<List<Exam>> call, Throwable t) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                Toast.makeText(TeacherDashboardActivity.this, "Lỗi tải danh sách đề thi", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadRooms() {
        String userId = sessionManager.getUserId();

        api.getExamRoomsByTeacher("eq." + userId, "created_at.desc").enqueue(new Callback<List<ExamRoom>>() {
            @Override
            public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    roomList.clear();
                    roomList.addAll(response.body());

                    for (ExamRoom r : roomList) {
                        for (Exam e : examList) {
                            if (e.id != null && e.id.equals(r.examId)) {
                                r.examTitle = e.title;
                                break;
                            }
                        }
                    }

                    adapter.setRooms(roomList);
                    updateStats();
                    updateEmptyView();
                } else {
                    if (response.code() == 401) {
                        sessionManager.clearSession();
                        Toast.makeText(TeacherDashboardActivity.this, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.", Toast.LENGTH_LONG).show();
                        try {
                            Intent intent = new Intent(TeacherDashboardActivity.this, Class.forName("com.example.azotamini.core.auth.LoginActivity"));
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        } catch (ClassNotFoundException e) {
                            e.printStackTrace();
                        }
                    } else {
                        Toast.makeText(TeacherDashboardActivity.this, "Lỗi khi tải phòng thi: " + response.code(), Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                Toast.makeText(TeacherDashboardActivity.this, "Lỗi tải danh sách phòng thi", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadSessions() {
        binding.teacherSwipeRefresh.setRefreshing(true);
        String userId = sessionManager.getUserId();

        api.getExamRoomSessions("eq." + userId, "ended_at.desc").enqueue(new Callback<List<ExamRoomSession>>() {
            @Override
            public void onResponse(Call<List<ExamRoomSession>> call, Response<List<ExamRoomSession>> response) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                if (response.isSuccessful() && response.body() != null) {
                    sessionList.clear();
                    sessionList.addAll(response.body());
                    applyResultSearchAndSort();
                } else {
                    if (response.code() == 401) {
                        sessionManager.clearSession();
                        Toast.makeText(TeacherDashboardActivity.this, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.", Toast.LENGTH_LONG).show();
                        try {
                            Intent intent = new Intent(TeacherDashboardActivity.this, Class.forName("com.example.azotamini.core.auth.LoginActivity"));
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        } catch (ClassNotFoundException e) {
                            e.printStackTrace();
                        }
                    } else {
                        Toast.makeText(TeacherDashboardActivity.this, "Lỗi khi tải kết quả phòng thi: " + response.code(), Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoomSession>> call, Throwable t) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                Toast.makeText(TeacherDashboardActivity.this, "Lỗi tải kết quả phòng thi", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applySessionSort() {
        applyResultSearchAndSort();
    }

    private void openSessionResult(ExamRoomSession s) {
        Intent intent = new Intent(this, TeacherRoomResultDetailActivity.class);
        intent.putExtra("SESSION_ID", s.id);
        intent.putExtra("session_id", s.id);
        intent.putExtra("EXAM_ID", s.examId);
        intent.putExtra("exam_id", s.examId);
        intent.putExtra("EXAM_TITLE", s.examTitle);
        intent.putExtra("exam_title", s.examTitle);
        intent.putExtra("ROOM_NAME", s.roomName != null ? s.roomName : s.examTitle);
        intent.putExtra("EXTRA_ROOM_NAME", s.roomName != null ? s.roomName : s.examTitle);
        intent.putExtra("ROOM_CODE", s.roomCode);
        intent.putExtra("room_code", s.roomCode);
        intent.putExtra("ENDED_AT", s.endedAt);
        intent.putExtra("ended_at", s.endedAt);
        startActivity(intent);
    }

    private void updateUIForTab() {
        binding.cardQuickExams.setStrokeWidth(0);
        binding.cardQuickRooms.setStrokeWidth(0);
        binding.cardQuickResults.setStrokeWidth(0);
        binding.tvQuickExams.setTypeface(null, android.graphics.Typeface.NORMAL);
        binding.tvQuickRooms.setTypeface(null, android.graphics.Typeface.NORMAL);
        binding.tvQuickResults.setTypeface(null, android.graphics.Typeface.NORMAL);
        binding.tvQuickExams.setTextColor(android.graphics.Color.parseColor("#475569"));
        binding.tvQuickRooms.setTextColor(android.graphics.Color.parseColor("#475569"));
        binding.tvQuickResults.setTextColor(android.graphics.Color.parseColor("#475569"));

        int strokePx = (int) (1.5f * getResources().getDisplayMetrics().density);

        if (currentTab == 0) {
            binding.tvListTitle.setText("Danh sách đề thi");
            binding.llExamActions.setVisibility(View.VISIBLE);
            binding.btnAddRoom.setVisibility(View.GONE);
            binding.teacherSortBar.setVisibility(View.GONE);

            binding.layoutSearchBar.setVisibility(View.VISIBLE);
            binding.etSearch.setHint("Tìm kiếm đề thi...");
            isSyncingSearchInput = true;
            binding.etSearch.setText(examSearchQuery);
            binding.btnClearSearch.setVisibility(examSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
            isSyncingSearchInput = false;

            binding.cardQuickExams.setStrokeWidth(strokePx);
            binding.cardQuickExams.setStrokeColor(android.graphics.Color.parseColor("#263F9E"));
            binding.tvQuickExams.setTextColor(android.graphics.Color.parseColor("#263F9E"));
            binding.tvQuickExams.setTypeface(null, android.graphics.Typeface.BOLD);

            binding.teacherRvExams.setAdapter(adapter);
            adapter.setRoomTab(false);
            applyExamSearch();
        } else if (currentTab == 1) {
            hideKeyboard();
            binding.tvListTitle.setText("Danh sách phòng thi");
            binding.llExamActions.setVisibility(View.GONE);
            binding.btnAddRoom.setVisibility(View.VISIBLE);
            binding.teacherSortBar.setVisibility(View.GONE);

            binding.layoutSearchBar.setVisibility(View.GONE);

            binding.cardQuickRooms.setStrokeWidth(strokePx);
            binding.cardQuickRooms.setStrokeColor(android.graphics.Color.parseColor("#15803D"));
            binding.tvQuickRooms.setTextColor(android.graphics.Color.parseColor("#15803D"));
            binding.tvQuickRooms.setTypeface(null, android.graphics.Typeface.BOLD);

            binding.teacherRvExams.setAdapter(adapter);
            adapter.setRoomTab(true);
            adapter.setRooms(roomList);
            updateEmptyView();
        } else {
            binding.tvListTitle.setText("Kết quả ca thi");
            binding.llExamActions.setVisibility(View.GONE);
            binding.btnAddRoom.setVisibility(View.GONE);
            binding.teacherSortBar.setVisibility(View.VISIBLE);

            binding.layoutSearchBar.setVisibility(View.VISIBLE);
            binding.etSearch.setHint("Tìm tên phòng, đề hoặc mã...");
            isSyncingSearchInput = true;
            binding.etSearch.setText(resultSearchQuery);
            binding.btnClearSearch.setVisibility(resultSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
            isSyncingSearchInput = false;

            binding.cardQuickResults.setStrokeWidth(strokePx);
            binding.cardQuickResults.setStrokeColor(android.graphics.Color.parseColor("#7C3AED"));
            binding.tvQuickResults.setTextColor(android.graphics.Color.parseColor("#7C3AED"));
            binding.tvQuickResults.setTypeface(null, android.graphics.Typeface.BOLD);

            binding.teacherRvExams.setAdapter(sessionAdapter);
            applyResultSearchAndSort();
            loadSessions();
        }
    }

    private void updateEmptyView() {
        if (binding.teacherLlEmpty != null) {
            if (currentTab == 0) {
                boolean isEmpty = filteredExamList.isEmpty();
                binding.teacherLlEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
                if (!examList.isEmpty() && isEmpty && !examSearchQuery.trim().isEmpty()) {
                    binding.teacherTvEmptyTitle.setText("Không tìm thấy đề thi phù hợp");
                    binding.teacherTvEmptySubtitle.setText("Thử tìm kiếm với từ khóa khác");
                } else {
                    binding.teacherTvEmptyTitle.setText("Chưa có đề thi nào");
                    binding.teacherTvEmptySubtitle.setText("Bấm '+ Thêm đề' ở góc trên để tạo đề thi đầu tiên");
                }
            } else if (currentTab == 1) {
                binding.teacherLlEmpty.setVisibility(roomList.isEmpty() ? View.VISIBLE : View.GONE);
                binding.teacherTvEmptyTitle.setText("Chưa có phòng thi nào");
                binding.teacherTvEmptySubtitle.setText("Bấm '+ Thêm phòng' ở góc trên để tạo phòng mới");
            } else {
                boolean isEmpty = filteredSessionList.isEmpty();
                binding.teacherLlEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
                if (!sessionList.isEmpty() && isEmpty && !resultSearchQuery.trim().isEmpty()) {
                    binding.teacherTvEmptyTitle.setText("Không tìm thấy kết quả phù hợp");
                    binding.teacherTvEmptySubtitle.setText("Thử tìm kiếm với từ khóa khác");
                } else {
                    binding.teacherTvEmptyTitle.setText("Chưa có kết quả phòng thi nào");
                    binding.teacherTvEmptySubtitle.setText("Kết quả sẽ xuất hiện sau khi bạn kết thúc phòng thi");
                }
            }
        }
    }

    private void updateStats() {
        binding.teacherTvStatTotal.setText(String.valueOf(examList.size()));

        int openCount = 0;
        for (ExamRoom r : roomList) {
            if (r.isRoomOpen()) {
                openCount++;
            }
        }
        binding.teacherTvStatOpen.setText(String.valueOf(openCount));
        
        if (openCount > 0) {
            binding.llStatusBar.setBackgroundResource(com.example.azotamini.core.R.drawable.bg_status_mint);
            binding.tvStatusText.setText(openCount + " phòng thi đang mở");
        } else {
            binding.llStatusBar.setBackgroundResource(com.example.azotamini.core.R.drawable.bg_status_neutral);
            binding.tvStatusText.setText("Chưa có phòng thi nào đang mở");
        }
    }

    private String generateRandomCode() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder();
        java.util.Random random = new java.util.Random();
        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    private void confirmLogout() {
        LogoutHelper.showLogoutDialog(this, sessionManager, sessionGuard);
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
                        Intent intent = new Intent(TeacherDashboardActivity.this, clazz);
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

    private void showOpenRoomDialog() {
        if (examList == null || examList.isEmpty()) {
            Toast.makeText(this, "Bạn chưa có đề thi nào", Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = getLayoutInflater().inflate(R.layout.teacher_dialog_open_room, null);
        EditText etRoomName = dialogView.findViewById(R.id.teacher_et_room_name);
        AutoCompleteTextView actvExam = dialogView.findViewById(R.id.teacher_actv_exam);
        SwitchMaterial swShuffleQ = dialogView.findViewById(R.id.teacher_sw_shuffle_q);
        SwitchMaterial swShuffleO = dialogView.findViewById(R.id.teacher_sw_shuffle_o);

        String[] examTitles = new String[examList.size()];
        for (int i = 0; i < examList.size(); i++) examTitles[i] = examList.get(i).title;

        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, examTitles);
        actvExam.setAdapter(adapter);

        final Exam[] selectedExam = new Exam[1];
        actvExam.setOnItemClickListener((parent, view, position, id) -> selectedExam[0] = examList.get(position));

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Mở phòng", null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String roomName = etRoomName != null ? etRoomName.getText().toString().trim() : "";
            if (roomName.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập tên phòng thi", Toast.LENGTH_SHORT).show();
                if (etRoomName != null) etRoomName.setError("Vui lòng nhập tên phòng thi");
                return;
            }

            if (selectedExam[0] == null) {
                Toast.makeText(this, "Vui lòng chọn đề thi", Toast.LENGTH_SHORT).show();
                return;
            }

            validateAndOpenRoom(dialog, selectedExam[0], roomName, swShuffleQ.isChecked(), swShuffleO.isChecked());
        });
    }

    private void validateAndOpenRoom(AlertDialog dialog, Exam exam, String roomName, boolean shuffleQ, boolean shuffleO) {
        if (exam.id == null || exam.id.trim().isEmpty()) {
            Toast.makeText(this, "Thiếu ID đề thi", Toast.LENGTH_SHORT).show();
            return;
        }
        android.widget.Button openButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (openButton != null) {
            openButton.setEnabled(false);
            openButton.setText("Đang kiểm tra...");
        }
        api.getQuestionsWithOptions("eq." + exam.id).enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    resetOpenRoomButton(openButton);
                    Toast.makeText(TeacherDashboardActivity.this, "Không thể kiểm tra câu hỏi của đề thi. Vui lòng thử lại.", Toast.LENGTH_SHORT).show();
                    return;
                }
                String validationError = ExamValidation.validateForRoom(response.body());
                if (validationError != null) {
                    resetOpenRoomButton(openButton);
                    new MaterialAlertDialogBuilder(TeacherDashboardActivity.this)
                            .setTitle("Chưa thể mở phòng thi")
                            .setMessage(validationError + ". Vui lòng vào chi tiết đề thi để bổ sung trước khi mở phòng.")
                            .setPositiveButton("Đóng", null)
                            .show();
                    return;
                }
                dialog.dismiss();
                openRoom(exam, roomName, shuffleQ, shuffleO, generateRandomCode(), 0);
            }

            @Override
            public void onFailure(Call<List<Question>> call, Throwable t) {
                if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                resetOpenRoomButton(openButton);
                Toast.makeText(TeacherDashboardActivity.this, "Lỗi mạng khi kiểm tra đề thi", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void resetOpenRoomButton(android.widget.Button openButton) {
        if (openButton != null) {
            openButton.setEnabled(true);
            openButton.setText("Mở phòng");
        }
    }

    private void openRoom(Exam exam, String roomName, boolean shuffleQ, boolean shuffleO, String newRoomCode, int retryCount) {
        if (retryCount >= 5) {
            binding.teacherSwipeRefresh.setRefreshing(false);
            Toast.makeText(TeacherDashboardActivity.this, "Không thể sinh mã phòng không trùng lặp, vui lòng thử lại", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.teacherSwipeRefresh.setRefreshing(true);

        Map<String, Object> roomData = new HashMap<>();
        try {
            roomData.put("exam_id", Long.parseLong(exam.id));
        } catch (Exception e) {
            roomData.put("exam_id", exam.id);
        }
        roomData.put("teacher_id", sessionManager.getUserId());
        roomData.put("room_name", roomName);
        roomData.put("room_code", newRoomCode);
        roomData.put("duration_minutes", exam.durationMinutes > 0 ? exam.durationMinutes : 15);
        roomData.put("shuffle_questions", shuffleQ);
        roomData.put("shuffle_options", shuffleO);
        roomData.put("allow_view_answers", exam.allowViewAnswers);
        roomData.put("is_room_open", true);
        roomData.put("is_started", false);
        roomData.put("status", "WAITING");

        api.createExamRoom("return=representation", roomData).enqueue(new Callback<List<ExamRoom>>() {
            @Override
            public void onResponse(Call<List<ExamRoom>> call, Response<List<ExamRoom>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    Toast.makeText(TeacherDashboardActivity.this, "Đã mở phòng thi", Toast.LENGTH_SHORT).show();
                    ExamRoom createdRoom = response.body().get(0);
                    loadRooms();

                    Intent intent = new Intent(TeacherDashboardActivity.this, TeacherRoomLobbyActivity.class);
                    intent.putExtra("EXTRA_ROOM_ID", createdRoom.id);
                    intent.putExtra("ROOM_ID", createdRoom.id);
                    intent.putExtra("EXAM_ID", createdRoom.examId);
                    intent.putExtra("EXAM_CODE", createdRoom.roomCode);
                    intent.putExtra("EXAM_TITLE", exam.title);
                    intent.putExtra("ROOM_NAME", createdRoom.roomName != null ? createdRoom.roomName : roomName);
                    intent.putExtra("EXTRA_ROOM_NAME", createdRoom.roomName != null ? createdRoom.roomName : roomName);
                    intent.putExtra("EXAM_STATUS", createdRoom.status);
                    intent.putExtra("IS_ROOM_OPEN", createdRoom.isRoomOpen());
                    intent.putExtra("IS_STARTED", createdRoom.isStarted());
                    intent.putExtra("DURATION_MINUTES", createdRoom.durationMinutes);
                    intent.putExtra("SHUFFLE_QUESTIONS", createdRoom.shuffleQuestions);
                    intent.putExtra("SHUFFLE_OPTIONS", createdRoom.shuffleOptions);
                    intent.putExtra("ALLOW_VIEW_ANSWERS", createdRoom.allowViewAnswers);
                    startActivity(intent);
                } else {
                    if (response.code() == 409) {
                        openRoom(exam, roomName, shuffleQ, shuffleO, generateRandomCode(), retryCount + 1);
                        return;
                    }

                    binding.teacherSwipeRefresh.setRefreshing(false);
                    String errorBody = "";
                    try {
                        if (response.errorBody() != null) {
                            errorBody = response.errorBody().string();
                        }
                    } catch (Exception ignored) {}

                    new MaterialAlertDialogBuilder(TeacherDashboardActivity.this)
                        .setTitle("Lỗi khi mở phòng thi")
                        .setMessage("Mã lỗi: " + response.code() + "\n" + errorBody)
                        .setPositiveButton("Đóng", null)
                        .show();
                }
            }

            @Override
            public void onFailure(Call<List<ExamRoom>> call, Throwable t) {
                binding.teacherSwipeRefresh.setRefreshing(false);
                Toast.makeText(TeacherDashboardActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    static class RoomSessionAdapter extends RecyclerView.Adapter<RoomSessionAdapter.VH> {
        private final List<ExamRoomSession> list;
        private final OnSessionClickListener listener;

        interface OnSessionClickListener {
            void onClick(ExamRoomSession session);
        }

        RoomSessionAdapter(List<ExamRoomSession> list, OnSessionClickListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.teacher_item_room_result, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ExamRoomSession s = list.get(position);
            String roomName = (s.roomName != null && !s.roomName.trim().isEmpty()) ? s.roomName : (s.examTitle != null ? s.examTitle : "Phòng thi");
            holder.tvTitle.setText(roomName);

            if (s.roomName != null && !s.roomName.trim().isEmpty() && s.examTitle != null) {
                holder.tvSubtitle.setText("Đề: " + s.examTitle);
                holder.tvSubtitle.setVisibility(View.VISIBLE);
            } else {
                holder.tvSubtitle.setVisibility(View.GONE);
            }

            holder.tvCode.setText(s.roomCode != null ? s.roomCode : "");
            holder.tvTime.setText("Kết thúc: " + formatDateTime(s.endedAt));

            int unsubmitted = Math.max(0, s.totalParticipants - s.totalSubmitted);
            holder.tvParticipants.setText("TG: " + s.totalParticipants + " · Nộp: " + s.totalSubmitted + " · Chưa: " + unsubmitted);
            if (holder.tvSubmitted != null) holder.tvSubmitted.setVisibility(View.GONE);
            if (holder.tvUnsubmitted != null) holder.tvUnsubmitted.setVisibility(View.GONE);

            if (s.avgScore != null) {
                holder.tvAvg.setText("TB: " + String.format(java.util.Locale.US, "%.1f", s.avgScore));
            } else {
                holder.tvAvg.setText("TB: --");
            }

            holder.tvViolations.setVisibility(View.GONE);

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
            TextView tvTitle, tvSubtitle, tvCode, tvTime, tvParticipants, tvSubmitted, tvUnsubmitted, tvAvg, tvViolations;

            VH(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.teacher_tv_result_title);
                tvSubtitle = itemView.findViewById(R.id.teacher_tv_result_subtitle);
                tvCode = itemView.findViewById(R.id.teacher_tv_result_code);
                tvTime = itemView.findViewById(R.id.teacher_tv_result_time);
                tvParticipants = itemView.findViewById(R.id.teacher_tv_result_participants);
                tvSubmitted = itemView.findViewById(R.id.teacher_tv_result_submitted);
                tvUnsubmitted = itemView.findViewById(R.id.teacher_tv_result_unsubmitted);
                tvAvg = itemView.findViewById(R.id.teacher_tv_result_avg);
                tvViolations = itemView.findViewById(R.id.teacher_tv_result_violations);
            }
        }
    }
}
