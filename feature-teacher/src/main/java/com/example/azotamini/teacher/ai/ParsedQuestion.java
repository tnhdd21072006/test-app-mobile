package com.example.azotamini.teacher.ai;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class ParsedQuestion {
    @SerializedName("content")
    public String content;
    
    @SerializedName("options")
    public List<ParsedOption> options;
}
