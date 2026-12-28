package com.example.azotamini.teacher.teacher;

import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;
import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.databinding.TeacherActivityAddQuestionBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * Màn hình Thêm/Sửa Câu hỏi dành cho Giáo viên (Teacher Add Question Activity).
 * Cho phép nhập nội dung câu hỏi và cấu hình 4 đáp án A, B, C, D (chọn 1 đáp án đúng).
 */
public class TeacherAddQuestionActivity extends AppCompatActivity {
    private TeacherActivityAddQuestionBinding binding;
    private String examId;
    private int nextOrderIndex;
    private String pendingQuestionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = TeacherActivityAddQuestionBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        examId = getIntent().getStringExtra("EXAM_ID");
        nextOrderIndex = getIntent().getIntExtra("NEXT_ORDER_INDEX", 0);

        setSupportActionBar(binding.teacherToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        binding.teacherToolbar.setNavigationOnClickListener(v -> finish());

        if (savedInstanceState != null) {
            pendingQuestionId = savedInstanceState.getString("pendingQuestionId");
            binding.teacherEtContent.setEnabled(pendingQuestionId == null);
        }
        binding.teacherBtnSaveQ.setOnClickListener(v -> saveQuestion());
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString("pendingQuestionId", pendingQuestionId);
        super.onSaveInstanceState(outState);
    }

    private void saveQuestion() {
        String content = binding.teacherEtContent.getText().toString().trim();
        String optA = binding.teacherEtOptA.getText().toString().trim();
        String optB = binding.teacherEtOptB.getText().toString().trim();
        String optC = binding.teacherEtOptC.getText().toString().trim();
        String optD = binding.teacherEtOptD.getText().toString().trim();

        if (content.isEmpty() || optA.isEmpty() || optB.isEmpty() || optC.isEmpty() || optD.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đủ nội dung và 4 đáp án", Toast.LENGTH_SHORT).show();
            return;
        }

        int checkedId = binding.teacherRgCorrect.getCheckedRadioButtonId();
        if (checkedId == -1) {
            Toast.makeText(this, "Vui lòng chọn 1 đáp án đúng", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.teacherBtnSaveQ.setEnabled(false);

        Question q = new Question();
        q.examId = examId;
        q.content = content;
        q.orderIndex = nextOrderIndex;

        SupabaseRestApi api = RetrofitClient.getInstance(this).getRestApi();
        q.id = pendingQuestionId;
        List<Option> options = new ArrayList<>();
        options.add(createOpt(q.id, optA, checkedId == R.id.teacher_rb_a));
        options.add(createOpt(q.id, optB, checkedId == R.id.teacher_rb_b));
        options.add(createOpt(q.id, optC, checkedId == R.id.teacher_rb_c));
        options.add(createOpt(q.id, optD, checkedId == R.id.teacher_rb_d));

        binding.teacherEtContent.setEnabled(false);
        QuestionWriter writer = new QuestionWriter(api, q, options);
        writer.save(() -> {
            if (isFinishing() || isDestroyed()) return;
            Toast.makeText(this, "Thêm câu hỏi thành công", Toast.LENGTH_SHORT).show();
            finish();
        }, () -> {
            if (isFinishing() || isDestroyed()) return;
            pendingQuestionId = writer.questionId();
            binding.teacherEtContent.setEnabled(pendingQuestionId == null);
            binding.teacherBtnSaveQ.setEnabled(true);
            Toast.makeText(this, pendingQuestionId == null ? "Lỗi tạo câu hỏi" :
                    "Chưa xác nhận được đáp án. Bấm lưu để thử lại.", Toast.LENGTH_LONG).show();
        });
    }

    private Option createOpt(String qId, String content, boolean isCorrect) {
        Option o = new Option();
        o.questionId = qId;
        o.content = content;
        o.isCorrect = isCorrect;
        return o;
    }
}
