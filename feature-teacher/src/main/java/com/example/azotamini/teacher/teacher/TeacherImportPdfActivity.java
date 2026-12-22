package com.example.azotamini.teacher.teacher;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.teacher.BuildConfig;
import com.example.azotamini.teacher.ai.GeminiClient;
import com.example.azotamini.teacher.ai.ParsedOption;
import com.example.azotamini.teacher.ai.ParsedQuestion;
import com.example.azotamini.teacher.databinding.TeacherActivityImportPdfBinding;
import com.example.azotamini.teacher.databinding.TeacherDialogGeminiKeyBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TeacherImportPdfActivity extends AppCompatActivity {
    private TeacherActivityImportPdfBinding binding;
    private String examId;
    private int startOrderIndex;
    private List<ParsedQuestion> previewQuestions = new ArrayList<>();
    private TeacherPreviewQuestionAdapter adapter;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private String geminiKey = BuildConfig.GEMINI_API_KEY.trim();
    private AlertDialog keyDialog;
    private AlertDialog loadingDialog;
    private TextView tvLoadingStatus;
    private final AtomicBoolean isCancelled = new AtomicBoolean(false);
    private final AtomicReference<Call<?>> activeCallRef = new AtomicReference<>();

    private final ActivityResultLauncher<String[]> pickPdfLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    processPdfUri(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = TeacherActivityImportPdfBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        examId = getIntent().getStringExtra("EXAM_ID");
        startOrderIndex = getIntent().getIntExtra("START_ORDER_INDEX", 0);

        setSupportActionBar(binding.teacherToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        binding.teacherToolbar.setNavigationOnClickListener(v -> finish());

        binding.teacherCvSelectFile.setOnClickListener(v -> pickPdfLauncher.launch(new String[]{"application/pdf"}));

        adapter = new TeacherPreviewQuestionAdapter(previewQuestions, q -> {
            previewQuestions.remove(q);
            adapter.notifyDataSetChanged();
            updateSaveButton();
        });
        binding.teacherRvPreview.setLayoutManager(new LinearLayoutManager(this));
        binding.teacherRvPreview.setAdapter(adapter);

        binding.teacherBtnSaveAll.setOnClickListener(v -> saveAllQuestions());

        Uri dataUri = getIntent().getData();
        if (dataUri != null) {
            processPdfUri(dataUri);
        }
    }

    private void promptForKey(Uri uri, boolean rejected) {
        if (isFinishing() || isDestroyed()) return;
        TeacherDialogGeminiKeyBinding form = TeacherDialogGeminiKeyBinding.inflate(getLayoutInflater());
        if (rejected) {
            form.teacherKeyDescription.setText("Google từ chối khóa hoặc quyền truy cập Gemini. Kiểm tra quyền trong Google AI Studio hoặc nhập khóa khác để thử lại với PDF vừa chọn.");
        }
        form.teacherGetKey.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, "Mở aistudio.google.com/apikey bằng trình duyệt để lấy khóa.", Toast.LENGTH_LONG).show();
            }
        });
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Khóa Gemini để quét PDF")
                .setView(form.getRoot())
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Quét PDF", null)
                .create();
        keyDialog = dialog;
        dialog.setOnDismissListener(d -> {
            form.teacherKeyInput.setText("");
            keyDialog = null;
        });
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String key = form.teacherKeyInput.getText().toString().trim();
            if (!key.matches("[A-Za-z0-9._-]{20,}") || key.startsWith("sbp_") || key.startsWith("sb_")) {
                form.teacherKeyLayout.setError("Hãy dán đầy đủ khóa Gemini từ Google AI Studio.");
                return;
            }
            geminiKey = key;
            dialog.dismiss();
            processPdfUri(uri);
        });
        form.teacherKeyInput.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return false;
            return dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        });
    }

    private void processPdfUri(Uri uri) {
        if (geminiKey.isEmpty()) {
            promptForKey(uri, false);
            return;
        }
        binding.teacherTvFileInfo.setText("Đang đọc file...");
        binding.teacherLlLoading.setVisibility(View.VISIBLE);
        binding.teacherRvPreview.setVisibility(View.GONE);
        binding.teacherLlBottomAction.setVisibility(View.GONE);

        executor.execute(() -> {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) throw new java.io.IOException("Không mở được PDF");
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int bytesRead;
                int totalSize = 0;
                while ((bytesRead = is.read(buffer)) != -1) {
                    baos.write(buffer, 0, bytesRead);
                    totalSize += bytesRead;
                    if (totalSize > 8 * 1024 * 1024) { // > 8MB
                        runOnUiThread(() -> {
                            binding.teacherLlLoading.setVisibility(View.GONE);
                            Toast.makeText(this, "File PDF quá lớn (tối đa 8MB)", Toast.LENGTH_LONG).show();
                            binding.teacherTvFileInfo.setText("Kích thước tối đa: 8MB");
                        });
                        return;
                    }
                }
                String base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                
                final int finalSize = totalSize;
                runOnUiThread(() -> {
                    binding.teacherTvFileInfo.setText("Đã chọn file. Kích thước: " + (finalSize / 1024) + " KB");
                    if (!isFinishing() && !isDestroyed()) callGeminiAPI(base64, uri);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    binding.teacherLlLoading.setVisibility(View.GONE);
                    Toast.makeText(this, "Lỗi đọc file PDF", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void showLoadingDialog() {
        dismissLoadingDialog();

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, p);

        ProgressBar progressBar = new ProgressBar(this);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pbParams.gravity = Gravity.CENTER_HORIZONTAL;
        layout.addView(progressBar, pbParams);

        tvLoadingStatus = new TextView(this);
        tvLoadingStatus.setText("Đang chuẩn bị...");
        tvLoadingStatus.setTextSize(14);
        tvLoadingStatus.setTextColor(Color.DKGRAY);
        tvLoadingStatus.setPadding(0, p / 2, 0, 0);
        layout.addView(tvLoadingStatus);

        loadingDialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Đang nhập đề PDF (AI)")
                .setView(layout)
                .setCancelable(false)
                .setNegativeButton("Hủy", (dialog, which) -> cancelAiProcess())
                .create();

        if (loadingDialog.getWindow() != null) {
            loadingDialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        loadingDialog.show();
        setWindowKeepScreenOn(true);
    }

    private void setWindowKeepScreenOn(boolean keepOn) {
        if (isFinishing() || isDestroyed()) return;
        if (keepOn) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void dismissLoadingDialog() {
        setWindowKeepScreenOn(false);
        if (loadingDialog != null && loadingDialog.isShowing()) {
            try {
                loadingDialog.dismiss();
            } catch (Exception ignored) {}
        }
        loadingDialog = null;
    }

    private void cancelAiProcess() {
        isCancelled.set(true);
        Call<?> call = activeCallRef.getAndSet(null);
        if (call != null && !call.isCanceled()) {
            try {
                call.cancel();
            } catch (Exception ignored) {}
        }
        dismissLoadingDialog();
        binding.teacherLlLoading.setVisibility(View.GONE);
        Toast.makeText(this, "Đã hủy nhập từ PDF", Toast.LENGTH_SHORT).show();
    }

    private void callGeminiAPI(String base64, Uri uri) {
        isCancelled.set(false);
        showLoadingDialog();

        GeminiClient.getInstance().extractQuestionsFromPdfBase64(base64, geminiKey, isCancelled, activeCallRef, new GeminiClient.ExtractionCallback() {
            @Override
            public void onStatusUpdate(String statusText) {
                if (isFinishing() || isDestroyed() || isCancelled.get()) return;
                if (tvLoadingStatus != null) {
                    tvLoadingStatus.setText(statusText);
                }
            }

            @Override
            public void onSuccess(List<ParsedQuestion> questions) {
                if (isFinishing() || isDestroyed() || isCancelled.get()) return;
                dismissLoadingDialog();
                binding.teacherLlLoading.setVisibility(View.GONE);

                if (questions != null && !questions.isEmpty()) {
                    previewQuestions.clear();
                    previewQuestions.addAll(questions);
                    adapter.notifyDataSetChanged();
                    binding.teacherRvPreview.setVisibility(View.VISIBLE);
                    updateSaveButton();
                    Toast.makeText(TeacherImportPdfActivity.this, "Trích xuất thành công " + questions.size() + " câu", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(TeacherImportPdfActivity.this, "Không tìm thấy câu hỏi nào trong file", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(List<String> modelErrors, boolean isApiKeyError) {
                if (isFinishing() || isDestroyed() || isCancelled.get()) return;
                dismissLoadingDialog();
                binding.teacherLlLoading.setVisibility(View.GONE);

                if (isApiKeyError) {
                    geminiKey = "";
                    promptForKey(uri, true);
                } else {
                    showErrorSummaryDialog(modelErrors);
                }
            }
        });
    }

    private void showErrorSummaryDialog(List<String> modelErrors) {
        if (isFinishing() || isDestroyed()) return;

        int total = modelErrors != null ? modelErrors.size() : 0;
        StringBuilder sb = new StringBuilder();
        sb.append("Đã thử hết ").append(total).append(" model AI nhưng không xử lý được đề PDF.\n\n");
        sb.append("Chi tiết lỗi từng model:\n");

        if (modelErrors != null) {
            for (String err : modelErrors) {
                sb.append("• ").append(err).append("\n");
            }
        }

        TextView tvMessage = new TextView(this);
        tvMessage.setText(sb.toString());
        tvMessage.setTextSize(14);
        tvMessage.setTextColor(Color.DKGRAY);
        int p = (int) (20 * getResources().getDisplayMetrics().density);
        tvMessage.setPadding(p, p, p, p);

        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(tvMessage);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Nhập đề PDF thất bại")
                .setView(scrollView)
                .setPositiveButton("Đóng", null)
                .show();
    }

    private void updateSaveButton() {
        if (previewQuestions.isEmpty()) {
            binding.teacherLlBottomAction.setVisibility(View.GONE);
        } else {
            binding.teacherLlBottomAction.setVisibility(View.VISIBLE);
            binding.teacherBtnSaveAll.setText("Lưu tất cả vào đề (" + previewQuestions.size() + " câu)");
        }
    }

    private void saveAllQuestions() {
        for (int i = 0; i < previewQuestions.size(); i++) {
            ParsedQuestion q = previewQuestions.get(i);
            if (q.content == null || q.content.trim().isEmpty()) {
                Toast.makeText(this, "Câu " + (i + 1) + " bị trống nội dung", Toast.LENGTH_SHORT).show();
                return;
            }
            if (q.options == null || q.options.size() < 2) {
                Toast.makeText(this, "Câu " + (i + 1) + " phải có ít nhất 2 phương án", Toast.LENGTH_SHORT).show();
                return;
            }
            int correct = 0;
            for (ParsedOption o : q.options) {
                if (o.isCorrect != null && o.isCorrect) correct++;
            }
            if (correct != 1) {
                Toast.makeText(this, "Câu " + (i + 1) + " phải có ĐÚNG 1 đáp án đúng. Vui lòng bấm chọn đáp án đúng.", Toast.LENGTH_LONG).show();
                binding.teacherRvPreview.smoothScrollToPosition(i);
                return;
            }
        }

        binding.teacherBtnSaveAll.setEnabled(false);
        binding.teacherBtnSaveAll.setText("Đang lưu 0/" + previewQuestions.size() + "...");
        saveQuestionRecursive(0);
    }

    private void saveQuestionRecursive(int index) {
        if (index >= previewQuestions.size()) {
            Toast.makeText(this, "Đã lưu thành công tất cả câu hỏi", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ParsedQuestion pq = previewQuestions.get(index);
        binding.teacherBtnSaveAll.setText("Đang lưu " + (index + 1) + "/" + previewQuestions.size() + "...");

        Question q = new Question();
        q.examId = examId;
        q.content = pq.content;
        q.orderIndex = startOrderIndex + index;

        SupabaseRestApi api = RetrofitClient.getInstance(this).getRestApi();
        api.createQuestion("return=representation", q).enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    String qId = response.body().get(0).id;
                    saveOptionsForQuestion(api, qId, pq.options, index);
                } else {
                    handleSaveError(index);
                }
            }
            @Override
            public void onFailure(Call<List<Question>> call, Throwable t) {
                handleSaveError(index);
            }
        });
    }

    private void saveOptionsForQuestion(SupabaseRestApi api, String qId, List<ParsedOption> parsedOptions, int index) {
        List<Option> options = new ArrayList<>();
        StringBuilder logContent = new StringBuilder();
        
        for (ParsedOption po : parsedOptions) {
            Option o = new Option();
            o.questionId = qId;
            o.content = po.content;
            o.isCorrect = po.isCorrect;
            options.add(o);
            logContent.append("[").append(po.content).append("|").append(po.isCorrect).append("] ");
        }

        String qContent = previewQuestions.get(index).content;
        String contentPreview = qContent != null ? (qContent.length() > 30 ? qContent.substring(0, 30) : qContent) : "null";
        Log.d("ExamSaveDebug", "Index: " + index + ", qId: " + qId + ", Content: " + contentPreview + ", Options: " + logContent.toString());

        api.createOptions(options).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    saveQuestionRecursive(index + 1);
                } else {
                    handleSaveError(index);
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                handleSaveError(index);
            }
        });
    }

    private void handleSaveError(int index) {
        binding.teacherBtnSaveAll.setEnabled(true);
        binding.teacherBtnSaveAll.setText("Lỗi ở câu " + (index + 1) + ". Thử lại?");
        Toast.makeText(this, "Lỗi khi lưu câu " + (index + 1), Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        if (keyDialog != null) keyDialog.dismiss();
        geminiKey = "";
        if (loadingDialog != null) cancelAiProcess();
        super.onDestroy();
        executor.shutdown();
    }
}
