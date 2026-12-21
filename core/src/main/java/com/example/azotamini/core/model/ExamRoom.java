package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class ExamRoom {
    @SerializedName("id")
    public String id;

    @SerializedName("exam_id")
    public String examId;

    @SerializedName("teacher_id")
    public String teacherId;

    @SerializedName("room_name")
    public String roomName;

    @SerializedName("room_code")
    public String roomCode;

    @SerializedName("duration_minutes")
    public int durationMinutes;

    @SerializedName("shuffle_questions")
    public boolean shuffleQuestions;

    @SerializedName("shuffle_options")
    public boolean shuffleOptions;

    @SerializedName("allow_view_answers")
    public boolean allowViewAnswers;

    @SerializedName("is_room_open")
    public Boolean isRoomOpen;

    @SerializedName("is_started")
    public Boolean isStarted;

    @SerializedName("status")
    public String status;

    @SerializedName("created_at")
    public String createdAt;

    public transient String examTitle;

    public boolean isRoomOpen() {
        return Boolean.TRUE.equals(isRoomOpen);
    }

    public boolean isStarted() {
        if (Boolean.TRUE.equals(isStarted)) {
            return true;
        }
        return "IN_PROGRESS".equalsIgnoreCase(status) || "OPEN".equalsIgnoreCase(status);
    }
}
