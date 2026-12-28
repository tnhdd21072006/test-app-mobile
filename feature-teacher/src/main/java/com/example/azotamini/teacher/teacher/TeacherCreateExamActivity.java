package com.example.azotamini.teacher.teacher;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.azotamini.core.model.Exam;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.teacher.databinding.TeacherActivityCreateExamBinding;

import java.util.List;
import java.util.Random;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình Tạo mới Đề thi dành cho Giáo viên (Teacher Create Exam Activity).
 * Cho phép nhập tiêu đề bài thi, chọn thời lượng thi, tải file PDF đề thi để AI Gemini tự động bóc tách câu hỏi,
 * hoặc khởi tạo đề thi trống để giáo viên tự nhập câu hỏi thủ công.
 */
public class TeacherCreateExamActivity extends AppCompatActivity {
    private TeacherActivityCreateExamBinding binding;
    private SessionManager sessionManager;
    private android.net.Uri pdfUri = null;

    private final androidx.activity.result.ActivityResultLauncher<String[]> pickPdfLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    pdfUri = uri;
                    binding.teacherLlPdfSelected.setVisibility(android.view.View.VISIBLE);
                    binding.teacherBtnSelectPdf.setVisibility(android.view.View.GONE);
                    String fileName = "Đã chọn file PDF";
                    try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                        if (cursor != null && cursor.moveToFirst()) {
                            int nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                            if (nameIndex != -1) fileName = cursor.getString(nameIndex);
                        }
                    } catch (Exception ignored) {}
                    binding.teacherTvPdfName.setText(fileName);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = TeacherActivityCreateExamBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());
        
        sessionManager = new SessionManager(this);

        setSupportActionBar(binding.teacherToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        binding.teacherToolbar.setNavigationOnClickListener(v -> finish());

        binding.teacherBtnSelectPdf.setOnClickListener(v -> pickPdfLauncher.launch(new String[]{"application/pdf"}));
        binding.teacherIvRemovePdf.setOnClickListener(v -> {
            pdfUri = null;
            binding.teacherLlPdfSelected.setVisibility(android.view.View.GONE);
            binding.teacherBtnSelectPdf.setVisibility(android.view.View.VISIBLE);
        });

        if (getIntent().hasExtra("EXAM_ID")) {
            binding.teacherCvPdf.setVisibility(android.view.View.GONE);
        }

        binding.teacherBtnSave.setOnClickListener(v -> createExam());
    }

    private void createExam() {
        String title = binding.teacherEtTitle.getText().toString().trim();
        String desc = binding.teacherEtDesc.getText().toString().trim();
        String durationStr = binding.teacherEtDuration.getText().toString().trim();

        if (title.isEmpty() || durationStr.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập tên đề thi và thời gian", Toast.LENGTH_SHORT).show();
            return;
        }

        int duration = ExamDuration.parseMinutes(durationStr);
        if (duration <= 0) {
            Toast.makeText(this, "Thời gian phải là số phút nguyên dương hợp lệ", Toast.LENGTH_SHORT).show();
            return;
        }

        Exam exam = new Exam();
        exam.title = title;
        exam.description = desc;
        exam.durationMinutes = duration;
        exam.teacherId = sessionManager.getUserId();
        exam.status = "CLOSED";
        exam.examCode = generateExamCode();
        exam.shuffleQuestions = false; // Moved to detail
        exam.shuffleOptions = false; // Moved to detail
        exam.allowViewAnswers = true; // Assume default true, removed from XML

        binding.teacherBtnSave.setEnabled(false);
        binding.teacherBtnSave.setText("Đang lưu đề thi...");

        RetrofitClient.getInstance(this).getRestApi().createExam("return=representation", exam).enqueue(new Callback<List<Exam>>() {
            @Override
            public void onResponse(Call<List<Exam>> call, Response<List<Exam>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    Toast.makeText(TeacherCreateExamActivity.this, "Tạo đề thi thành công", Toast.LENGTH_SHORT).show();
                    
                    String newExamId = response.body().get(0).id;
                    String newExamCode = response.body().get(0).examCode;
                    String newTitle = response.body().get(0).title;

                    if (pdfUri != null) {
                        Intent intent = new Intent(TeacherCreateExamActivity.this, TeacherImportPdfActivity.class);
                        intent.putExtra("EXAM_ID", newExamId);
                        intent.putExtra("START_ORDER_INDEX", 0);
                        intent.setData(pdfUri);
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(intent);
                    } else {
                        Intent intent = new Intent(TeacherCreateExamActivity.this, TeacherExamDetailActivity.class);
                        intent.putExtra("EXAM_ID", newExamId);
                        intent.putExtra("EXAM_CODE", newExamCode);
                        intent.putExtra("EXAM_TITLE", newTitle);
                        intent.putExtra("EXAM_STATUS", "CLOSED");
                        intent.putExtra("EXTRA_IS_ROOM_VIEW", false);
                        startActivity(intent);
                    }
                    finish();
                } else {
                    binding.teacherBtnSave.setEnabled(true);
                    binding.teacherBtnSave.setText("Lưu đề thi");
                    Toast.makeText(TeacherCreateExamActivity.this, "Tạo đề thi thất bại", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Exam>> call, Throwable t) {
                binding.teacherBtnSave.setEnabled(true);
                binding.teacherBtnSave.setText("Lưu đề thi");
                Toast.makeText(TeacherCreateExamActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private String generateExamCode() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder sb = new StringBuilder();
        Random random = new Random();
        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}
