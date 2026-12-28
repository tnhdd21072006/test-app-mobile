package com.example.azotamini.teacher.teacher;

import android.app.AlertDialog;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.utils.QuestionText;
import com.example.azotamini.teacher.databinding.TeacherItemQuestionBinding;

import java.util.List;

/**
 * Adapter RecyclerView hiển thị danh sách câu hỏi và các phương án trong màn hình Chi tiết Đề thi của giáo viên.
 */
public class TeacherQuestionAdapter extends RecyclerView.Adapter<TeacherQuestionAdapter.QuestionViewHolder> {
    private final List<Question> questions;
    private final boolean isDraft;
    private final OnQuestionActionListener listener;

    public interface OnQuestionActionListener {
        void onEditClick(Question question);
        void onDeleteClick(Question question);
    }

    public TeacherQuestionAdapter(List<Question> questions, boolean isDraft, OnQuestionActionListener listener) {
        this.questions = questions;
        this.isDraft = isDraft;
        this.listener = listener;
    }

    @NonNull
    @Override
    public QuestionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        TeacherItemQuestionBinding binding = TeacherItemQuestionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new QuestionViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull QuestionViewHolder holder, int position) {
        holder.bind(questions.get(position), position);
    }

    @Override
    public int getItemCount() {
        return questions.size();
    }

    class QuestionViewHolder extends RecyclerView.ViewHolder {
        private final TeacherItemQuestionBinding binding;

        public QuestionViewHolder(@NonNull TeacherItemQuestionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Question question, int position) {
            binding.teacherTvQLabel.setText("Câu " + (position + 1));
            binding.teacherTvQContent.setText(QuestionText.withoutNumber(question.content));

            binding.teacherIvDelete.setVisibility(isDraft ? View.VISIBLE : View.GONE);
            binding.teacherIvEdit.setVisibility(isDraft ? View.VISIBLE : View.GONE);
            
            binding.teacherIvEdit.setOnClickListener(v -> {
                if (listener != null) listener.onEditClick(question);
            });
            
            binding.teacherIvDelete.setOnClickListener(v -> {
                new AlertDialog.Builder(v.getContext())
                        .setTitle("Xóa câu hỏi")
                        .setMessage("Bạn có chắc muốn xóa câu hỏi này?")
                        .setPositiveButton("Xóa", (d, w) -> {
                            if (listener != null) listener.onDeleteClick(question);
                        })
                        .setNegativeButton("Hủy", null)
                        .show();
            });

            binding.teacherLlOptions.removeAllViews();
            if (question.options != null) {
                String[] labels = {"A", "B", "C", "D"};
                for (int i = 0; i < question.options.size(); i++) {
                    Option opt = question.options.get(i);
                    TextView tv = new TextView(binding.getRoot().getContext());
                    String prefix = (i < labels.length) ? labels[i] : "?";
                    tv.setText(prefix + ". " + opt.content);
                    
                    android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMargins(0, 0, 0, 16);
                    tv.setLayoutParams(lp);
                    
                    float density = binding.getRoot().getContext().getResources().getDisplayMetrics().density;
                    int padH = (int)(12 * density);
                    int padV = (int)(10 * density);
                    tv.setPadding(padH, padV, padH, padV);
                    
                    // Reset sạch nền/viền/màu mặc định
                    tv.setTextColor(Color.parseColor("#111827")); // core_text_primary
                    tv.setTypeface(null, android.graphics.Typeface.NORMAL);
                    tv.setBackgroundResource(com.example.azotamini.teacher.R.drawable.teacher_bg_default_option);
                    
                    if (opt.isCorrect != null && opt.isCorrect) {
                        tv.setTextColor(Color.parseColor("#15803D")); // teacher_badge_open_text
                        tv.setTypeface(null, android.graphics.Typeface.BOLD);
                        tv.setBackgroundResource(com.example.azotamini.teacher.R.drawable.teacher_bg_correct_option);
                    }
                    
                    binding.teacherLlOptions.addView(tv);
                }
            }
        }
    }
}
