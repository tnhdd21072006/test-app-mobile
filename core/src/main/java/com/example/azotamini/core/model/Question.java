package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class Question {
    @SerializedName("id")
    public String id;
    
    @SerializedName("exam_id")
    public String examId;
    
    @SerializedName("content")
    public String content;
    
    @SerializedName("order_index")
    public int orderIndex;
    
    @SerializedName("options")
    public List<Option> options;
}
