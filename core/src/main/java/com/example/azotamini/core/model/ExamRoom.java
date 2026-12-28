package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho một phòng thi trắc nghiệm (bảng `exam_rooms`).
 */
public class ExamRoom {
    /** ID phòng thi */
    @SerializedName("id")
    public String id;

    /** ID bài thi tương ứng */
    @SerializedName("exam_id")
    public String examId;

    /** ID giáo viên sở hữu phòng thi */
    @SerializedName("teacher_id")
    public String teacherId;

    /** Tên phòng thi */
    @SerializedName("room_name")
    public String roomName;

    /** Mã tham gia phòng thi (ví dụ: ABC123) */
    @SerializedName("room_code")
    public String roomCode;

    /** Thời lượng thi (tính bằng phút) */
    @SerializedName("duration_minutes")
    public int durationMinutes;

    /** Cấu hình xáo trộn câu hỏi */
    @SerializedName("shuffle_questions")
    public boolean shuffleQuestions;

    /** Cấu hình xáo trộn lựa chọn đáp án */
    @SerializedName("shuffle_options")
    public boolean shuffleOptions;

    /** Cấu hình cho phép sinh viên xem lại đáp án sau khi làm bài */
    @SerializedName("allow_view_answers")
    public boolean allowViewAnswers;

    /** Trạng thái mở/đóng cửa phòng thi cho phép sinh viên vào phòng */
    @SerializedName("is_room_open")
    public Boolean isRoomOpen;

    /** Trạng thái phòng thi đã bắt đầu tính giờ làm bài hay chưa */
    @SerializedName("is_started")
    public Boolean isStarted;

    /** Trạng thái của phòng thi (OPEN, IN_PROGRESS, CLOSED, ...) */
    @SerializedName("status")
    public String status;

    /** Thời điểm tạo phòng thi */
    @SerializedName("created_at")
    public String createdAt;

    /** Tiêu đề đề thi (trường tạm để hiển thị UI) */
    public transient String examTitle;

    /** Kiểm tra xem phòng thi có đang mở cửa không */
    public boolean isRoomOpen() {
        return Boolean.TRUE.equals(isRoomOpen);
    }

    /** Kiểm tra xem phòng thi đã bắt đầu làm bài chưa */
    public boolean isStarted() {
        if (Boolean.TRUE.equals(isStarted)) {
            return true;
        }
        return "IN_PROGRESS".equalsIgnoreCase(status) || "OPEN".equalsIgnoreCase(status);
    }
}
