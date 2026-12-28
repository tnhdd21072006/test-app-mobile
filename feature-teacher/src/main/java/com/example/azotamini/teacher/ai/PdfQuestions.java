package com.example.azotamini.teacher.ai;

import com.example.azotamini.core.utils.QuestionText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lớp tiện ích kiểm tra và chuẩn hóa các câu hỏi trắc nghiệm sau khi trích xuất từ file PDF.
 * Đảm bảo mỗi câu hỏi đủ 4 đáp án A-D và kiểm tra các lỗi thiếu nội dung, trùng lặp.
 */
public final class PdfQuestions {
    private PdfQuestions() {}

    /** Chuẩn hóa danh sách câu hỏi: lọc bỏ tiền tố "Câu X:", đảm bảo đủ 4 phương án A–D */
    public static void prepare(List<ParsedQuestion> questions) {
        for (ParsedQuestion q : questions) {
            if (q == null) throw new IllegalArgumentException("Câu hỏi không hợp lệ");
            q.content = QuestionText.withoutNumber(q.content).trim();
            q.options = q.options == null ? new ArrayList<>() : new ArrayList<>(q.options);
            while (q.options.size() < 4) q.options.add(new ParsedOption());
            int correct = 0;
            for (int i = 0; i < q.options.size(); i++) {
                if (q.options.get(i) == null) q.options.set(i, new ParsedOption());
                ParsedOption option = q.options.get(i);
                option.content = option.content == null ? "" : option.content.trim();
                if (Boolean.TRUE.equals(option.isCorrect)) correct++;
            }
            if (correct != 1) {
                for (ParsedOption option : q.options) option.isCorrect = false;
            }
        }
    }

    public static String issue(ParsedQuestion q) {
        if (q.content == null || q.content.trim().isEmpty()) return "thiếu nội dung câu hỏi";
        if (q.options == null || q.options.size() < 4) return "thiếu phương án A–D";
        int correct = 0;
        Set<String> texts = new HashSet<>();
        for (int i = 0; i < q.options.size(); i++) {
            ParsedOption option = q.options.get(i);
            if (option == null || option.content == null || option.content.trim().isEmpty()) {
                return "thiếu nội dung phương án " + (char) ('A' + i);
            }
            if (!texts.add(option.content.trim().replaceAll("\\s+", " "))) return "có phương án trùng nhau";
            if (Boolean.TRUE.equals(option.isCorrect)) correct++;
        }
        return correct == 1 ? null : "cần chọn một đáp án đúng";
    }

    public static String duplicateWarning(List<ParsedQuestion> questions) {
        Map<String, Integer> first = new HashMap<>();
        for (int i = 0; i < questions.size(); i++) {
            String prompt = questions.get(i).content.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            Integer previous = first.putIfAbsent(prompt, i + 1);
            if (previous != null) return "Câu " + previous + " và câu " + (i + 1)
                    + " có cùng nội dung. Bạn muốn giữ cả hai và lưu đề?";
        }
        return null;
    }
}
