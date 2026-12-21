package com.example.azotamini.core.model;

import com.google.gson.annotations.SerializedName;

public class UserSession {
    @SerializedName("user_id")
    public String userId;

    @SerializedName("active_session_id")
    public String activeSessionId;

    @SerializedName("device_label")
    public String deviceLabel;

    @SerializedName("updated_at")
    public String updatedAt;
}
