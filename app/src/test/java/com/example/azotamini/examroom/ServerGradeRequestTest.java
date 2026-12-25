package com.example.azotamini.examroom;

import static org.junit.Assert.*;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.google.gson.Gson;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;

public class ServerGradeRequestTest {
    @Test public void includesBlankQuestionsButNeverSendsAKeyOrClientGrade() {
        Question q = new Question();
        q.id = "10";
        q.content = "Question text";
        Option option = new Option();
        option.isCorrect = true;
        option.content = "Option text";
        q.options = Collections.singletonList(option);
        Question blank = new Question();
        blank.id = "11";
        ExamProgress draft = new ExamProgress();
        draft.selections.put("10", "21");
        draft.flags.add("11");
        String json = new Gson().toJson(ExamSubmissionViewModel.attempt("5", "4", "000123", Arrays.asList(q, blank), draft));
        assertTrue(json.contains("selected_option_id"));
        assertTrue(json.contains("11"));
        assertTrue(json.contains("is_flagged"));
        for (String field : Arrays.asList("score", "correct", "student_id", "snapshot", "content", "Question text", "Option text")) {
            assertFalse(field, json.contains(field));
        }
    }
}
