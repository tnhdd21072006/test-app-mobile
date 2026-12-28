package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

/**
 * Model đại diện cho phiên làm việc hiện tại của người dùng (bảng `user_sessions`).
 * Dùng cho tính năng bảo vệ đăng nhập đơn thiết bị (Single Session Guard).
 */
public class UserSession {
    /** ID người dùng */
    @SerializedName("user_id")
    public String userId;

    /** ID ngẫu nhiên đại diện cho phiên đang hoạt động trên thiết bị */
    @SerializedName("active_session_id")
    public String activeSessionId;

    /** Tên/nhãn thiết bị (ví dụ: "Samsung Galaxy S21") */
    @SerializedName("device_label")
    public String deviceLabel;

    /** Mốc thời gian cập nhật phiên gần nhất */
    @SerializedName("updated_at")
    public String updatedAt;
}
