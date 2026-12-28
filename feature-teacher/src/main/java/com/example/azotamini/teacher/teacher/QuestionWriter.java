package com.example.azotamini.teacher.teacher;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.network.SupabaseRestApi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Lớp hỗ trợ ghi/lưu câu hỏi và danh sách đáp án lên cơ sở dữ liệu Supabase.
 */
final class QuestionWriter {
    private final SupabaseRestApi api;
    private final Question question;
    private final List<Option> options;

    QuestionWriter(SupabaseRestApi api, Question question, List<Option> options) {
        this.api = api;
        this.question = question;
        this.options = options;
    }

    String questionId() {
        return question.id;
    }

    void save(Runnable success, Runnable failure) {
        if (question.id != null) {
            // A lost response does not imply the previous insert failed.
            api.getQuestionOptions("eq." + question.id).enqueue(new Callback<List<Option>>() {
                @Override
                public void onResponse(Call<List<Option>> call, Response<List<Option>> response) {
                    List<Option> existing = response.body();
                    if (!response.isSuccessful() || existing == null) failure.run();
                    else if (existing.isEmpty()) insertOptions(success, failure);
                    else if (sameOptions(options, existing)) success.run();
                    else failure.run();
                }

                @Override
                public void onFailure(Call<List<Option>> call, Throwable error) {
                    failure.run();
                }
            });
            return;
        }

        api.createQuestion("return=representation", question).enqueue(new Callback<List<Question>>() {
            @Override
            public void onResponse(Call<List<Question>> call, Response<List<Question>> response) {
                List<Question> rows = response.body();
                if (!response.isSuccessful() || rows == null || rows.size() != 1 || rows.get(0) == null
                        || rows.get(0).id == null || rows.get(0).id.isEmpty()) {
                    failure.run();
                    return;
                }
                question.id = rows.get(0).id;
                insertOptions(success, failure);
            }

            @Override
            public void onFailure(Call<List<Question>> call, Throwable error) {
                failure.run();
            }
        });
    }

    private void insertOptions(Runnable success, Runnable failure) {
        for (Option option : options) option.questionId = question.id;
        api.createOptions(options).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) success.run();
                else failure.run();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable error) {
                failure.run();
            }
        });
    }

    static boolean sameOptions(List<Option> expected, List<Option> existing) {
        if (expected.size() != existing.size()) return false;
        List<Option> unmatched = new ArrayList<>(existing);
        for (Option option : expected) {
            boolean found = false;
            for (int i = 0; i < unmatched.size(); i++) {
                Option row = unmatched.get(i);
                if (row != null && Objects.equals(option.content, row.content)
                        && Objects.equals(option.isCorrect, row.isCorrect)) {
                    unmatched.remove(i);
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }
}
