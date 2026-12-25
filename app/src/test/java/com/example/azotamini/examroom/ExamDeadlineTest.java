package com.example.azotamini.examroom;

import com.google.gson.Gson;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ExamDeadlineTest {
    @Test public void sameBootKeepsMonotonicDeadlineWhenClockOrDurationChanges() {
        ExamProgress draft = new ExamProgress();
        assertEquals(60000L, draft.remainingMillis(2000, 1, 100000, 8));
        Gson gson = new Gson();
        ExamProgress resumed = gson.fromJson(gson.toJson(draft), ExamProgress.class);
        assertEquals(40000L, resumed.remainingMillis(22000, 10, 50000, 8));
        assertEquals(0L, resumed.remainingMillis(64000, 10, 50000, 8));
    }

    @Test public void rebootUsesOriginalWallDeadlineAndNeverRestartsAnExpiredExam() {
        ExamProgress draft = new ExamProgress();
        draft.remainingMillis(450000, 2, 100000, 8);
        assertEquals(20000L, draft.remainingMillis(1000, 2, 200000, 9));
        assertEquals(0L, draft.remainingMillis(2000, 2, 222000, 10));
    }
}
