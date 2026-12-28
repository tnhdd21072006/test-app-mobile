package com.example.azotamini.teacher.teacher;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ExamValidationTest {
    private Option option(String questionId, String content, Boolean isCorrect) {
        Option option = new Option();
        option.questionId = questionId;
        option.content = content;
        option.isCorrect = isCorrect;
        return option;
    }

    private Question question(String id, Option... options) {
        Question question = new Question();
        question.id = id;
        question.options = Arrays.asList(options);
        return question;
    }

    @Test public void rejectsNullOrEmptyExam() {
        assertEquals("Đề thi phải có ít nhất 1 câu hỏi", ExamValidation.validateForRoom(null));
        assertEquals("Đề thi phải có ít nhất 1 câu hỏi", ExamValidation.validateForRoom(Collections.emptyList()));
    }

    @Test public void rejectsQuestionWithFewerThanTwoValidOptions() {
        Question oneOption = question("1", option("1", "A", true));
        assertEquals("Câu 1 phải có ít nhất 2 đáp án", ExamValidation.validateForRoom(Collections.singletonList(oneOption)));

        Question mismatchedOption = question("1",
                option("1", "A", true),
                option("2", "B", false));
        assertEquals("Câu 1 phải có ít nhất 2 đáp án", ExamValidation.validateForRoom(Collections.singletonList(mismatchedOption)));
    }

    @Test public void rejectsQuestionWithZeroOrMultipleCorrectOptions() {
        Question noCorrect = question("1",
                option("1", "A", false),
                option("1", "B", null));
        assertEquals("Câu 1 phải có đúng 1 đáp án đúng", ExamValidation.validateForRoom(Collections.singletonList(noCorrect)));

        Question twoCorrect = question("1",
                option("1", "A", true),
                option("1", "B", true));
        assertEquals("Câu 1 phải có đúng 1 đáp án đúng", ExamValidation.validateForRoom(Collections.singletonList(twoCorrect)));
    }

    @Test public void ignoresMismatchedCorrectOptionAndReportsQuestionNumber() {
        Question validFirst = question("1",
                option("1", "A", true),
                option("1", "B", false));
        Question badSecond = question("2",
                option("2", "A", false),
                option("2", "B", false),
                option("99", "C", true));
        assertEquals("Câu 2 phải có đúng 1 đáp án đúng", ExamValidation.validateForRoom(Arrays.asList(validFirst, badSecond)));
    }

    @Test public void acceptsValidExam() {
        Question q1 = question("1",
                option("1", "A", true),
                option("1", "B", false));
        Question q2 = question("2",
                option("2", "A", false),
                option("2", "B", false),
                option("2", "C", true),
                option("2", "D", false));
        assertNull(ExamValidation.validateForRoom(Arrays.asList(q1, q2)));
    }
}
