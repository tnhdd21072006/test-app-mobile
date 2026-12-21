package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class ExamRoomSession {
    @SerializedName("id")
    public String id;

    @SerializedName("exam_id")
    public String examId;

    @SerializedName("teacher_id")
    public String teacherId;

    @SerializedName("exam_title")
    public String examTitle;

    @SerializedName("room_name")
    public String roomName;

    @SerializedName("room_code")
    public String roomCode;

    @SerializedName("duration_minutes")
    public int durationMinutes;

    @SerializedName("total_questions")
    public int totalQuestions;

    @SerializedName("total_participants")
    public int totalParticipants;

    @SerializedName("total_submitted")
    public int totalSubmitted;

    @SerializedName("avg_score")
    public Double avgScore;

    @SerializedName("highest_score")
    public Double highestScore;

    @SerializedName("lowest_score")
    public Double lowestScore;

    @SerializedName("total_violations")
    public int totalViolations;

    @SerializedName("status")
    public String status;

    @SerializedName("ended_at")
    public String endedAt;

    public ExamRoomSession() {}
}
