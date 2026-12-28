package com.example.azotamini.core.utils;

import android.util.Log;

import java.text.SimpleDateFormat;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Lớp tiện ích xử lý thời gian và định dạng ngày giờ.
 * Hỗ trợ chuyển đổi chuỗi thời gian UTC ISO-8601 sang múi giờ Việt Nam (Asia/Ho_Chi_Minh),
 * tính khoảng thời gian chênh lệch giữa hai mốc và parse thời gian ra Epoch milliseconds.
 */
public class DateTimeUtils {

    private static final String TAG = "DateTimeDebug";

    /**
     * Lấy thời gian hiện tại định dạng ISO-8601 UTC.
     *
     * @return Chuỗi thời gian hiện tại UTC (ví dụ: "2026-12-28T15:30:00.000Z")
     */
    public static String nowUtcIso() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date());
    }

    /**
     * Định dạng chuỗi ngày giờ ISO sang giờ Việt Nam (Asia/Ho_Chi_Minh) theo mẫu pattern tùy chọn.
     *
     * @param isoString Chuỗi thời gian chuẩn ISO-8601
     * @param pattern   Định dạng hiển thị mong muốn (mặc định "dd/MM/yyyy HH:mm:ss")
     * @return Chuỗi ngày giờ đã định dạng theo múi giờ Việt Nam
     */
    public static String formatVietnamDateTime(String isoString, String pattern) {
        if (isoString == null || isoString.trim().isEmpty()) {
            return "--";
        }
        String s = isoString.trim().replace(" ", "T");

        String fmtPattern = (pattern == null || pattern.isEmpty()) ? "dd/MM/yyyy HH:mm:ss" : pattern;

        try {
            String norm = s;
            if (!norm.contains("Z") && !norm.contains("+") && !norm.contains("-")) {
                norm = norm + "Z";
            }
            ZonedDateTime zdt = java.time.OffsetDateTime.parse(norm)
                    .atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh"));
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(fmtPattern, Locale.US);
            return zdt.format(formatter);
        } catch (Throwable t) {
            Log.w(TAG, "OffsetDateTime parse failed for '" + isoString + "', trying SimpleDateFormat fallback", t);
        }

        try {
            String clean = s;
            int dotIdx = clean.indexOf('.');
            if (dotIdx != -1) {
                int tzIdx = -1;
                for (int i = dotIdx + 1; i < clean.length(); i++) {
                    char c = clean.charAt(i);
                    if (c == 'Z' || c == '+' || c == '-') {
                        tzIdx = i;
                        break;
                    }
                }
                if (tzIdx != -1) {
                    String millis = clean.substring(dotIdx + 1, tzIdx);
                    if (millis.length() > 3) {
                        millis = millis.substring(0, 3);
                    }
                    clean = clean.substring(0, dotIdx + 1) + millis + clean.substring(tzIdx);
                }
            }

            SimpleDateFormat inFormat;
            if (clean.contains(".")) {
                if (clean.endsWith("Z")) {
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
                } else if (clean.contains("+") || clean.contains("-")) {
                    clean = clean.replaceAll("([+-]\\d{2}):(\\d{2})$", "$1$2");
                    clean = clean.replaceAll("([+-]\\d{2})$", "$100");
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US);
                } else {
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US);
                }
            } else {
                if (clean.endsWith("Z")) {
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                } else if (clean.contains("+") || clean.contains("-")) {
                    clean = clean.replaceAll("([+-]\\d{2}):(\\d{2})$", "$1$2");
                    clean = clean.replaceAll("([+-]\\d{2})$", "$100");
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US);
                } else {
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
                }
            }
            inFormat.setTimeZone(TimeZone.getTimeZone("UTC"));

            Date date = inFormat.parse(clean);
            if (date != null) {
                SimpleDateFormat outFormat = new SimpleDateFormat(fmtPattern, Locale.US);
                outFormat.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
                return outFormat.format(date);
            }
        } catch (Exception e) {
            Log.w(TAG, "SimpleDateFormat fallback failed for '" + isoString + "'", e);
        }

        return isoString;
    }

    /**
     * Tính toán và trả về chuỗi văn bản mô tả thời gian chênh lệch (ví dụ: "15 phút", "1 giờ 20 phút") giữa 2 mốc ISO.
     *
     * @param startIso Mốc thời gian bắt đầu (ISO)
     * @param endIso   Mốc thời gian kết thúc (ISO)
     * @return Chuỗi mô tả khoảng thời gian (ví dụ: "45 giây", "12 phút", "1 giờ 10 phút")
     */
    public static String formatDurationBetween(String startIso, String endIso) {
        if (startIso == null || startIso.trim().isEmpty() || endIso == null || endIso.trim().isEmpty()) {
            return "--";
        }
        long startMs = parseToEpochMillis(startIso);
        long endMs = parseToEpochMillis(endIso);
        if (startMs <= 0 || endMs <= 0) {
            return "--";
        }
        if (endMs < startMs) {
            long skewMs = startMs - endMs;
            Log.w(TAG, "formatDurationBetween: endMs < startMs! startIso=" + startIso + ", endIso=" + endIso + ", skewMs=" + skewMs);
            if (skewMs <= 10_000L) {
                return "0 giây";
            }
            return "--";
        }

        long diffSecs = (endMs - startMs) / 1000;
        if (diffSecs < 60) {
            return diffSecs + " giây";
        } else if (diffSecs < 3600) {
            long minutes = diffSecs / 60;
            long secs = diffSecs % 60;
            if (secs == 0) {
                return minutes + " phút";
            } else {
                return minutes + " phút " + secs + " giây";
            }
        } else {
            long hours = diffSecs / 3600;
            long remSecs = diffSecs % 3600;
            long minutes = remSecs / 60;
            return hours + " giờ " + minutes + " phút";
        }
    }

    /**
     * Phân tích chuỗi ISO-8601 thành mốc thời gian Unix Epoch Milliseconds.
     *
     * @param isoString Chuỗi thời gian ISO
     * @return Thời gian dạng Epoch Milliseconds (Long) hoặc null nếu không thể parse
     */
    public static Long parseIsoToEpochMillis(String isoString) {
        if (isoString == null || isoString.trim().isEmpty()) return null;
        String s = isoString.trim().replace(" ", "T");

        try {
            String norm = s;
            if (!norm.contains("Z") && !norm.contains("+") && !norm.contains("-")) {
                norm = norm + "Z";
            }
            return java.time.OffsetDateTime.parse(norm).toInstant().toEpochMilli();
        } catch (Throwable ignored) {
        }

        try {
            String clean = s;
            int dotIdx = clean.indexOf('.');
            if (dotIdx != -1) {
                int tzIdx = -1;
                for (int i = dotIdx + 1; i < clean.length(); i++) {
                    char c = clean.charAt(i);
                    if (c == 'Z' || c == '+' || c == '-') {
                        tzIdx = i;
                        break;
                    }
                }
                if (tzIdx != -1) {
                    String millis = clean.substring(dotIdx + 1, tzIdx);
                    if (millis.length() > 3) {
                        millis = millis.substring(0, 3);
                    }
                    clean = clean.substring(0, dotIdx + 1) + millis + clean.substring(tzIdx);
                }
            }

            SimpleDateFormat inFormat;
            if (clean.contains(".")) {
                if (clean.endsWith("Z")) {
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
                } else if (clean.contains("+") || clean.contains("-")) {
                    clean = clean.replaceAll("([+-]\\d{2}):(\\d{2})$", "$1$2");
                    clean = clean.replaceAll("([+-]\\d{2})$", "$100");
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US);
                } else {
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US);
                }
            } else {
                if (clean.endsWith("Z")) {
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                } else if (clean.contains("+") || clean.contains("-")) {
                    clean = clean.replaceAll("([+-]\\d{2}):(\\d{2})$", "$1$2");
                    clean = clean.replaceAll("([+-]\\d{2})$", "$100");
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US);
                } else {
                    inFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
                }
            }
            inFormat.setTimeZone(TimeZone.getTimeZone("UTC"));

            Date date = inFormat.parse(clean);
            return date != null ? date.getTime() : null;
        } catch (Exception ignored) {
        }

        return null;
    }

    private static long parseToEpochMillis(String isoString) {
        Long val = parseIsoToEpochMillis(isoString);
        return val != null ? val : -1;
    }
}
