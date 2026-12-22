package com.example.azotamini.teacher.teacher;

import com.example.azotamini.core.model.Option;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class TeacherInputTest {
    @Test public void durationRejectsOverflowAndInvalidMinutes() {
        for (String invalid : Arrays.asList("", "0", "-1", "2.5", "9999999999", "2147483647")) {
            assertEquals(invalid, 0, ExamDuration.parseMinutes(invalid));
        }
        assertEquals(45, ExamDuration.parseMinutes(" 45 "));
    }

    private Option option(String text, boolean correct) {
        Option option = new Option();
        option.content = text;
        option.isCorrect = correct;
        return option;
    }

    @Test public void retryAcceptsReorderedOptionsOnlyWhenContentAndKeyMatch() {
        Option a = option("A", true);
        Option b = option("B", false);
        assertTrue(QuestionWriter.sameOptions(Arrays.asList(a, b), Arrays.asList(option("B", false), a)));
        assertFalse(QuestionWriter.sameOptions(Arrays.asList(a, b), Arrays.asList(a, option("B", true))));
        assertFalse(QuestionWriter.sameOptions(Arrays.asList(a, b), Arrays.asList(a, a)));
        assertFalse(QuestionWriter.sameOptions(Arrays.asList(a, b), Arrays.asList(a)));
    }
}
