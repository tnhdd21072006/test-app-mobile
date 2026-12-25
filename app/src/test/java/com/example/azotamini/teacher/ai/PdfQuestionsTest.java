package com.example.azotamini.teacher.ai;

import org.junit.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class PdfQuestionsTest {
    private ParsedQuestion sample() {
        ParsedQuestion q = new ParsedQuestion();
        q.content = "Câu 3. Chọn đáp án đúng";
        q.options = Arrays.asList(new ParsedOption(), new ParsedOption(), new ParsedOption());
        for (int i = 0; i < 3; i++) q.options.get(i).content = "A" + i;
        q.options.get(1).isCorrect = true;
        return q;
    }

    @Test public void missingOptionIsEditableAndRepeatedAnswersAreRejected() {
        ParsedQuestion q = sample();
        PdfQuestions.prepare(Arrays.asList(q));
        assertEquals("Chọn đáp án đúng", q.content);
        assertEquals(4, q.options.size());
        assertTrue(PdfQuestions.issue(q).contains("D"));
        q.options.get(3).content = " A0 ";
        assertTrue(PdfQuestions.issue(q).contains("trùng"));
        q.options.get(3).content = "A3";
        assertNull(PdfQuestions.issue(q));
    }

    @Test public void ambiguousKeyRequiresReviewAndDuplicatePromptsTriggerWarning() {
        ParsedQuestion q = sample();
        q.options.get(0).isCorrect = true;
        List<ParsedQuestion> rows = Arrays.asList(q, sample());
        PdfQuestions.prepare(rows);
        q.options.get(3).content = "A3";
        assertFalse(q.options.get(0).isCorrect);
        assertFalse(q.options.get(1).isCorrect);
        assertTrue(PdfQuestions.issue(q).contains("chọn"));
        assertNotNull(PdfQuestions.duplicateWarning(rows));
        q.content = "Khác";
        assertNull(PdfQuestions.duplicateWarning(rows));
    }
}
