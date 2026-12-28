package com.example.azotamini.student;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.student.R;
import com.example.azotamini.student.databinding.StudentItemHistoryBinding;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter RecyclerView hiển thị danh sách lịch sử bài thi đã làm của sinh viên.
 * Hiển thị tên bài thi, mã phòng, điểm số, thời gian nộp bài và các tag trạng thái.
 */
public class StudentHistoryAdapter extends RecyclerView.Adapter<StudentHistoryAdapter.ViewHolder> {
    private final List<Submission> submissions;
    private final Map<String, String> realRoomNames = new HashMap<>();
    private final OnItemClickListener listener;

    /** Interface xử lý sự kiện khi sinh viên bấm vào 1 bài thi trong lịch sử */
    public interface OnItemClickListener {
        /** Được gọi khi click vào item bài thi trong lịch sử */
        void onItemClick(Submission submission);
    }

    public StudentHistoryAdapter(List<Submission> submissions, OnItemClickListener listener) {
        this.submissions = submissions;
        this.listener = listener;
    }
    
    public void setList(List<Submission> list) {
        this.submissions.clear();
        if (list != null) {
            this.submissions.addAll(list);
        }
        notifyDataSetChanged();
    }

    public void setRealRoomNames(Map<String, String> map) {
        this.realRoomNames.clear();
        if (map != null) {
            this.realRoomNames.putAll(map);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        StudentItemHistoryBinding binding = StudentItemHistoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(submissions.get(position));
    }

    @Override
    public int getItemCount() {
        return submissions.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final StudentItemHistoryBinding binding;

        public ViewHolder(@NonNull StudentItemHistoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Submission s) {
            String roomCode = (s.roomCodeSnapshot != null && !s.roomCodeSnapshot.trim().isEmpty()) ? s.roomCodeSnapshot.trim() :
                    ((s.roomCode != null && !s.roomCode.trim().isEmpty()) ? s.roomCode.trim() :
                    ((s.exam != null && s.exam.examCode != null) ? s.exam.examCode.trim() : ""));

            String examTitle = (s.examTitleSnapshot != null && !s.examTitleSnapshot.trim().isEmpty()) ? s.examTitleSnapshot.trim() :
                    ((s.exam != null && s.exam.title != null) ? s.exam.title.trim() : "");

            String title = null;
            if (!roomCode.isEmpty() && realRoomNames.containsKey(roomCode)) {
                title = realRoomNames.get(roomCode);
            }
            if ((title == null || title.trim().isEmpty()) && s.roomNameSnapshot != null && !s.roomNameSnapshot.trim().isEmpty()) {
                title = s.roomNameSnapshot.trim();
            }
            if ((title == null || title.trim().isEmpty()) && s.roomName != null && !s.roomName.trim().isEmpty()) {
                title = s.roomName.trim();
            }
            if (title == null || title.trim().isEmpty()) {
                title = !examTitle.isEmpty() ? examTitle : (!roomCode.isEmpty() ? "Phòng " + roomCode : "Bài làm");
            }

            String subtitle;
            if (!roomCode.isEmpty()) {
                if (!examTitle.isEmpty() && !examTitle.equalsIgnoreCase(title)) {
                    subtitle = "Mã phòng: " + roomCode + " • Đề: " + examTitle;
                } else {
                    subtitle = "Mã phòng: " + roomCode;
                }
            } else {
                if (!examTitle.isEmpty()) {
                    subtitle = "Đề: " + examTitle;
                } else {
                    subtitle = "";
                }
            }

            binding.tvHistoryTitle.setText(title);
            binding.tvHistoryCode.setText(subtitle);

            if (s.submittedAt != null) {
                binding.tvHistoryTime.setText(DateTimeUtils.formatVietnamDateTime(s.submittedAt, "dd/MM/yyyy HH:mm"));
            }

            if (s.score != null) {
                binding.tvHistoryScore.setText(String.format(java.util.Locale.US, "%.1f", s.score));
                if (s.score >= 5.0) {
                    binding.tvHistoryScore.setBackgroundResource(R.drawable.student_bg_badge_open);
                    binding.tvHistoryScore.setTextColor(Color.parseColor("#15803D"));
                } else {
                    binding.tvHistoryScore.setBackgroundResource(R.drawable.student_bg_badge_closed);
                    binding.tvHistoryScore.setTextColor(Color.parseColor("#B91C1C"));
                }
            } else {
                binding.tvHistoryScore.setText("--");
                binding.tvHistoryScore.setBackgroundResource(R.drawable.student_bg_badge_draft);
                binding.tvHistoryScore.setTextColor(Color.parseColor("#4B5563"));
            }

            int correct = s.totalCorrect != null ? s.totalCorrect : 0;
            int total = s.totalQuestions != null ? s.totalQuestions : 0;
            binding.tvHistoryCorrect.setText(correct + "/" + total + " câu");

            binding.tvHistoryCheat.setVisibility(android.view.View.GONE);

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) listener.onItemClick(s);
            });
        }
    }
}
