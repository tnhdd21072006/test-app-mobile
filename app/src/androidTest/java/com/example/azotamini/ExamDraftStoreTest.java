package com.example.azotamini;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.azotamini.core.session.ExamDraftStore;

import org.junit.Test;
import java.util.UUID;

public class ExamDraftStoreTest {
    @Test public void isolatesStudentsRoomsAndExamsAndClearsOnlySubmittedAttempt() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String student = UUID.randomUUID().toString();
        ExamDraftStore store = new ExamDraftStore(context, student);
        try {
            store.save("room1", "exam", "101", "first");
            store.save("room2", "exam", "202", "second");
            ExamDraftStore reopened = new ExamDraftStore(context, student);
            assertEquals("202", reopened.lastRoomCode());
            assertEquals("first", reopened.read("room1", "exam", "101"));
            assertNull(reopened.read("room1", "other", "101"));
            assertNull(reopened.read("room2", "exam", "101"));
            assertNull(new ExamDraftStore(context, student + "-other").read("room1", "exam", "101"));
            reopened.clear("room1", "exam", "101");
            assertNull(store.read("room1", "exam", "101"));
            assertEquals("second", store.read("room2", "exam", "202"));
            assertEquals("202", store.lastRoomCode());
            reopened.forgetClosedRoom("202");
            assertNull(store.lastRoomCode());
            assertNull(store.read("room2", "exam", "202"));
        } finally {
            store.clear("room1", "exam", "101");
            store.clear("room2", "exam", "202");
        }
    }
}
