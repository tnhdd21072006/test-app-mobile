package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho nhật ký vi phạm/chuyển tab trong lúc làm bài thi (bảng `cheat_logs`).
 */
public class CheatLog {
    /** ID bản ghi gian lận */
    @SerializedName("id")
    public String id;
    
    /** ID bài nộp (Submission) liên quan */
    @SerializedName("submission_id")
    public String submissionId;
    
    /** Mốc thời gian rời khỏi ứng dụng/chuyển tab (ISO string) */
    @SerializedName("left_at")
    public String leftAt;
    
    /** Mốc thời gian quay lại màn hình làm bài (ISO string) */
    @SerializedName("returned_at")
    public String returnedAt;
    
    /** Thời gian ở ngoài ứng dụng (tính bằng giây) */
    @SerializedName("duration_seconds")
    public Integer durationSeconds;
    
    /** Ghi chú vi phạm */
    @SerializedName("note")
    public String note;

    /** Loại vi phạm (ví dụ: TAB_SWITCH, LEAVE_APP, v.v.) */
    @SerializedName("violation_type")
    public String violationType;

    /** ID bài thi */
    @SerializedName("exam_id")
    public String examId;

    /** Mã phòng thi */
    @SerializedName("room_code")
    public String roomCode;

    /** ID sinh viên vi phạm */
    @SerializedName("student_id")
    public String studentId;

    /** Mốc thời gian ghi nhận bản ghi */
    @SerializedName("created_at")
    public String createdAt;
}
