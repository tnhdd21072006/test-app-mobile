package com.example.azotamini.teacher.ai;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Model đại diện cho một câu hỏi được AI Gemini phân tích và trích xuất thành công từ file PDF.
 */
public class ParsedQuestion {
    /** Nội dung văn bản câu hỏi */
    @SerializedName("content")
    public String content;
    
    /** Danh sách các lựa chọn đáp án đi kèm */
    @SerializedName("options")
    public List<ParsedOption> options;
}
