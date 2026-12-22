package com.example.azotamini.examroom;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.google.gson.Gson;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class ExamProgressTest {
    private Question question(String id) {
        Question q = new Question();
        q.id = id;
        Option correct = new Option();
        correct.id = id + "-a";
        correct.questionId = id;
        correct.isCorrect = true;
        Option other = new Option();
        other.id = id + "-b";
        other.questionId = id;
        other.isCorrect = false;
        q.options = Arrays.asList(correct, other);
        return q;
    }

    @Test public void restoresOrderAnswersFlagsAndDeadlineById() {
        ExamProgress state = new ExamProgress();
        List<Question> original = Arrays.asList(question("1"), question("2"));
        assertTrue(state.prepare(original, true, true));
        state.index = 1;
        state.selections.put("1", "1-a");
        state.flags.add("2");
        state.violations = 2;
        assertEquals(60000L, state.remainingMillis(1000L, 1));

        Gson gson = new Gson();
        ExamProgress restored = gson.fromJson(gson.toJson(state), ExamProgress.class);
        List<Question> fresh = Arrays.asList(question(original.get(1).id), question(original.get(0).id));
        Collections.reverse(fresh.get(0).options);
        assertTrue(restored.prepare(fresh, true, true));
        assertEquals(1, restored.index);
        assertEquals("1-a", restored.selections.get("1"));
        assertTrue(restored.flags.contains("2"));
        assertEquals(2, restored.violations);
        assertEquals(45000L, restored.remainingMillis(16000L, 1));
        assertEquals(0L, restored.remainingMillis(62000L, 1));
        for (int i = 0; i < fresh.size(); i++) {
            assertEquals(original.get(i).id, fresh.get(i).id);
            for (int j = 0; j < 2; j++) {
                Option option = fresh.get(i).options.get(j);
                assertEquals(original.get(i).options.get(j).id, option.id);
                assertEquals(fresh.get(i).id, option.questionId);
                assertEquals(option.id.endsWith("-a"), Boolean.TRUE.equals(option.isCorrect));
            }
        }
    }

    @Test public void rejectsEmptyDuplicateAndMismatchedQuestions() {
        ExamProgress state = new ExamProgress();
        assertFalse(state.prepare(Collections.emptyList(), true, true));
        assertFalse(state.prepare(Arrays.asList(question("1"), question("1")), true, true));
        Question broken = question("1");
        broken.options.get(1).questionId = "2";
        assertFalse(state.prepare(Arrays.asList(broken), false, false));
        assertTrue(state.prepare(Arrays.asList(question("1")), false, false));
    }

    @Test public void rejectsChangedOptionsOnRestore() {
        ExamProgress state = new ExamProgress();
        assertTrue(state.prepare(Arrays.asList(question("1")), false, false));
        Question changed = question("1");
        changed.options.get(0).id = "new";
        assertFalse(state.prepare(Arrays.asList(changed), false, false));
    }
}
