package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho thông tin một đề thi trắc nghiệm (bảng `exams`).
 */
public class Exam {
    /** ID đề thi */
    @SerializedName("id")
    public String id;
    
    /** ID giáo viên tạo đề thi */
    @SerializedName("teacher_id")
    public String teacherId;
    
    /** Tiêu đề bài thi */
    @SerializedName("title")
    public String title;

    /** Tên phòng thi tương ứng */
    @SerializedName("room_name")
    public String roomName;
    
    /** Mô tả chi tiết đề thi */
    @SerializedName("description")
    public String description;
    
    /** Mã tham gia thi (Exam Code) */
    @SerializedName("exam_code")
    public String examCode;
    
    /** Thời gian làm bài tính bằng phút */
    @SerializedName("duration_minutes")
    public int durationMinutes;
    
    /** Trạng thái bài thi (OPEN, IN_PROGRESS, CLOSED, ...) */
    @SerializedName("status")
    public String status;

    /** Trạng thái phòng thi có đang mở không */
    @SerializedName("is_room_open")
    public Boolean isRoomOpen;

    /** Trạng thái thi đã bắt đầu chưa */
    @SerializedName("is_started")
    public Boolean isStarted;
    
    /** Cấu hình xáo trộn danh sách câu hỏi */
    @SerializedName("shuffle_questions")
    public boolean shuffleQuestions;
    
    /** Cấu hình xáo trộn thứ tự các lựa chọn đáp án */
    @SerializedName("shuffle_options")
    public boolean shuffleOptions;
    
    /** Cấu hình cho phép sinh viên xem đáp án sau khi làm bài */
    @SerializedName("allow_view_answers")
    public boolean allowViewAnswers;
    
    /** Mốc thời gian tạo đề thi */
    @SerializedName("created_at")
    public String createdAt;

    /** Kiểm tra phòng thi có đang mở không */
    public boolean isRoomOpen() {
        if (isRoomOpen != null) {
            return isRoomOpen;
        }
        return examCode != null && !examCode.trim().isEmpty() && !"CLOSED".equalsIgnoreCase(status);
    }

    /** Kiểm tra xem bài thi đã bắt đầu chưa */
    public boolean isStarted() {
        if (isStarted != null) {
            return isStarted;
        }
        return "IN_PROGRESS".equalsIgnoreCase(status) || "OPEN".equalsIgnoreCase(status);
    }
}
