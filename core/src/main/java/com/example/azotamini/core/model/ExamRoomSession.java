package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho một phiên thi đã kết thúc / tổng kết báo cáo phòng thi (bảng `exam_room_sessions`).
 */
public class ExamRoomSession {
    /** ID phiên phòng thi */
    @SerializedName("id")
    public String id;

    /** ID bài thi tương ứng */
    @SerializedName("exam_id")
    public String examId;

    /** ID giáo viên quản lý phiên thi */
    @SerializedName("teacher_id")
    public String teacherId;

    /** Tiêu đề bài thi */
    @SerializedName("exam_title")
    public String examTitle;

    /** Tên phòng thi */
    @SerializedName("room_name")
    public String roomName;

    /** Mã phòng thi */
    @SerializedName("room_code")
    public String roomCode;

    /** Thời lượng thi (phút) */
    @SerializedName("duration_minutes")
    public int durationMinutes;

    /** Tổng số câu hỏi */
    @SerializedName("total_questions")
    public int totalQuestions;

    /** Tổng số thí sinh tham gia */
    @SerializedName("total_participants")
    public int totalParticipants;

    /** Tổng số thí sinh đã nộp bài */
    @SerializedName("total_submitted")
    public int totalSubmitted;

    /** Điểm trung bình cả lớp trong phiên thi */
    @SerializedName("avg_score")
    public Double avgScore;

    /** Điểm số cao nhất đạt được trong phiên */
    @SerializedName("highest_score")
    public Double highestScore;

    /** Điểm số thấp nhất trong phiên */
    @SerializedName("lowest_score")
    public Double lowestScore;

    /** Tổng số lượt vi phạm chuyển tab ghi nhận trong phiên */
    @SerializedName("total_violations")
    public int totalViolations;

    /** Trạng thái phiên thi (ENDED, CLOSED, ...) */
    @SerializedName("status")
    public String status;

    /** Mốc thời gian phiên thi kết thúc */
    @SerializedName("ended_at")
    public String endedAt;

    public ExamRoomSession() {}
}
