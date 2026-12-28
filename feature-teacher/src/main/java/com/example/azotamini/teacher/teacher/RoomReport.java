package com.example.azotamini.teacher.teacher;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Lớp tổng hợp dữ liệu báo cáo thống kê phòng thi (bảng điểm, xếp loại phân phổ điểm, tỷ lệ làm đúng từng câu).
 */
final class RoomReport {
    final String title;
    final String code;
    final List<Object[]> grades = new ArrayList<>();
    final Map<String, QuestionStat> questions = new TreeMap<>();
    final int[] bands = new int[4];
    static final String[] BAND_NAMES = {"Dưới 5", "Từ 5 đến dưới 6,5", "Từ 6,5 đến dưới 8", "Từ 8 đến 10"};
    int submitted;
    int scored;
    int detailed;
    private double sum;
    private double min = Double.POSITIVE_INFINITY;
    private double max = Double.NEGATIVE_INFINITY;

    RoomReport(String title, String code) {
        this.title = title;
        this.code = code;
    }

    void add(String name, String email, boolean complete, Double score, Integer correct,
             Integer total, Integer violations, String start, String end, JsonArray snapshot) {
        grades.add(new Object[]{grades.size() + 1, name, email, complete ? "Đã nộp" : "Chưa nộp",
                score, correct, total, violations, start, end});
        if (!complete) return;
        submitted++;
        if (score != null) {
            sum += score;
            scored++;
            min = Math.min(min, score);
            max = Math.max(max, score);
            bands[score < 5 ? 0 : score < 6.5 ? 1 : score < 8 ? 2 : 3]++;
        }
        if (snapshot == null) return;
        Set<String> seen = new HashSet<>();
        for (JsonElement entry : snapshot) {
            if (!entry.isJsonObject()) continue;
            JsonObject q = entry.getAsJsonObject();
            if (!text(q, "question_id") || !text(q, "is_correct")) continue;
            String id = q.get("question_id").getAsString();
            if (id.isEmpty() || !seen.add(id)) continue;
            String label = text(q, "content") ? q.get("content").getAsString() : "";
            QuestionStat stat = questions.computeIfAbsent(id, key -> new QuestionStat(key, label));
            stat.count++;
            if (q.get("is_correct").getAsBoolean()) stat.correct++;
            else if (!text(q, "selected_option_id")) stat.blank++;
        }
        if (!seen.isEmpty()) detailed++;
    }

    private static boolean text(JsonObject q, String key) {
        return q.has(key) && q.get(key).isJsonPrimitive();
    }

    Double average() {
        return scored == 0 ? null : Math.round(sum * 100.0 / scored) / 100.0;
    }

    List<QuestionStat> hardestFirst() {
        List<QuestionStat> list = new ArrayList<>(questions.values());
        list.sort(Comparator.comparingDouble(QuestionStat::percent));
        return list;
    }

    List<Object[]> summary() {
        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[]{"Phòng thi", title});
        rows.add(new Object[]{"Mã phòng", code});
        rows.add(new Object[]{"Tham gia", grades.size()});
        rows.add(new Object[]{"Đã nộp", submitted});
        rows.add(new Object[]{"Chưa nộp", grades.size() - submitted});
        rows.add(new Object[]{"Có điểm", scored});
        rows.add(new Object[]{"Điểm trung bình", average()});
        rows.add(new Object[]{"Cao nhất", scored == 0 ? null : max});
        rows.add(new Object[]{"Thấp nhất", scored == 0 ? null : min});
        for (int i = 0; i < bands.length; i++) rows.add(new Object[]{BAND_NAMES[i], bands[i]});
        rows.add(new Object[]{"Có chi tiết câu hỏi", detailed});
        return rows;
    }

    static final class QuestionStat {
        final String id;
        final String label;
        int count;
        int correct;
        int blank;
        QuestionStat(String id, String label) {
            this.id = id;
            this.label = label;
        }
        double percent() { return 100.0 * correct / count; }
        int wrong() { return count - correct - blank; }
    }
}
