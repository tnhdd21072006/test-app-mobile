package com.example.azotamini;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.azotamini.teacher.BuildConfig;
import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.teacher.TeacherImportPdfActivity;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class PdfImportKeyTest {
    private ActivityScenario<TeacherImportPdfActivity> openImport() {
        assumeTrue(BuildConfig.GEMINI_API_KEY.trim().isEmpty());
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        // A missing provider stops the flow before any PDF can be sent to Google.
        Intent intent = new Intent(context, TeacherImportPdfActivity.class)
                .setData(Uri.parse("content://com.example.azotamini.missing/fixture.pdf"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return ActivityScenario.launch(intent);
    }

    @Test
    public void emptyKeyShowsErrorAndCancelReturnsToFilePicker() {
        try (ActivityScenario<TeacherImportPdfActivity> ignored = openImport()) {
            onView(withId(R.id.teacher_get_key)).check(matches(isDisplayed()));
            onView(withText("Quét PDF")).perform(click());
            onView(withText("Hãy dán đầy đủ khóa Gemini từ Google AI Studio.")).check(matches(isDisplayed()));
            onView(withText("Hủy")).perform(click());
            onView(withId(R.id.teacher_key_input)).check(doesNotExist());
            onView(withId(R.id.teacher_cv_select_file)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void enteringKeyContinuesWithoutSavingItAcrossScreens() {
        try (ActivityScenario<TeacherImportPdfActivity> ignored = openImport()) {
            onView(withId(R.id.teacher_key_input)).perform(replaceText("test-only-key-for-local-ui-checks"), closeSoftKeyboard());
            onView(withText("Quét PDF")).perform(click());
            onView(withId(R.id.teacher_key_input)).check(doesNotExist());
        }
        try (ActivityScenario<TeacherImportPdfActivity> ignored = openImport()) {
            onView(withId(R.id.teacher_key_input)).check(matches(withText("")));
        }
    }
}
