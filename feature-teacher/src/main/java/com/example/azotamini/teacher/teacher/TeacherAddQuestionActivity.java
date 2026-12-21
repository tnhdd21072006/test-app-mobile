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

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TeacherAddQuestionActivity extends AppCompatActivity {
    private TeacherActivityAddQuestionBinding binding;
    private String examId;
    private int nextOrderIndex;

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

        binding.teacherBtnSaveQ.setOnClickListener(v -> saveQuestion());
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
        api.createQuestion("return=representation", q).enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    String qId = response.body().get(0).id;
                    saveOptions(api, qId, optA, optB, optC, optD, checkedId);
                } else {
                    binding.teacherBtnSaveQ.setEnabled(true);
                    Toast.makeText(TeacherAddQuestionActivity.this, "Lỗi tạo câu hỏi", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Question>> call, Throwable t) {
                binding.teacherBtnSaveQ.setEnabled(true);
                Toast.makeText(TeacherAddQuestionActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveOptions(SupabaseRestApi api, String qId, String a, String b, String c, String d, int checkedId) {
        List<Option> options = new ArrayList<>();
        options.add(createOpt(qId, a, checkedId == R.id.teacher_rb_a));
        options.add(createOpt(qId, b, checkedId == R.id.teacher_rb_b));
        options.add(createOpt(qId, c, checkedId == R.id.teacher_rb_c));
        options.add(createOpt(qId, d, checkedId == R.id.teacher_rb_d));

        api.createOptions(options).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(TeacherAddQuestionActivity.this, "Thêm câu hỏi thành công", Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    binding.teacherBtnSaveQ.setEnabled(true);
                    Toast.makeText(TeacherAddQuestionActivity.this, "Lỗi lưu đáp án", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                binding.teacherBtnSaveQ.setEnabled(true);
                Toast.makeText(TeacherAddQuestionActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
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
