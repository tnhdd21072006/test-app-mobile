package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class SubmissionAnswer {
    @SerializedName("id")
    public String id;
    
    @SerializedName("submission_id")
    public String submissionId;
    
    @SerializedName("question_id")
    public String questionId;
    
    @SerializedName("selected_option_id")
    public String selectedOptionId;
    
    @SerializedName("is_flagged")
    public Boolean isFlagged;
    
    @SerializedName("is_correct")
    public Boolean isCorrect;

    @SerializedName("questions")
    public Question question;
}
