package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class Option {
    @SerializedName("id")
    public String id;
    
    @SerializedName("question_id")
    public String questionId;
    
    @SerializedName("content")
    public String content;
    
    @SerializedName("is_correct")
    public Boolean isCorrect;
}
