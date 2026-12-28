package com.example.azotamini.core.model;

import com.google.gson.JsonArray;
import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho một lượt làm bài / nộp bài của sinh viên (bảng `submissions`).
 */
public class Submission {
    /** ID bài nộp */
    @SerializedName("id")
    public String id;
    
    /** ID đề thi tương ứng */
    @SerializedName("exam_id")
    public String examId;
    
    /** ID sinh viên làm bài */
    @SerializedName("student_id")
    public String studentId;
    
    /** Mã phòng thi */
    @SerializedName("room_code")
    public String roomCode;

    /** Tên phòng thi */
    @SerializedName("room_name")
    public String roomName;

    /** Seed xáo trộn câu hỏi/đáp án dùng cho sinh viên này */
    @SerializedName("shuffle_seed")
    public long shuffleSeed;
    
    /** Trạng thái bài nộp (IN_PROGRESS, SUBMITTED, GRADED, v.v.) */
    @SerializedName("status")
    public String status;
    
    /** Thời điểm bắt đầu làm bài (ISO string) */
    @SerializedName("started_at")
    public String startedAt;
    
    /** Thời điểm nộp bài (ISO string) */
    @SerializedName("submitted_at")
    public String submittedAt;
    
    /** Tổng điểm bài thi */
    @SerializedName("score")
    public Double score;
    
    /** Số câu trả lời đúng */
    @SerializedName("total_correct")
    public Integer totalCorrect;
    
    /** Tổng số câu hỏi trong bài thi */
    @SerializedName("total_questions")
    public Integer totalQuestions;
    
    /** Số lần thoát/chuyển tab khi đang làm bài */
    @SerializedName("leave_count")
    public Integer leaveCount;

    /** Snapshot tiêu đề bài thi tại thời điểm làm bài */
    @SerializedName("exam_title_snapshot")
    public String examTitleSnapshot;

    /** Snapshot tên phòng thi tại thời điểm làm bài */
    @SerializedName("room_name_snapshot")
    public String roomNameSnapshot;

    /** Snapshot mã phòng thi */
    @SerializedName("room_code_snapshot")
    public String roomCodeSnapshot;

    /** Snapshot cấu hình có cho phép sinh viên xem lại đáp án hay không */
    @SerializedName("allow_review_snapshot")
    public Boolean allowReviewSnapshot;

    /** Snapshot nội dung chi tiết bài làm để sinh viên xem lại */
    @SerializedName("review_snapshot")
    public JsonArray reviewSnapshot;
    
    /** Đối tượng Exam liên quan (nếu join query) */
    @SerializedName("exams")
    public Exam exam;
    
    /** Thông tin hồ sơ sinh viên (nếu join query) */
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
