package com.example.azotamini.teacher.teacher;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;

import java.util.List;

final class ExamValidation {
    private ExamValidation() {}

    /** Returns an error message when an exam cannot be opened or started, or null when valid. */
    static String validateForRoom(List<Question> questions) {
        if (questions == null || questions.isEmpty()) {
            return "Đề thi phải có ít nhất 1 câu hỏi";
        }
        for (int i = 0; i < questions.size(); i++) {
            Question question = questions.get(i);
            int number = i + 1;
            if (question == null || question.options == null) {
                return "Câu " + number + " phải có ít nhất 2 đáp án";
            }
            int validOptions = 0;
            int correctCount = 0;
            for (Option option : question.options) {
                if (option == null) continue;
                if (question.id != null && option.questionId != null && !question.id.equals(option.questionId)) {
                    continue;
                }
                validOptions++;
                if (Boolean.TRUE.equals(option.isCorrect)) {
                    correctCount++;
                }
            }
            if (validOptions < 2) {
                return "Câu " + number + " phải có ít nhất 2 đáp án";
            }
            if (correctCount != 1) {
                return "Câu " + number + " phải có đúng 1 đáp án đúng";
            }
        }
        return null;
    }
}
