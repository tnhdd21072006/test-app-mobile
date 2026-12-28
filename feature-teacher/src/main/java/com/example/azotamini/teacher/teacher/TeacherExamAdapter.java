package com.example.azotamini.teacher.teacher;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.model.Exam;
import com.example.azotamini.core.model.ExamRoom;
import com.example.azotamini.teacher.databinding.TeacherItemExamBinding;

import java.util.List;

/**
 * Adapter RecyclerView hiển thị danh sách các đề thi và phòng thi do giáo viên quản lý trong Dashboard.
 */
public class TeacherExamAdapter extends RecyclerView.Adapter<TeacherExamAdapter.ExamViewHolder> {

    private final List<Exam> exams;
    private List<ExamRoom> rooms;
    private final OnExamClickListener listener;
    private boolean isRoomTab = false;

    public interface OnExamClickListener {
        void onExamClick(Exam exam);
        void onDeleteClick(Exam exam);
        void onRoomClick(ExamRoom room);
    }

    public TeacherExamAdapter(List<Exam> exams, OnExamClickListener listener) {
        this.exams = exams;
        this.listener = listener;
    }

    public void setRoomTab(boolean isRoomTab) {
        this.isRoomTab = isRoomTab;
        notifyDataSetChanged();
    }

    public void setRooms(List<ExamRoom> rooms) {
        this.rooms = rooms;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ExamViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        TeacherItemExamBinding binding = TeacherItemExamBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ExamViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ExamViewHolder holder, int position) {
        if (isRoomTab && rooms != null) {
            ExamRoom room = rooms.get(position);
            holder.bindRoom(room);
        } else if (position < exams.size()) {
            Exam exam = exams.get(position);
            holder.bind(exam);
        }
    }

    @Override
    public int getItemCount() {
        if (isRoomTab) {
            return rooms != null ? rooms.size() : 0;
        }
        return exams.size();
    }

    class ExamViewHolder extends RecyclerView.ViewHolder {
        private final TeacherItemExamBinding binding;

        public ExamViewHolder(@NonNull TeacherItemExamBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bindRoom(ExamRoom room) {
            binding.teacherTvDuration.setText(room.durationMinutes + " phút");

            String config = "";
            if (room.shuffleQuestions) config += "Trộn CH ";
            if (room.shuffleOptions) config += "Trộn ĐA";
            binding.teacherTvConfig.setText(config);

            binding.teacherTvExamCode.setText(room.roomCode);

            String roomName = (room.roomName != null && !room.roomName.trim().isEmpty()) ? room.roomName : room.examTitle;
            binding.teacherTvExamTitle.setText(roomName);

            if (room.roomName != null && !room.roomName.trim().isEmpty() && room.examTitle != null) {
                binding.teacherTvExamSubtitle.setText("Đề: " + room.examTitle);
                binding.teacherTvExamSubtitle.setVisibility(View.VISIBLE);
            } else {
                binding.teacherTvExamSubtitle.setVisibility(View.GONE);
            }

            // Badge 1: Mở / Đóng
            binding.teacherTvStatusBadge.setVisibility(View.VISIBLE);
            if (room.isRoomOpen()) {
                binding.teacherTvStatusBadge.setText("Mở");
                binding.teacherTvStatusBadge.setBackgroundColor(Color.parseColor("#E8F5E9"));
                binding.teacherTvStatusBadge.setTextColor(Color.parseColor("#2E7D32"));
            } else {
                binding.teacherTvStatusBadge.setText("Đóng");
                binding.teacherTvStatusBadge.setBackgroundColor(Color.parseColor("#FFEBEE"));
                binding.teacherTvStatusBadge.setTextColor(Color.parseColor("#C62828"));
            }

            // Badge 2: Chưa bắt đầu / Đã bắt đầu
            binding.teacherTvStartBadge.setVisibility(View.VISIBLE);
            if (room.isStarted()) {
                binding.teacherTvStartBadge.setText("Đã bắt đầu");
                binding.teacherTvStartBadge.setBackgroundColor(Color.parseColor("#E3F2FD"));
                binding.teacherTvStartBadge.setTextColor(Color.parseColor("#1565C0"));
            } else {
                binding.teacherTvStartBadge.setText("Chưa bắt đầu");
                binding.teacherTvStartBadge.setBackgroundColor(Color.parseColor("#FFF3E0"));
                binding.teacherTvStartBadge.setTextColor(Color.parseColor("#E65100"));
            }

            binding.teacherLlExamCodeContainer.setVisibility(View.VISIBLE);
            binding.teacherTvConfig.setVisibility(View.VISIBLE);

            binding.teacherIvCopy.setOnClickListener(v -> {
                ClipboardManager clipboard = (ClipboardManager) v.getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip = ClipData.newPlainText("Mã phòng", room.roomCode);
                clipboard.setPrimaryClip(clip);
                Toast.makeText(v.getContext(), "Đã copy mã: " + room.roomCode, Toast.LENGTH_SHORT).show();
            });

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) listener.onRoomClick(room);
            });

            binding.getRoot().setOnLongClickListener(null);
        }

        public void bind(Exam exam) {
            binding.teacherTvDuration.setText(exam.durationMinutes + " phút");

            String config = "";
            if (exam.shuffleQuestions) config += "Trộn CH ";
            if (exam.shuffleOptions) config += "Trộn ĐA";
            binding.teacherTvConfig.setText(config);

            binding.teacherTvExamCode.setText(exam.examCode);

            binding.teacherTvExamTitle.setText(exam.title);
            binding.teacherTvExamSubtitle.setVisibility(View.GONE);
            binding.teacherTvStatusBadge.setVisibility(View.GONE);
            binding.teacherTvStartBadge.setVisibility(View.GONE);
            binding.teacherLlExamCodeContainer.setVisibility(View.GONE);
            binding.teacherTvConfig.setVisibility(View.GONE);

            binding.teacherIvCopy.setOnClickListener(v -> {
                ClipboardManager clipboard = (ClipboardManager) v.getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip = ClipData.newPlainText("Mã phòng", exam.examCode);
                clipboard.setPrimaryClip(clip);
                Toast.makeText(v.getContext(), "Đã copy mã: " + exam.examCode, Toast.LENGTH_SHORT).show();
            });

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) listener.onExamClick(exam);
            });

            binding.getRoot().setOnLongClickListener(null);
        }
    }
}
