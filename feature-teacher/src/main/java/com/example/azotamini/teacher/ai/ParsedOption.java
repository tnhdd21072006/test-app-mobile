package com.example.azotamini.teacher.ai;

import com.google.gson.annotations.SerializedName;

public class ParsedOption {
    @SerializedName("content")
    public String content;
    
    @SerializedName("is_correct")
    public Boolean isCorrect;
}
