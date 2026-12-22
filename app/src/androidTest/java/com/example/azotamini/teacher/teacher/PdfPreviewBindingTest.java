package com.example.azotamini.teacher.teacher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RadioButton;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.azotamini.teacher.R;
import com.example.azotamini.teacher.ai.ParsedOption;
import com.example.azotamini.teacher.ai.ParsedQuestion;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class PdfPreviewBindingTest {
    private static ParsedQuestion question(String prompt, String right, String wrong) {
        ParsedQuestion question = new ParsedQuestion();
        question.content = prompt;
        ParsedOption first = new ParsedOption();
        first.content = right;
        first.isCorrect = true;
        ParsedOption second = new ParsedOption();
        second.content = wrong;
        second.isCorrect = false;
        question.options = Arrays.asList(first, second);
        return question;
    }

    @Test public void recyclingEditingAndDeletingKeepEachPromptWithItsOptions() {
        try (ActivityScenario<TeacherImportPdfActivity> scenario =
                     ActivityScenario.launch(TeacherImportPdfActivity.class)) {
            scenario.onActivity(activity -> {
                String original = "Mật khẩu nào mạnh hơn?";
                ParsedQuestion passwords = question(original, "LopMinh@7qR!29", "12345678");
                ParsedQuestion attachments = question("Xử lý tệp đính kèm lạ ra sao?",
                        "Xác minh người gửi", "Mở tệp ngay");
                List<ParsedQuestion> questions = new ArrayList<>(Arrays.asList(passwords, attachments));
                TeacherPreviewQuestionAdapter adapter = new TeacherPreviewQuestionAdapter(
                        questions, question -> questions.remove(question));
                RecyclerView parent = activity.findViewById(R.id.teacher_rv_preview);
                TeacherPreviewQuestionAdapter.ViewHolder row = adapter.onCreateViewHolder(parent, 0);
                EditText prompt = row.itemView.findViewById(R.id.teacher_et_q_content);
                ViewGroup options = row.itemView.findViewById(R.id.teacher_ll_options);

                // RecyclerView can rebind directly without recycling first.
                adapter.onBindViewHolder(row, 0);
                adapter.onBindViewHolder(row, 1);
                assertEquals(original, passwords.content);
                EditText answer = options.getChildAt(0).findViewById(R.id.teacher_option_text);
                assertEquals("Xác minh người gửi", answer.getText().toString());
                answer.setText("Kiểm tra địa chỉ người gửi");
                assertEquals("Kiểm tra địa chỉ người gửi", attachments.options.get(0).content);
                assertTrue(attachments.options.get(0).isCorrect);
                prompt.setText("Bạn làm gì khi nhận tệp lạ?");
                RadioButton second = options.getChildAt(1).findViewById(R.id.teacher_option_correct);
                second.performClick();
                assertTrue(second.isChecked());
                assertEquals("Kiểm tra địa chỉ người gửi", answer.getText().toString());
                assertTrue(attachments.options.get(1).isCorrect);
                assertTrue(passwords.options.get(0).isCorrect);
                assertEquals(original, passwords.content);

                adapter.onViewRecycled(row);
                adapter.onBindViewHolder(row, 0);
                assertEquals(original, prompt.getText().toString());
                EditText wrong = options.getChildAt(1).findViewById(R.id.teacher_option_text);
                assertEquals("12345678", wrong.getText().toString());
                assertEquals("LopMinh@7qR!29", passwords.options.get(0).content);
                row.itemView.findViewById(R.id.teacher_iv_delete).performClick();
                adapter.onBindViewHolder(row, 0);
                assertEquals(1, questions.size());
                assertEquals("Bạn làm gì khi nhận tệp lạ?", prompt.getText().toString());
                EditText restored = options.getChildAt(0).findViewById(R.id.teacher_option_text);
                assertEquals("Kiểm tra địa chỉ người gửi", restored.getText().toString());
                assertEquals(original, passwords.content);
            });
        }
    }
}
