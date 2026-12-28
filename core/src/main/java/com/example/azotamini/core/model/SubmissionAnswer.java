package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho câu trả lời chi tiết cho từng câu hỏi trong một bài nộp (bảng `submission_answers`).
 */
public class SubmissionAnswer {
    /** ID bản ghi câu trả lời */
    @SerializedName("id")
    public String id;
    
    /** ID bài nộp tương ứng */
    @SerializedName("submission_id")
    public String submissionId;
    
    /** ID câu hỏi được trả lời */
    @SerializedName("question_id")
    public String questionId;
    
    /** ID phương án được sinh viên chọn */
    @SerializedName("selected_option_id")
    public String selectedOptionId;
    
    /** Đánh dấu câu hỏi có được sinh viên đặt cờ phân vân không */
    @SerializedName("is_flagged")
    public Boolean isFlagged;
    
    /** Đánh dấu xem câu trả lời này có chính xác hay không */
    @SerializedName("is_correct")
    public Boolean isCorrect;

    /** Thông tin chi tiết câu hỏi (nếu join query) */
    @SerializedName("questions")
    public Question question;
}
