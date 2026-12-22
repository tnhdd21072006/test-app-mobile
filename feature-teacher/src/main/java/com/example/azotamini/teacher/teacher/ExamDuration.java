package com.example.azotamini.teacher.teacher;

final class ExamDuration {
    private ExamDuration() {}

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
