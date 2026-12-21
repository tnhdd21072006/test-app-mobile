package com.example.azotamini.teacher.teacher;

import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.ai.ParsedOption;
import com.example.azotamini.teacher.ai.ParsedQuestion;
import com.example.azotamini.teacher.databinding.TeacherItemPreviewQuestionBinding;

import java.util.List;

public class TeacherPreviewQuestionAdapter extends RecyclerView.Adapter<TeacherPreviewQuestionAdapter.ViewHolder> {
    private final List<ParsedQuestion> questions;
    private final OnQuestionActionListener listener;

    public interface OnQuestionActionListener {
        void onDeleteClick(ParsedQuestion question);
    }

    public TeacherPreviewQuestionAdapter(List<ParsedQuestion> questions, OnQuestionActionListener listener) {
        this.questions = questions;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        TeacherItemPreviewQuestionBinding binding = TeacherItemPreviewQuestionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(questions.get(position), position);
    }

    @Override
    public int getItemCount() {
        return questions.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final TeacherItemPreviewQuestionBinding binding;

        public ViewHolder(@NonNull TeacherItemPreviewQuestionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(ParsedQuestion question, int position) {
            binding.teacherTvQLabel.setText("Câu " + (position + 1));
            
            // Allow editing content slightly if AI made a typo
            binding.teacherEtQContent.setText(question.content);
            binding.teacherEtQContent.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override
                public void afterTextChanged(Editable s) {
                    question.content = s.toString();
                }
            });

            binding.teacherIvDelete.setOnClickListener(v -> {
                if (listener != null) listener.onDeleteClick(question);
            });

            renderOptions(question);
        }

        private void renderOptions(ParsedQuestion question) {
            binding.teacherLlOptions.removeAllViews();
            if (question.options != null) {
                String[] labels = {"A", "B", "C", "D", "E", "F"};
                for (int i = 0; i < question.options.size(); i++) {
                    int optIndex = i;
                    ParsedOption opt = question.options.get(i);
                    TextView tv = new TextView(binding.getRoot().getContext());
                    String prefix = (i < labels.length) ? labels[i] : "?";
                    tv.setText(prefix + ". " + opt.content);
                    
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMargins(0, 0, 0, 16);
                    tv.setLayoutParams(lp);
                    
                    float density = binding.getRoot().getContext().getResources().getDisplayMetrics().density;
                    int padH = (int)(12 * density);
                    int padV = (int)(10 * density);
                    tv.setPadding(padH, padV, padH, padV);
                    
                    if (opt.isCorrect != null && opt.isCorrect) {
                        tv.setTextColor(Color.parseColor("#15803D")); // teacher_badge_open_text
                        tv.setTypeface(null, android.graphics.Typeface.BOLD);
                        tv.setBackgroundResource(R.drawable.teacher_bg_correct_option);
                    } else {
                        tv.setTextColor(Color.parseColor("#111827")); // core_text_primary
                        tv.setTypeface(null, android.graphics.Typeface.NORMAL);
                        tv.setBackgroundResource(R.drawable.teacher_bg_default_option);
                    }
                    
                    // Click to change correct option
                    tv.setOnClickListener(v -> {
                        for (ParsedOption o : question.options) o.isCorrect = false;
                        opt.isCorrect = true;
                        renderOptions(question); // Re-render to update UI
                    });
                    
                    binding.teacherLlOptions.addView(tv);
                }
            }
        }
    }
}
