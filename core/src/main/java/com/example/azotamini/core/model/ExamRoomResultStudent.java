package com.example.azotamini.core.model;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

/**
 * Model kết quả thi chi tiết của từng sinh viên lưu theo phiên phòng thi (bảng `exam_room_result_students`).
 */
public class ExamRoomResultStudent {
    /** ID bản ghi kết quả */
    @SerializedName("id")
    public String id;

    /** ID phiên phòng thi tương ứng */
    @SerializedName("session_id")
    public String sessionId;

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

    /** Trạng thái làm bài (SUBMITTED, ABSENT, IN_PROGRESS, ...) */
    @SerializedName("status")
    public String status;

    /** ID lượt nộp bài (Submission) */
    @SerializedName("submission_id")
    public String submissionId;

    /** Điểm số đạt được */
    @SerializedName("score")
    public Double score;

    /** Số câu trả lời đúng */
    @SerializedName("total_correct")
    public Integer totalCorrect;

    /** Tổng số câu hỏi */
    @SerializedName("total_questions")
    public Integer totalQuestions;

    /** Số lần chuyển tab/thoát ứng dụng */
    @SerializedName("leave_count")
    public Integer leaveCount;

    /** Mốc thời gian bắt đầu làm bài */
    @SerializedName("started_at")
    public String startedAt;

    /** Mốc thời gian nộp bài */
    @SerializedName("submitted_at")
    public String submittedAt;

    /** Dữ liệu JSON chứa lịch sử gian lận */
    @SerializedName("cheat_logs_json")
    public JsonElement cheatLogsJson;

    /** Dữ liệu JSON chứa các câu trả lời chi tiết */
    @SerializedName("answers_json")
    public JsonElement answersJson;

    public ExamRoomResultStudent() {}
}
