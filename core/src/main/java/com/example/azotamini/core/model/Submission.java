package com.example.azotamini.core.model;

import com.google.gson.JsonArray;
import com.google.gson.annotations.SerializedName;

public class Submission {
    @SerializedName("id")
    public String id;
    
    @SerializedName("exam_id")
    public String examId;
    
    @SerializedName("student_id")
    public String studentId;
    
    @SerializedName("room_code")
    public String roomCode;

    @SerializedName("room_name")
    public String roomName;

    @SerializedName("shuffle_seed")
    public long shuffleSeed;
    
    @SerializedName("status")
    public String status;
    
    @SerializedName("started_at")
    public String startedAt;
    
    @SerializedName("submitted_at")
    public String submittedAt;
    
    @SerializedName("score")
    public Double score;
    
    @SerializedName("total_correct")
    public Integer totalCorrect;
    
    @SerializedName("total_questions")
    public Integer totalQuestions;
    
    @SerializedName("leave_count")
    public Integer leaveCount;

    @SerializedName("exam_title_snapshot")
    public String examTitleSnapshot;

    @SerializedName("room_name_snapshot")
    public String roomNameSnapshot;

    @SerializedName("room_code_snapshot")
    public String roomCodeSnapshot;

    @SerializedName("allow_review_snapshot")
    public Boolean allowReviewSnapshot;

    @SerializedName("review_snapshot")
    public JsonArray reviewSnapshot;
    
    @SerializedName("exams")
    public Exam exam;
    
    @SerializedName("profiles")
    public UserProfile profile;

    public String getExamTitleSnapshot() {
        return examTitleSnapshot;
    }

    public void setExamTitleSnapshot(String examTitleSnapshot) {
        this.examTitleSnapshot = examTitleSnapshot;
    }

    public String getRoomNameSnapshot() {
        return roomNameSnapshot;
    }

    public void setRoomNameSnapshot(String roomNameSnapshot) {
        this.roomNameSnapshot = roomNameSnapshot;
    }

    public String getRoomCodeSnapshot() {
        return roomCodeSnapshot;
    }

    public void setRoomCodeSnapshot(String roomCodeSnapshot) {
        this.roomCodeSnapshot = roomCodeSnapshot;
    }

    public Boolean getAllowReviewSnapshot() {
        return allowReviewSnapshot;
    }

    public void setAllowReviewSnapshot(Boolean allowReviewSnapshot) {
        this.allowReviewSnapshot = allowReviewSnapshot;
    }

    public JsonArray getReviewSnapshot() {
        return reviewSnapshot;
    }

    public void setReviewSnapshot(JsonArray reviewSnapshot) {
        this.reviewSnapshot = reviewSnapshot;
    }
}
