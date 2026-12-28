package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * Model đại diện cho một câu hỏi trong đề thi (bảng `questions`).
 */
public class Question {
    /** ID câu hỏi */
    @SerializedName("id")
    public String id;
    
    /** ID đề thi chứa câu hỏi này */
    @SerializedName("exam_id")
    public String examId;
    
    /** Nội dung văn bản của câu hỏi */
    @SerializedName("content")
    public String content;
    
    /** Thứ tự hiển thị câu hỏi */
    @SerializedName("order_index")
    public int orderIndex;
    
    /** Danh sách các lựa chọn đáp án tương ứng */
    @SerializedName("options")
    public List<Option> options;
}
