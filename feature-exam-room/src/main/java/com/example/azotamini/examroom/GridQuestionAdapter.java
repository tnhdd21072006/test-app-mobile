package com.example.azotamini.examroom;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Map;
import java.util.Set;

/**
 * Adapter RecyclerView hiển thị lưới danh sách câu hỏi trong BottomSheet bài làm.
 * Đổi màu câu hỏi (đã làm / chưa làm) và hiển thị huy hiệu cờ phân vân (uncertain badge).
 */
public class GridQuestionAdapter extends RecyclerView.Adapter<GridQuestionAdapter.ViewHolder> {
    private final int totalQuestions;
    private final Map<String, String> selectedOptions;
    private final Set<String> uncertainIds;
    private final java.util.List<com.example.azotamini.core.model.Question> questions;
    private final OnItemClickListener listener;

    /** Interface xử lý sự kiện khi sinh viên bấm chọn 1 câu hỏi trong lưới câu hỏi */
    public interface OnItemClickListener {
        /** Được gọi khi click vào ô câu hỏi tại vị trí chỉ định */
        void onItemClick(int position);
    }

    /**
     * Khởi tạo GridQuestionAdapter.
     *
     * @param questions       Danh sách các câu hỏi trong đề thi
     * @param selectedOptions Map lưu đáp án đã chọn (QuestionID -> OptionID)
     * @param uncertainIds    Set lưu danh sách ID câu hỏi được gắn cờ phân vân
     * @param listener        Sự kiện click chọn chuyển đến câu hỏi
     */
    public GridQuestionAdapter(java.util.List<com.example.azotamini.core.model.Question> questions, 
                               Map<String, String> selectedOptions, 
                               Set<String> uncertainIds, 
                               OnItemClickListener listener) {
        this.questions = questions;
        this.totalQuestions = questions.size();
        this.selectedOptions = selectedOptions;
        this.uncertainIds = uncertainIds;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.exam_item_grid_question, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        com.example.azotamini.core.model.Question q = questions.get(position);
        holder.tvNumber.setText(String.valueOf(position + 1));
        
        if (selectedOptions.containsKey(q.id)) {
            holder.tvNumber.setBackgroundResource(R.drawable.exam_bg_grid_answered);
            holder.tvNumber.setTextColor(android.graphics.Color.WHITE);
        } else {
            holder.tvNumber.setBackgroundResource(R.drawable.exam_bg_grid_unanswered);
            holder.tvNumber.setTextColor(android.graphics.Color.parseColor("#333333"));
        }
        
        holder.ivUncertain.setVisibility(uncertainIds.contains(q.id) ? View.VISIBLE : View.GONE);
        
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onItemClick(position);
        });
    }

    @Override
    public int getItemCount() {
        return totalQuestions;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvNumber;
        ImageView ivUncertain;
        
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvNumber = itemView.findViewById(R.id.exam_tv_grid_number);
            ivUncertain = itemView.findViewById(R.id.exam_iv_uncertain_badge);
        }
    }
}
