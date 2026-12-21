package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class Exam {
    @SerializedName("id")
    public String id;
    
    @SerializedName("teacher_id")
    public String teacherId;
    
    @SerializedName("title")
    public String title;

    @SerializedName("room_name")
    public String roomName;
    
    @SerializedName("description")
    public String description;
    
    @SerializedName("exam_code")
    public String examCode;
    
    @SerializedName("duration_minutes")
    public int durationMinutes;
    
    @SerializedName("status")
    public String status;

    @SerializedName("is_room_open")
    public Boolean isRoomOpen;

    @SerializedName("is_started")
    public Boolean isStarted;
    
    @SerializedName("shuffle_questions")
    public boolean shuffleQuestions;
    
    @SerializedName("shuffle_options")
    public boolean shuffleOptions;
    
    @SerializedName("allow_view_answers")
    public boolean allowViewAnswers;
    
    @SerializedName("created_at")
    public String createdAt;

    public boolean isRoomOpen() {
        if (isRoomOpen != null) {
            return isRoomOpen;
        }
        return examCode != null && !examCode.trim().isEmpty() && !"CLOSED".equalsIgnoreCase(status);
    }

    public boolean isStarted() {
        if (isStarted != null) {
            return isStarted;
        }
        return "IN_PROGRESS".equalsIgnoreCase(status) || "OPEN".equalsIgnoreCase(status);
    }
}
