package com.example.azotamini.teacher.teacher;

import androidx.appcompat.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.azotamini.core.model.Exam;
import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.databinding.TeacherActivityExamDetailBinding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TeacherExamDetailActivity extends AppCompatActivity {
    private TeacherActivityExamDetailBinding binding;
    private SessionManager sessionManager;
    private String examId;
    private String examCode;
    private String examStatus;
    private boolean isRoomView;
    private Exam currentExam;
    private List<Question> questionList = new ArrayList<>();
    private TeacherQuestionAdapter adapter;
    private SupabaseRestApi api;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = TeacherActivityExamDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        examId = getIntent().getStringExtra("EXAM_ID");
        examCode = getIntent().getStringExtra("EXAM_CODE");
        examStatus = getIntent().getStringExtra("EXAM_STATUS");
        isRoomView = getIntent().getBooleanExtra("EXTRA_IS_ROOM_VIEW", false);
        String title = getIntent().getStringExtra("EXAM_TITLE");

        sessionManager = new SessionManager(this);
        api = RetrofitClient.getInstance(this).getRestApi();

        setSupportActionBar(binding.teacherToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(title);
        }
        binding.teacherToolbar.setNavigationOnClickListener(v -> finish());

        binding.teacherTvDetailTitle.setText(title);
        binding.teacherTvExamCode.setText(examCode);

        adapter = new TeacherQuestionAdapter(questionList, !isRoomView, new TeacherQuestionAdapter.OnQuestionActionListener() {
            @Override
            public void onEditClick(Question question) {
                showEditQuestionDialog(question);
            }

            @Override
            public void onDeleteClick(Question question) {
                deleteQuestion(question);
            }
        });
        binding.teacherRvQuestions.setLayoutManager(new LinearLayoutManager(this));
        binding.teacherRvQuestions.setAdapter(adapter);

        binding.teacherBtnCopy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Mã phòng", examCode);
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Đã copy mã: " + examCode, Toast.LENGTH_SHORT).show();
        });

        binding.teacherBtnShare.setOnClickListener(v -> {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Tham gia phòng thi: " + title + "\nMã phòng: " + examCode);
            startActivity(Intent.createChooser(shareIntent, "Chia sẻ mã phòng"));
        });

        binding.teacherBtnStatus.setOnClickListener(v -> changeExamStatus());
        
        binding.teacherBtnReport.setOnClickListener(v -> {
            Intent intent = new Intent(this, TeacherExamReportActivity.class);
            intent.putExtra("EXAM_ID", examId);
            intent.putExtra("EXAM_TITLE", title);
            startActivity(intent);
        });

        binding.teacherFabImportPdf.setOnClickListener(v -> {
            Intent intent = new Intent(this, TeacherImportPdfActivity.class);
            intent.putExtra("EXAM_ID", examId);
            intent.putExtra("START_ORDER_INDEX", questionList.size());
            startActivity(intent);
        });

        binding.teacherFabAddQ.setOnClickListener(v -> {
            showAddQuestionDialog();
        });

        binding.teacherBtnEditExam.setOnClickListener(v -> {
            showEditExamDialog();
        });

        binding.teacherBtnDeleteExam.setOnClickListener(v -> confirmDeleteExam());

        binding.teacherTvErrorQ.setOnClickListener(v -> {
            binding.teacherTvErrorQ.setVisibility(View.GONE);
            binding.teacherPbLoading.setVisibility(View.VISIBLE);
            loadQuestions();
        });

        updateUIBasedOnStatus();
    }

    private void updateUIBasedOnStatus() {
        if (isRoomView) {
            binding.teacherBtnEditExam.setVisibility(View.GONE);
            binding.teacherLlExamDetails.setVisibility(View.GONE);
            
            binding.teacherLlExamCodeContainer.setVisibility(View.VISIBLE);
            binding.teacherLlRoomActions.setVisibility(View.VISIBLE);
            binding.teacherLlShuffleConfig.setVisibility(View.VISIBLE);
            binding.teacherFabImportPdf.setVisibility(View.GONE);
            binding.teacherFabAddQ.setVisibility(View.GONE);

            if ("OPEN".equals(examStatus)) {
                binding.teacherBtnStatus.setText("Đóng phòng thi");
                binding.teacherBtnStatus.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this, com.example.azotamini.core.R.color.core_error));
                binding.teacherTvStatusBadge.setBackgroundResource(R.drawable.teacher_bg_badge_open);
                binding.teacherTvStatusBadge.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.teacher_badge_open_text));
                binding.teacherTvStatusBadge.setText("Đang mở");
                binding.teacherTvStatusBadge.setVisibility(View.VISIBLE);
            } else {
                binding.teacherBtnStatus.setText("Mở phòng thi");
                binding.teacherBtnStatus.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this, com.example.azotamini.core.R.color.core_primary));
                binding.teacherTvStatusBadge.setBackgroundResource(R.drawable.teacher_bg_badge_closed);
                binding.teacherTvStatusBadge.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.teacher_badge_closed_text));
                binding.teacherTvStatusBadge.setText("Đã đóng");
                binding.teacherTvStatusBadge.setVisibility(View.VISIBLE);
            }
        } else {
            // Chế độ Quản lý đề
            binding.teacherBtnEditExam.setVisibility(View.VISIBLE);
            binding.teacherLlExamDetails.setVisibility(View.VISIBLE);
            
            binding.teacherTvStatusBadge.setVisibility(View.GONE);
            binding.teacherLlExamCodeContainer.setVisibility(View.GONE);
            binding.teacherLlRoomActions.setVisibility(View.GONE);
            binding.teacherLlShuffleConfig.setVisibility(View.GONE);
            
            binding.teacherFabImportPdf.setVisibility(View.VISIBLE);
            binding.teacherFabAddQ.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadExamDetails();
        loadQuestions();
    }

    private void loadExamDetails() {
        api.getExamByCode("eq." + examCode).enqueue(new Callback<List<Exam>>() {
            @Override
            public void onResponse(Call<List<Exam>> call, Response<List<Exam>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    currentExam = response.body().get(0);
                    binding.teacherSwShuffleQ.setChecked(currentExam.shuffleQuestions);
                    binding.teacherSwShuffleO.setChecked(currentExam.shuffleOptions);
                    
                    binding.teacherSwShuffleQ.setOnCheckedChangeListener((buttonView, isChecked) -> updateExamConfig());
                    binding.teacherSwShuffleO.setOnCheckedChangeListener((buttonView, isChecked) -> updateExamConfig());
                    
                    updateExamStatsUI();
                }
            }
            @Override
            public void onFailure(Call<List<Exam>> call, Throwable t) {}
        });
    }

    private void updateExamConfig() {
        if (currentExam == null) return;
        Exam update = new Exam();
        update.shuffleQuestions = binding.teacherSwShuffleQ.isChecked();
        update.shuffleOptions = binding.teacherSwShuffleO.isChecked();
        update.durationMinutes = currentExam.durationMinutes > 0 ? currentExam.durationMinutes : 15;
        update.allowViewAnswers = currentExam.allowViewAnswers;
        
        api.updateExam("return=representation", "eq." + examId, update).enqueue(new Callback<List<Exam>>() {
            @Override
            public void onResponse(Call<List<Exam>> call, Response<List<Exam>> response) {
                if (!response.isSuccessful()) {
                    Toast.makeText(TeacherExamDetailActivity.this, "Lỗi cập nhật cấu hình", Toast.LENGTH_SHORT).show();
                }
            }
            @Override
            public void onFailure(Call<List<Exam>> call, Throwable t) {
                Toast.makeText(TeacherExamDetailActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadQuestions() {
        api.getQuestionsWithOptions("eq." + examId).enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Question> fetchedQuestions = response.body();
                    
                    // Gom nhóm options nghiêm ngặt bằng Map
                    java.util.Map<String, List<Option>> optionsMap = new java.util.HashMap<>();
                    for (Question q : fetchedQuestions) {
                        if (q.options != null) {
                            for (Option o : q.options) {
                                if (o.questionId != null) {
                                    if (!optionsMap.containsKey(o.questionId)) {
                                        optionsMap.put(o.questionId, new java.util.ArrayList<>());
                                    }
                                    optionsMap.get(o.questionId).add(o);
                                }
                            }
                        }
                    }
                    
                    questionList.clear();
                    for (Question q : fetchedQuestions) {
                        // Chỉ hiển thị options lấy đúng từ map.get(question.getId())
                        List<Option> mappedOptions = optionsMap.get(q.id);
                        q.options = mappedOptions != null ? mappedOptions : new java.util.ArrayList<>();
                        questionList.add(q);
                    }
                    
                    adapter.notifyDataSetChanged();
                    
                    binding.teacherPbLoading.setVisibility(View.GONE);
                    if (questionList.isEmpty()) {
                        binding.teacherTvEmptyQ.setVisibility(View.VISIBLE);
                    } else {
                        binding.teacherTvEmptyQ.setVisibility(View.GONE);
                    }
                    updateExamStatsUI();
                }
            }

            @Override
            public void onFailure(Call<List<Question>> call, Throwable t) {
                binding.teacherPbLoading.setVisibility(View.GONE);
                binding.teacherTvErrorQ.setVisibility(View.VISIBLE);
                Toast.makeText(TeacherExamDetailActivity.this, "Lỗi tải câu hỏi", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateExamStatsUI() {
        if (currentExam != null && !isRoomView) {
            String stats = questionList.size() + " câu • " + currentExam.durationMinutes + " phút";
            binding.teacherTvExamStats.setText(stats);
            if (currentExam.description != null && !currentExam.description.trim().isEmpty()) {
                binding.teacherTvExamDesc.setText(currentExam.description);
                binding.teacherTvExamDesc.setVisibility(View.VISIBLE);
            } else {
                binding.teacherTvExamDesc.setVisibility(View.GONE);
            }
        }
    }

    private void changeExamStatus() {
        if (questionList.isEmpty()) {
            Toast.makeText(this, "Đề thi phải có ít nhất 1 câu hỏi để mở phòng thi", Toast.LENGTH_SHORT).show();
            return;
        }
        for (Question q : questionList) {
            if (q.options == null || q.options.size() < 2) {
                Toast.makeText(this, "Câu hỏi phải có ít nhất 2 đáp án", Toast.LENGTH_SHORT).show();
                return;
            }
            int correctCount = 0;
            for (Option o : q.options) {
                if (o.isCorrect != null && o.isCorrect) correctCount++;
            }
            if (correctCount != 1) {
                Toast.makeText(this, "Mỗi câu hỏi phải có đúng 1 đáp án đúng", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        showOpenRoomDialog();
    }

    private void showOpenRoomDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.teacher_dialog_open_room, null);
        EditText etRoomName = dialogView.findViewById(R.id.teacher_et_room_name);
        AutoCompleteTextView actvExam = dialogView.findViewById(R.id.teacher_actv_exam);
        com.google.android.material.switchmaterial.SwitchMaterial swShuffleQ = dialogView.findViewById(R.id.teacher_sw_shuffle_q);
        com.google.android.material.switchmaterial.SwitchMaterial swShuffleO = dialogView.findViewById(R.id.teacher_sw_shuffle_o);

        if (actvExam != null && actvExam.getParent() != null) {
            View parent = (View) actvExam.getParent();
            if (parent.getParent() instanceof View) {
                ((View) parent.getParent()).setVisibility(View.GONE);
            } else {
                parent.setVisibility(View.GONE);
            }
        }

        if (currentExam != null) {
            if (swShuffleQ != null) swShuffleQ.setChecked(currentExam.shuffleQuestions);
            if (swShuffleO != null) swShuffleO.setChecked(currentExam.shuffleOptions);
        }

        AlertDialog dialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Mở phòng thi mới")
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

            dialog.dismiss();
            String newRoomCode = generateRandomCode();
            openRoom(roomName, swShuffleQ != null && swShuffleQ.isChecked(), swShuffleO != null && swShuffleO.isChecked(), newRoomCode, 0);
        });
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

    private void openRoom(String roomName, boolean shuffleQ, boolean shuffleO, String newRoomCode, int retryCount) {
        if (retryCount >= 5) {
            Toast.makeText(this, "Không thể sinh mã phòng không trùng lặp, vui lòng thử lại", Toast.LENGTH_SHORT).show();
            return;
        }

        com.example.azotamini.core.session.SessionManager sessionManager = new com.example.azotamini.core.session.SessionManager(this);

        java.util.Map<String, Object> roomData = new java.util.HashMap<>();
        try {
            roomData.put("exam_id", Long.parseLong(examId));
        } catch (Exception e) {
            roomData.put("exam_id", examId);
        }
        roomData.put("teacher_id", sessionManager.getUserId());
        roomData.put("room_name", roomName);
        roomData.put("room_code", newRoomCode);
        roomData.put("duration_minutes", (currentExam != null && currentExam.durationMinutes > 0) ? currentExam.durationMinutes : 15);
        roomData.put("shuffle_questions", shuffleQ);
        roomData.put("shuffle_options", shuffleO);
        roomData.put("allow_view_answers", currentExam != null && currentExam.allowViewAnswers);
        roomData.put("is_room_open", true);
        roomData.put("is_started", false);
        roomData.put("status", "WAITING");

        api.createExamRoom("return=representation", roomData).enqueue(new Callback<List<com.example.azotamini.core.model.ExamRoom>>() {
            @Override
            public void onResponse(Call<List<com.example.azotamini.core.model.ExamRoom>> call, Response<List<com.example.azotamini.core.model.ExamRoom>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    Toast.makeText(TeacherExamDetailActivity.this, "Đã mở phòng thi", Toast.LENGTH_SHORT).show();
                    com.example.azotamini.core.model.ExamRoom createdRoom = response.body().get(0);

                    Intent intent = new Intent(TeacherExamDetailActivity.this, TeacherRoomLobbyActivity.class);
                    intent.putExtra("EXTRA_ROOM_ID", createdRoom.id);
                    intent.putExtra("ROOM_ID", createdRoom.id);
                    intent.putExtra("EXAM_ID", createdRoom.examId);
                    intent.putExtra("EXAM_CODE", createdRoom.roomCode);
                    intent.putExtra("EXAM_TITLE", currentExam != null ? currentExam.title : "");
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
                        openRoom(roomName, shuffleQ, shuffleO, generateRandomCode(), retryCount + 1);
                        return;
                    }

                    String errorBody = "";
                    try {
                        if (response.errorBody() != null) {
                            errorBody = response.errorBody().string();
                        }
                    } catch (Exception ignored) {}

                    new MaterialAlertDialogBuilder(TeacherExamDetailActivity.this)
                        .setTitle("Lỗi khi mở phòng thi")
                        .setMessage("Mã lỗi: " + response.code() + "\n" + errorBody)
                        .setPositiveButton("Đóng", null)
                        .show();
                }
            }

            @Override
            public void onFailure(Call<List<com.example.azotamini.core.model.ExamRoom>> call, Throwable t) {
                Toast.makeText(TeacherExamDetailActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmDeleteExam() {
        if (examId == null || examId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy ID đề thi", Toast.LENGTH_SHORT).show();
            return;
        }

        String title = (currentExam != null && currentExam.title != null) ? currentExam.title : getIntent().getStringExtra("EXAM_TITLE");
        if (title == null) title = "";

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Xóa đề thi")
                .setMessage("Bạn có chắc muốn xóa vĩnh viễn đề \"" + title + "\"? Câu hỏi, đáp án và phòng thi của đề sẽ bị xóa khỏi hệ thống, nhưng kết quả và chi tiết từng câu đã làm của sinh viên vẫn được giữ lại.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", (d, which) -> {
                    if (binding.teacherBtnDeleteExam != null) {
                        binding.teacherBtnDeleteExam.setEnabled(false);
                    }
                    startSafeExamDeletion();
                })
                .show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(android.graphics.Color.parseColor("#C62828"));
    }

    private void startSafeExamDeletion() {
        if (sessionManager == null) {
            sessionManager = new SessionManager(this);
        }

        api.getSubmissionsByExam("eq." + examId).enqueue(new Callback<List<Submission>>() {
            @Override
            public void onResponse(Call<List<Submission>> call, Response<List<Submission>> response) {
                if (response.code() == 401) {
                    handleAuthExpired();
                    return;
                }
                if (!response.isSuccessful()) {
                    onBackupError("Lỗi khi kiểm tra danh sách bài làm của đề thi (Mã: " + response.code() + ").");
                    return;
                }

                List<Submission> submissions = response.body();
                if (submissions == null || submissions.isEmpty()) {
                    deleteExamRecord();
                    return;
                }

                List<Submission> missingSnapshotList = new ArrayList<>();
                for (Submission sub : submissions) {
                    if (sub.getReviewSnapshot() == null || sub.getReviewSnapshot().size() == 0) {
                        missingSnapshotList.add(sub);
                    }
                }

                if (missingSnapshotList.isEmpty()) {
                    deleteExamRecord();
                } else {
                    backupSubmissionsAndThenDelete(missingSnapshotList);
                }
            }

            @Override
            public void onFailure(Call<List<Submission>> call, Throwable t) {
                onBackupError("Lỗi kết nối khi kiểm tra bài làm của đề thi.");
            }
        });
    }

    private void backupSubmissionsAndThenDelete(List<Submission> missingList) {
        api.getQuestionsWithOptions("eq." + examId).enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                if (response.code() == 401) {
                    handleAuthExpired();
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    onBackupError("Lỗi khi tải câu hỏi của đề thi để sao lưu bài làm cũ (Mã: " + response.code() + ").");
                    return;
                }

                List<Question> fetchedQuestions = response.body();
                Map<String, List<Option>> optionsMap = new HashMap<>();
                for (Question q : fetchedQuestions) {
                    if (q.options != null) {
                        for (Option o : q.options) {
                            if (o.questionId != null) {
                                if (!optionsMap.containsKey(o.questionId)) {
                                    optionsMap.put(o.questionId, new ArrayList<>());
                                }
                                optionsMap.get(o.questionId).add(o);
                            }
                        }
                    }
                }
                for (Question q : fetchedQuestions) {
                    List<Option> opts = optionsMap.get(q.id);
                    q.options = opts != null ? opts : new ArrayList<>();
                }

                api.getExamRoomsByTeacher("eq." + sessionManager.getUserId(), "created_at.desc").enqueue(new Callback<List<com.example.azotamini.core.model.ExamRoom>>() {
                    @Override
                    public void onResponse(Call<List<com.example.azotamini.core.model.ExamRoom>> roomCall, Response<List<com.example.azotamini.core.model.ExamRoom>> roomResponse) {
                        List<com.example.azotamini.core.model.ExamRoom> rooms = (roomResponse.isSuccessful() && roomResponse.body() != null) ? roomResponse.body() : new ArrayList<>();
                        processNextMissingSubmission(missingList, 0, fetchedQuestions, rooms);
                    }

                    @Override
                    public void onFailure(Call<List<com.example.azotamini.core.model.ExamRoom>> roomCall, Throwable t) {
                        processNextMissingSubmission(missingList, 0, fetchedQuestions, new ArrayList<>());
                    }
                });
            }

            @Override
            public void onFailure(Call<List<Question>> call, Throwable t) {
                onBackupError("Lỗi kết nối khi tải câu hỏi để sao lưu bài làm cũ.");
            }
        });
    }

    private void processNextMissingSubmission(List<Submission> missingList, int index, List<Question> examQuestions, List<com.example.azotamini.core.model.ExamRoom> rooms) {
        if (index >= missingList.size()) {
            deleteExamRecord();
            return;
        }

        Submission sub = missingList.get(index);
        api.getSubmissionAnswers("eq." + sub.id).enqueue(new Callback<List<com.example.azotamini.core.model.SubmissionAnswer>>() {
            @Override
            public void onResponse(Call<List<com.example.azotamini.core.model.SubmissionAnswer>> call, Response<List<com.example.azotamini.core.model.SubmissionAnswer>> response) {
                if (response.code() == 401) {
                    handleAuthExpired();
                    return;
                }
                if (!response.isSuccessful()) {
                    onBackupError("Lỗi khi đọc câu trả lời của bài làm ID " + sub.id + " (Mã: " + response.code() + ").");
                    return;
                }

                List<com.example.azotamini.core.model.SubmissionAnswer> answers = response.body() != null ? response.body() : new ArrayList<>();
                com.google.gson.JsonArray reviewSnap = com.example.azotamini.core.utils.SubmissionSnapshotHelper.buildReviewSnapshotFromAnswers(examQuestions, answers);

                String title = (currentExam != null && currentExam.title != null) ? currentExam.title : getIntent().getStringExtra("EXAM_TITLE");
                if (title == null) title = "";

                String rName = sub.roomName != null ? sub.roomName : title;
                boolean allowReview = true;
                for (com.example.azotamini.core.model.ExamRoom r : rooms) {
                    if (r.roomCode != null && r.roomCode.equals(sub.roomCode)) {
                        if (r.roomName != null && !r.roomName.trim().isEmpty()) {
                            rName = r.roomName;
                        }
                        allowReview = r.allowViewAnswers;
                        break;
                    }
                }

                Map<String, Object> patchData = new HashMap<>();
                patchData.put("review_snapshot", reviewSnap);
                patchData.put("exam_title_snapshot", title);
                patchData.put("room_name_snapshot", rName);
                patchData.put("room_code_snapshot", sub.roomCode != null ? sub.roomCode : "");
                patchData.put("allow_review_snapshot", allowReview);

                api.updateSubmissionPatchMap("eq." + sub.id, patchData).enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> patchCall, Response<Void> patchResponse) {
                        if (patchResponse.code() == 401) {
                            handleAuthExpired();
                            return;
                        }
                        if (!patchResponse.isSuccessful()) {
                            onBackupError("Lỗi khi lưu bản sao bài làm ID " + sub.id + " (Mã: " + patchResponse.code() + ").");
                            return;
                        }

                        processNextMissingSubmission(missingList, index + 1, examQuestions, rooms);
                    }

                    @Override
                    public void onFailure(Call<Void> patchCall, Throwable t) {
                        onBackupError("Lỗi kết nối khi lưu bản sao bài làm ID " + sub.id);
                    }
                });
            }

            @Override
            public void onFailure(Call<List<com.example.azotamini.core.model.SubmissionAnswer>> call, Throwable t) {
                onBackupError("Lỗi kết nối khi đọc đáp án của bài làm ID " + sub.id);
            }
        });
    }

    private void onBackupError(String errorMessage) {
        if (binding.teacherBtnDeleteExam != null) {
            binding.teacherBtnDeleteExam.setEnabled(true);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Không thể xóa đề thi")
                .setMessage(errorMessage + "\n\nThao tác xóa đã bị hủy để đảm bảo không làm mất dữ liệu kết quả bài làm của sinh viên.")
                .setPositiveButton("Đóng", null)
                .show();
    }

    private void deleteExamRecord() {
        api.deleteExam("eq." + examId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.code() == 401) {
                    handleAuthExpired();
                    return;
                }
                if (response.isSuccessful()) {
                    Toast.makeText(TeacherExamDetailActivity.this, "Đã xóa đề thi", Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    if (binding.teacherBtnDeleteExam != null) {
                        binding.teacherBtnDeleteExam.setEnabled(true);
                    }
                    Toast.makeText(TeacherExamDetailActivity.this, "Lỗi khi xóa đề thi (Mã " + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                if (binding.teacherBtnDeleteExam != null) {
                    binding.teacherBtnDeleteExam.setEnabled(true);
                }
                Toast.makeText(TeacherExamDetailActivity.this, "Lỗi kết nối khi xóa đề thi", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void deleteQuestion(Question q) {
        api.deleteQuestion("eq." + q.id).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    questionList.remove(q);
                    adapter.notifyDataSetChanged();
                    updateExamStatsUI();
                    Toast.makeText(TeacherExamDetailActivity.this, "Đã xóa", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(TeacherExamDetailActivity.this, "Lỗi khi xóa", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showEditExamDialog() {
        if (currentExam == null) return;
        android.view.View view = getLayoutInflater().inflate(R.layout.teacher_dialog_edit_exam, null);
        android.widget.EditText etTitle = view.findViewById(R.id.teacher_et_edit_title);
        android.widget.EditText etDesc = view.findViewById(R.id.teacher_et_edit_desc);
        android.widget.EditText etDuration = view.findViewById(R.id.teacher_et_edit_duration);
        
        etTitle.setText(currentExam.title);
        if (currentExam.description != null) etDesc.setText(currentExam.description);
        etDuration.setText(String.valueOf(currentExam.durationMinutes));

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Sửa thông tin đề thi")
                .setView(view)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu", (dialog, which) -> {
                    String title = etTitle.getText().toString().trim();
                    String desc = etDesc.getText().toString().trim();
                    String durationStr = etDuration.getText().toString().trim();
                    
                    if (title.isEmpty() || durationStr.isEmpty()) {
                        Toast.makeText(this, "Vui lòng nhập tên đề thi và thời gian", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    
                    int duration = Integer.parseInt(durationStr);
                    if (duration <= 0) {
                        Toast.makeText(this, "Thời gian phải lớn hơn 0", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    
                    Exam update = new Exam();
                    update.title = title;
                    update.description = desc;
                    update.durationMinutes = duration;
                    
                    api.updateExam("return=representation", "eq." + examId, update).enqueue(new Callback<List<Exam>>() {
                        @Override
                        public void onResponse(Call<List<Exam>> call, Response<List<Exam>> response) {
                            if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                                currentExam = response.body().get(0);
                                binding.teacherTvDetailTitle.setText(currentExam.title);
                                updateExamStatsUI();
                                Toast.makeText(TeacherExamDetailActivity.this, "Đã lưu", Toast.LENGTH_SHORT).show();
                            }
                        }
                        @Override
                        public void onFailure(Call<List<Exam>> call, Throwable t) {
                            Toast.makeText(TeacherExamDetailActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void showAddQuestionDialog() {
        View view = getLayoutInflater().inflate(R.layout.teacher_dialog_add_question, null);
        EditText etContent = view.findViewById(R.id.teacher_et_q_content);
        EditText etA = view.findViewById(R.id.teacher_et_opt_a);
        EditText etB = view.findViewById(R.id.teacher_et_opt_b);
        EditText etC = view.findViewById(R.id.teacher_et_opt_c);
        EditText etD = view.findViewById(R.id.teacher_et_opt_d);

        RadioButton rbA = view.findViewById(R.id.teacher_rb_a);
        RadioButton rbB = view.findViewById(R.id.teacher_rb_b);
        RadioButton rbC = view.findViewById(R.id.teacher_rb_c);
        RadioButton rbD = view.findViewById(R.id.teacher_rb_d);

        RadioButton[] rbs = {rbA, rbB, rbC, rbD};
        EditText[] etOpts = {etA, etB, etC, etD};
        String[] labels = {"A", "B", "C", "D"};

        rbA.setChecked(true);

        View.OnClickListener rbClickListener = v -> {
            for (int i = 0; i < rbs.length; i++) {
                rbs[i].setChecked(rbs[i] == v);
            }
        };

        for (int i = 0; i < rbs.length; i++) {
            rbs[i].setOnClickListener(rbClickListener);
        }

        AlertDialog dialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Thêm câu hỏi")
                .setView(view)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu", null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String content = etContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập nội dung câu hỏi", Toast.LENGTH_SHORT).show();
                return;
            }

            int correctIndex = -1;
            for (int i = 0; i < rbs.length; i++) {
                if (rbs[i].isChecked()) {
                    correctIndex = i;
                    break;
                }
            }

            if (correctIndex == -1) {
                Toast.makeText(this, "Vui lòng chọn 1 đáp án đúng", Toast.LENGTH_SHORT).show();
                return;
            }

            int nonEmptyCount = 0;
            for (int i = 0; i < etOpts.length; i++) {
                if (!etOpts[i].getText().toString().trim().isEmpty()) {
                    nonEmptyCount++;
                }
            }

            if (nonEmptyCount < 2) {
                Toast.makeText(this, "Vui lòng nhập ít nhất 2 đáp án", Toast.LENGTH_SHORT).show();
                return;
            }

            String correctOptText = etOpts[correctIndex].getText().toString().trim();
            if (correctOptText.isEmpty()) {
                Toast.makeText(this, "Đáp án đúng bạn chọn chưa có nội dung, vui lòng nhập vào ô " + labels[correctIndex], Toast.LENGTH_SHORT).show();
                return;
            }

            dialog.dismiss();

            Question q = new Question();
            q.examId = examId;
            q.content = content;
            q.orderIndex = questionList.size();

            final int finalCorrectIndex = correctIndex;

            binding.teacherPbLoading.setVisibility(View.VISIBLE);
            api.createQuestion("return=representation", q).enqueue(new Callback<List<Question>>() {
                @Override
                public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        String qId = response.body().get(0).id;
                        List<Option> options = new ArrayList<>();
                        for (int i = 0; i < etOpts.length; i++) {
                            String optText = etOpts[i].getText().toString().trim();
                            if (!optText.isEmpty()) {
                                boolean isCorrect = (i == finalCorrectIndex);
                                options.add(createOpt(qId, optText, isCorrect));
                            }
                        }

                        api.createOptions(options).enqueue(new Callback<Void>() {
                            @Override
                            public void onResponse(Call<Void> call, Response<Void> response) {
                                loadQuestions();
                            }

                            @Override
                            public void onFailure(Call<Void> call, Throwable t) {
                                binding.teacherPbLoading.setVisibility(View.GONE);
                                Toast.makeText(TeacherExamDetailActivity.this, "Lỗi lưu đáp án", Toast.LENGTH_SHORT).show();
                            }
                        });
                    } else {
                        binding.teacherPbLoading.setVisibility(View.GONE);
                        Toast.makeText(TeacherExamDetailActivity.this, "Lỗi tạo câu hỏi", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(Call<List<Question>> call, Throwable t) {
                    binding.teacherPbLoading.setVisibility(View.GONE);
                    Toast.makeText(TeacherExamDetailActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private Option createOpt(String qId, String content, boolean isCorrect) {
        Option o = new Option();
        o.questionId = qId;
        o.content = content;
        o.isCorrect = isCorrect;
        return o;
    }

    private static class OptionUpdate {
        String id;
        java.util.Map<String, Object> map;
        OptionUpdate(String id, java.util.Map<String, Object> map) {
            this.id = id;
            this.map = map;
        }
    }

    private void handleAuthExpired() {
        com.example.azotamini.core.session.SessionManager sessionManager = new com.example.azotamini.core.session.SessionManager(this);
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

    private void showEditQuestionDialog(Question question) {
        if (question == null) return;

        View view = getLayoutInflater().inflate(R.layout.teacher_dialog_add_question, null);
        EditText etContent = view.findViewById(R.id.teacher_et_q_content);
        EditText etA = view.findViewById(R.id.teacher_et_opt_a);
        EditText etB = view.findViewById(R.id.teacher_et_opt_b);
        EditText etC = view.findViewById(R.id.teacher_et_opt_c);
        EditText etD = view.findViewById(R.id.teacher_et_opt_d);

        RadioButton rbA = view.findViewById(R.id.teacher_rb_a);
        RadioButton rbB = view.findViewById(R.id.teacher_rb_b);
        RadioButton rbC = view.findViewById(R.id.teacher_rb_c);
        RadioButton rbD = view.findViewById(R.id.teacher_rb_d);

        RadioButton[] rbs = {rbA, rbB, rbC, rbD};
        EditText[] etOpts = {etA, etB, etC, etD};
        String[] labels = {"A", "B", "C", "D"};

        etContent.setText(question.content != null ? question.content : "");

        List<Option> opts = question.options != null ? question.options : new ArrayList<>();
        int preSelectedCorrectIndex = 0;
        for (int i = 0; i < rbs.length; i++) {
            if (i < opts.size()) {
                Option opt = opts.get(i);
                etOpts[i].setText(opt.content != null ? opt.content : "");
                if (Boolean.TRUE.equals(opt.isCorrect)) {
                    preSelectedCorrectIndex = i;
                }
            } else {
                etOpts[i].setText("");
            }
        }

        for (int i = 0; i < rbs.length; i++) {
            rbs[i].setChecked(i == preSelectedCorrectIndex);
        }

        View.OnClickListener rbClickListener = v -> {
            for (int i = 0; i < rbs.length; i++) {
                rbs[i].setChecked(rbs[i] == v);
            }
        };

        for (int i = 0; i < rbs.length; i++) {
            rbs[i].setOnClickListener(rbClickListener);
        }

        AlertDialog dialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Sửa câu hỏi")
                .setView(view)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu thay đổi", null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String content = etContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập nội dung câu hỏi", Toast.LENGTH_SHORT).show();
                return;
            }

            int correctIndex = -1;
            for (int i = 0; i < rbs.length; i++) {
                if (rbs[i].isChecked()) {
                    correctIndex = i;
                    break;
                }
            }

            if (correctIndex == -1) {
                Toast.makeText(this, "Vui lòng chọn 1 đáp án đúng", Toast.LENGTH_SHORT).show();
                return;
            }

            int nonEmptyCount = 0;
            for (int i = 0; i < etOpts.length; i++) {
                if (!etOpts[i].getText().toString().trim().isEmpty()) {
                    nonEmptyCount++;
                }
            }

            if (nonEmptyCount < 2) {
                Toast.makeText(this, "Vui lòng nhập ít nhất 2 đáp án", Toast.LENGTH_SHORT).show();
                return;
            }

            String correctOptText = etOpts[correctIndex].getText().toString().trim();
            if (correctOptText.isEmpty()) {
                Toast.makeText(this, "Đáp án đúng bạn chọn chưa có nội dung, vui lòng nhập vào ô " + labels[correctIndex], Toast.LENGTH_SHORT).show();
                return;
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);

            final int finalCorrectIndex = correctIndex;

            java.util.Map<String, Object> qMap = new java.util.HashMap<>();
            qMap.put("content", content);

            api.updateQuestion("eq." + question.id, qMap).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (response.code() == 401) {
                        handleAuthExpired();
                        return;
                    }

                    if (!response.isSuccessful()) {
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        Toast.makeText(TeacherExamDetailActivity.this, "Lỗi cập nhật câu hỏi", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    saveOptionsForEdit(dialog, question, opts, etOpts, finalCorrectIndex);
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    Toast.makeText(TeacherExamDetailActivity.this, "Lỗi kết nối khi cập nhật câu hỏi", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void saveOptionsForEdit(AlertDialog dialog, Question question, List<Option> opts, EditText[] etOpts, int finalCorrectIndex) {
        List<OptionUpdate> updatesToPerform = new ArrayList<>();
        List<Option> newOptionsToCreate = new ArrayList<>();

        for (int i = 0; i < etOpts.length; i++) {
            String optText = etOpts[i].getText().toString().trim();
            boolean isCorrect = (i == finalCorrectIndex);

            if (i < opts.size()) {
                Option existingOpt = opts.get(i);
                if (existingOpt.id != null && !existingOpt.id.isEmpty()) {
                    java.util.Map<String, Object> oMap = new java.util.HashMap<>();
                    oMap.put("content", optText);
                    oMap.put("is_correct", isCorrect);
                    updatesToPerform.add(new OptionUpdate(existingOpt.id, oMap));
                } else if (!optText.isEmpty()) {
                    newOptionsToCreate.add(createOpt(question.id, optText, isCorrect));
                }
            } else {
                if (!optText.isEmpty()) {
                    newOptionsToCreate.add(createOpt(question.id, optText, isCorrect));
                }
            }
        }

        int totalTasks = updatesToPerform.size() + (newOptionsToCreate.isEmpty() ? 0 : 1);
        if (totalTasks == 0) {
            dialog.dismiss();
            Toast.makeText(this, "Đã cập nhật câu hỏi", Toast.LENGTH_SHORT).show();
            loadQuestions();
            return;
        }

        java.util.concurrent.atomic.AtomicInteger pending = new java.util.concurrent.atomic.AtomicInteger(totalTasks);
        java.util.concurrent.atomic.AtomicBoolean hasError = new java.util.concurrent.atomic.AtomicBoolean(false);

        Runnable onTaskDone = () -> {
            if (pending.decrementAndGet() == 0) {
                if (hasError.get()) {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    Toast.makeText(TeacherExamDetailActivity.this, "Có lỗi xảy ra khi lưu đáp án", Toast.LENGTH_SHORT).show();
                } else {
                    dialog.dismiss();
                    Toast.makeText(TeacherExamDetailActivity.this, "Đã cập nhật câu hỏi", Toast.LENGTH_SHORT).show();
                    loadQuestions();
                }
            }
        };

        for (OptionUpdate update : updatesToPerform) {
            api.updateOption("eq." + update.id, update.map).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (response.code() == 401) {
                        handleAuthExpired();
                        return;
                    }
                    if (!response.isSuccessful()) {
                        hasError.set(true);
                    }
                    onTaskDone.run();
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    hasError.set(true);
                    onTaskDone.run();
                }
            });
        }

        if (!newOptionsToCreate.isEmpty()) {
            api.createOptions(newOptionsToCreate).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (response.code() == 401) {
                        handleAuthExpired();
                        return;
                    }
                    if (!response.isSuccessful()) {
                        hasError.set(true);
                    }
                    onTaskDone.run();
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    hasError.set(true);
                    onTaskDone.run();
                }
            });
        }
    }
}
