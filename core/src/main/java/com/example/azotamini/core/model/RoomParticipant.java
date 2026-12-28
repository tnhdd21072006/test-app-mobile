package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho thông tin một thí sinh đang tham gia phòng thi trực tuyến (bảng `room_participants`).
 */
public class RoomParticipant {
    /** ID bản ghi tham gia */
    @SerializedName("id")
    public String id;

    /** ID bài thi */
    @SerializedName("exam_id")
    public String examId;

    /** Mã phòng thi */
    @SerializedName("room_code")
    public String roomCode;

    /** ID sinh viên */
    @SerializedName("student_id")
    public String studentId;

    /** Họ tên sinh viên */
    @SerializedName("student_name")
    public String studentName;

    /** Email sinh viên */
    @SerializedName("student_email")
    public String studentEmail;

    /** Trạng thái thí sinh trong phòng (WAITING, DOING, SUBMITTED, ...) */
    @SerializedName("status")
    public String status;

    /** Mốc thời gian sinh viên vào phòng thi */
    @SerializedName("joined_at")
    public String joinedAt;

    /** Chỉ số câu hỏi sinh viên đang làm hiện tại */
    @SerializedName("current_question_index")
    public int currentQuestionIndex;

    /** Số câu hỏi sinh viên đã trả lời */
    @SerializedName("answered_count")
    public int answeredCount;

    /** Số câu hỏi sinh viên đã đánh dấu (flag) */
    @SerializedName("flagged_count")
    public int flaggedCount;

    /** Mốc thời gian tiến độ làm bài được cập nhật lần cuối */
    @SerializedName("progress_updated_at")
    public String progressUpdatedAt;

    /** Mốc thời gian sinh viên bắt đầu làm bài */
    @SerializedName("exam_started_at")
    public String examStartedAt;

    public RoomParticipant() {}
}
