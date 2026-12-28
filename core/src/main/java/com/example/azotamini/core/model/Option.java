package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho một phương án/lựa chọn đáp án của câu hỏi (bảng `options`).
 */
public class Option {
    /** ID lựa chọn đáp án */
    @SerializedName("id")
    public String id;
    
    /** ID câu hỏi sở hữu đáp án này */
    @SerializedName("question_id")
    public String questionId;
    
    /** Nội dung văn bản của đáp án */
    @SerializedName("content")
    public String content;
    
    /** Đánh dấu xem đây có phải là đáp án đúng hay không */
    @SerializedName("is_correct")
    public Boolean isCorrect;
}
