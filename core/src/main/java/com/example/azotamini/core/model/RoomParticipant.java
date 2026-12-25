package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class RoomParticipant {
    @SerializedName("id")
    public String id;

    @SerializedName("exam_id")
    public String examId; // Actually DB says BIGINT, which maps to long or String. Let's use String as other IDs are String. Wait, Prompt says "exam_id (BIGINT, khớp kiểu Exam.id trong :core)". Exam.id is String in Exam.java.

    @SerializedName("room_code")
    public String roomCode;

    @SerializedName("student_id")
    public String studentId;

    @SerializedName("student_name")
    public String studentName;

    @SerializedName("student_email")
    public String studentEmail;

    @SerializedName("status")
    public String status;

    @SerializedName("joined_at")
    public String joinedAt;

    @SerializedName("current_question_index")
    public int currentQuestionIndex;

    @SerializedName("answered_count")
    public int answeredCount;

    @SerializedName("flagged_count")
    public int flaggedCount;

    @SerializedName("progress_updated_at")
    public String progressUpdatedAt;

    @SerializedName("exam_started_at")
    public String examStartedAt;

    public RoomParticipant() {}
}
