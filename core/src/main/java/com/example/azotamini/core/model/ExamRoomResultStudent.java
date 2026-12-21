package com.example.azotamini.core.model;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

public class ExamRoomResultStudent {
    @SerializedName("id")
    public String id;

    @SerializedName("session_id")
    public String sessionId;

    @SerializedName("exam_id")
    public String examId;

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

    @SerializedName("submission_id")
    public String submissionId;

    @SerializedName("score")
    public Double score;

    @SerializedName("total_correct")
    public Integer totalCorrect;

    @SerializedName("total_questions")
    public Integer totalQuestions;

    @SerializedName("leave_count")
    public Integer leaveCount;

    @SerializedName("started_at")
    public String startedAt;

    @SerializedName("submitted_at")
    public String submittedAt;

    @SerializedName("cheat_logs_json")
    public JsonElement cheatLogsJson;

    @SerializedName("answers_json")
    public JsonElement answersJson;

    public ExamRoomResultStudent() {}
}
