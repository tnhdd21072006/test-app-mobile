package com.example.azotamini.teacher.teacher;

/**
 * Lớp tiện ích kiểm tra và phân tích thời lượng bài thi (tính bằng phút).
 */
final class ExamDuration {
    private ExamDuration() {}

    /** Phân tích chuỗi số phút nhập từ giao diện, đảm bảo giá trị hợp lệ lớn hơn 0 */
    static int parseMinutes(String input) {
        try {
            int minutes = Integer.parseInt(input.trim());
            // The countdown displays remaining seconds in a signed int.
            return minutes > 0 && minutes <= Integer.MAX_VALUE / 60 ? minutes : 0;
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }
}
