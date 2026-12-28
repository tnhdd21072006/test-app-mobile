package com.example.azotamini.teacher.teacher;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.view.View;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.ai.ParsedOption;
import com.example.azotamini.teacher.ai.ParsedQuestion;
import com.example.azotamini.teacher.databinding.TeacherItemPreviewOptionBinding;
import com.example.azotamini.teacher.databinding.TeacherItemPreviewQuestionBinding;

import java.util.List;

/**
 * Adapter RecyclerView hiển thị xem trước và cho phép chỉnh sửa trực tiếp các câu hỏi trích xuất bởi AI từ PDF.
 */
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
    public void onViewRecycled(@NonNull ViewHolder holder) {
        holder.boundQuestion = null;
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemCount() {
        return questions.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final TeacherItemPreviewQuestionBinding binding;
        private ParsedQuestion boundQuestion;

        public ViewHolder(@NonNull TeacherItemPreviewQuestionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            binding.teacherEtQContent.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override
                public void afterTextChanged(Editable text) {
                    if (boundQuestion != null) boundQuestion.content = text.toString();
                }
            });
        }

        public void bind(ParsedQuestion question, int position) {
            binding.teacherTvQLabel.setText("Câu " + (position + 1));
            // setText fires the watcher even when RecyclerView rebinds without recycling.
            boundQuestion = null;
            binding.teacherEtQContent.setText(question.content);
            boundQuestion = question;

            binding.teacherIvDelete.setOnClickListener(v -> {
                if (listener != null) listener.onDeleteClick(question);
            });

            renderOptions(question);
        }

        private void renderOptions(ParsedQuestion question) {
            binding.teacherLlOptions.removeAllViews();
            if (question.options == null) return;
            LayoutInflater inflater = LayoutInflater.from(binding.getRoot().getContext());
            for (int i = 0; i < question.options.size(); i++) {
                ParsedOption option = question.options.get(i);
                TeacherItemPreviewOptionBinding row = TeacherItemPreviewOptionBinding.inflate(
                        inflater, binding.teacherLlOptions, false);
                String label = i < 26 ? String.valueOf((char) ('A' + i)) : String.valueOf(i + 1);
                row.teacherOptionCorrect.setText(label);
                row.teacherOptionCorrect.setContentDescription("Chọn " + label + " làm đáp án đúng");
                row.teacherOptionText.setHint("Phương án " + label);
                row.teacherOptionText.setText(option.content);
                row.teacherOptionText.addTextChangedListener(new TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                    @Override public void afterTextChanged(Editable value) {
                        if (boundQuestion == question) option.content = value.toString();
                    }
                });
                row.teacherOptionCorrect.setOnClickListener(v -> {
                    if (boundQuestion != question) return;
                    for (ParsedOption other : question.options) other.isCorrect = other == option;
                    updateCorrectOption(question);
                });
                binding.teacherLlOptions.addView(row.getRoot());
            }
            updateCorrectOption(question);
        }

        private void updateCorrectOption(ParsedQuestion question) {
            for (int i = 0; i < question.options.size(); i++) {
                View row = binding.teacherLlOptions.getChildAt(i);
                boolean correct = Boolean.TRUE.equals(question.options.get(i).isCorrect);
                RadioButton button = row.findViewById(R.id.teacher_option_correct);
                button.setChecked(correct);
                row.setBackgroundResource(correct ? R.drawable.teacher_bg_correct_option
                        : R.drawable.teacher_bg_default_option);
            }
        }
    }
}
