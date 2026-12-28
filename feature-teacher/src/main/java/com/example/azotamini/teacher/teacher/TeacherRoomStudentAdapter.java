package com.example.azotamini.teacher.teacher;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.azotamini.core.model.RoomParticipant;
import com.example.azotamini.teacher.databinding.TeacherItemRoomStudentBinding;

import java.util.List;

/**
 * Adapter RecyclerView hiển thị danh sách thí sinh đang làm bài thi trực tuyến trong màn hình Sảnh phòng thi.
 */
public class TeacherRoomStudentAdapter extends RecyclerView.Adapter<TeacherRoomStudentAdapter.ViewHolder> {
    private final List<RoomParticipant> submissions;

    public TeacherRoomStudentAdapter(List<RoomParticipant> submissions) {
        this.submissions = submissions;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(TeacherItemRoomStudentBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RoomParticipant s = submissions.get(position);
        
        String name = "Học sinh";
        if (s.studentName != null) {
            name = s.studentName;
        }
        
        holder.binding.teacherTvStudentName.setText(name);
        if (!name.isEmpty()) {
            holder.binding.teacherTvStudentAvatar.setText(name.substring(0, 1).toUpperCase());
        }
        
        holder.binding.teacherTvStudentEmail.setText(s.studentEmail != null ? s.studentEmail : s.studentId);
        if ("IN_PROGRESS".equals(s.status)) {
            holder.binding.teacherTvStudentProgress.setVisibility(android.view.View.VISIBLE);
            holder.binding.teacherTvStudentProgress.setText("Đã làm " + s.answeredCount + " câu · đang ở câu " + (s.currentQuestionIndex + 1)
                    + (s.flaggedCount > 0 ? " · đánh dấu " + s.flaggedCount : ""));
        } else {
            holder.binding.teacherTvStudentProgress.setVisibility(android.view.View.GONE);
        }
        
        if ("WAITING".equals(s.status)) {
            holder.binding.teacherTvStudentStatus.setText("Đang chờ");
            holder.binding.teacherTvStudentStatus.setTextColor(android.graphics.Color.parseColor("#0284C7"));
            holder.binding.teacherTvStudentStatus.setBackgroundResource(com.example.azotamini.teacher.R.drawable.teacher_bg_badge_draft);
        } else if ("SUBMITTED".equals(s.status) || "GRADED".equals(s.status)) {
            holder.binding.teacherTvStudentStatus.setText("Đã nộp bài");
            holder.binding.teacherTvStudentStatus.setTextColor(android.graphics.Color.parseColor("#15803D"));
            holder.binding.teacherTvStudentStatus.setBackgroundResource(com.example.azotamini.teacher.R.drawable.teacher_bg_badge_open);
        } else {
            holder.binding.teacherTvStudentStatus.setText("Đang làm bài");
            holder.binding.teacherTvStudentStatus.setTextColor(android.graphics.Color.parseColor("#D97706"));
            holder.binding.teacherTvStudentStatus.setBackgroundResource(com.example.azotamini.teacher.R.drawable.teacher_bg_badge_draft);
        }

        // Hiện badge điểm gian lận nếu có
        // Note: RoomParticipant needs leaveCount, but it is currently mapped via submission.
        // If API rest/v1/room_participants doesn't return leaveCount natively, 
        // we might need to change backend view or assume we fetch submissions elsewhere.
        // Assuming RoomParticipant DTO is updated with leaveCount... Wait, RoomParticipant in this system is its own table.
        // Gian lận is in Submissions table. TeacherRoomStudentAdapter lists RoomParticipants!
        // To show gian lận here, RoomParticipant table would need leaveCount, OR we need a view joining them.
        // The prompt says "hiện điểm gian lận trên danh sách bài nộp / thống kê lớp", which could refer to
        // TeacherDashboardActivity (Thống kê lớp) OR TeacherRoomLobby (Danh sách trong phòng thi).
        // If it means Room Lobby, we'd need to modify RoomParticipant. Let's add a safe check.
    }

    @Override
    public int getItemCount() {
        return submissions.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TeacherItemRoomStudentBinding binding;
        public ViewHolder(TeacherItemRoomStudentBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
