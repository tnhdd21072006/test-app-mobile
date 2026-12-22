package com.example.azotamini.core.utils;

import java.util.regex.Pattern;

public final class QuestionText {
    private static final Pattern NUMBER_PREFIX = Pattern.compile(
            "(?iu)^\\s*câu\\s+[0-9]+\\s*[.):](?:\\s+|(?=\\p{L}))(?=\\S)");

    private QuestionText() {}

    /** Remove only an explicit source label when the screen supplies its own number. */
    public static String withoutNumber(String content) {
        return content == null ? "" : NUMBER_PREFIX.matcher(content).replaceFirst("");
    }
}
