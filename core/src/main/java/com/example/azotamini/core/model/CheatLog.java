package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class CheatLog {
    @SerializedName("id")
    public String id;
    
    @SerializedName("submission_id")
    public String submissionId;
    
    @SerializedName("left_at")
    public String leftAt;
    
    @SerializedName("returned_at")
    public String returnedAt;
    
    @SerializedName("duration_seconds")
    public Integer durationSeconds;
    
    @SerializedName("note")
    public String note;

    @SerializedName("violation_type")
    public String violationType;

    @SerializedName("exam_id")
    public String examId;

    @SerializedName("room_code")
    public String roomCode;

    @SerializedName("student_id")
    public String studentId;

    @SerializedName("created_at")
    public String createdAt;
}
