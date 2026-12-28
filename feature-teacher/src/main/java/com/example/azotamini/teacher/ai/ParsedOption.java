package com.example.azotamini.teacher.ai;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho một phương án lựa chọn được trích xuất bởi AI từ file PDF.
 */
public class ParsedOption {
    /** Nội dung văn bản phương án */
    @SerializedName("content")
    public String content;
    
    /** Đánh dấu phương án đúng */
    @SerializedName("is_correct")
    public Boolean isCorrect;
}
