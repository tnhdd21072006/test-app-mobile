package com.example.azotamini.core.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class QuestionTextTest {
    @Test public void removesOnlyTheLeadingPdfLabel() {
        String text = "Tệp đính kèm bất ngờ từ người gửi không quen biết nên được xử lý ra sao?";
        assertEquals(text, QuestionText.withoutNumber("Câu 8. " + text));
        assertEquals(text, QuestionText.withoutNumber(" CÂU 10:\n" + text));
        assertEquals("2 + 3 = ?", QuestionText.withoutNumber("Câu 1) 2 + 3 = ?"));
    }

    @Test public void keepsNumbersAndReferencesInTheActualQuestion() {
        for (String content : new String[] {
                "Câu 8 có mấy phương án?", "Câu 8.2 thuộc mục nào?",
                "Đọc lại Câu 8. Chọn phương án đúng.", "12345678", "Câu 8."
        }) {
            assertEquals(content, QuestionText.withoutNumber(content));
        }
    }
}
