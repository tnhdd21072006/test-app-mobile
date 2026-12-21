package com.example.azotamini.core.utils;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

public class SubmissionSnapshotHelper {

    public static JsonArray buildReviewSnapshot(List<Question> questionList, Map<String, String> selectedOptions) {
        JsonArray array = new JsonArray();
        if (questionList == null) return array;

        for (int i = 0; i < questionList.size(); i++) {
            Question q = questionList.get(i);
            JsonObject qObj = new JsonObject();
            qObj.addProperty("question_id", q.id != null ? q.id : "");
            qObj.addProperty("order_index", i + 1);
            qObj.addProperty("content", q.content != null ? q.content : "");

            String selectedOptId = selectedOptions != null ? selectedOptions.get(q.id) : null;
            if (selectedOptId != null && !selectedOptId.isEmpty()) {
                qObj.addProperty("selected_option_id", selectedOptId);
            } else {
                qObj.add("selected_option_id", JsonNull.INSTANCE);
            }

            boolean isCorrect = false;
            JsonArray optsArray = new JsonArray();

            if (q.options != null) {
                for (Option opt : q.options) {
                    JsonObject optObj = new JsonObject();
                    optObj.addProperty("id", opt.id != null ? opt.id : "");
                    optObj.addProperty("content", opt.content != null ? opt.content : "");

                    boolean optIsCorrect = Boolean.TRUE.equals(opt.isCorrect);
                    optObj.addProperty("is_correct", optIsCorrect);

                    if (selectedOptId != null && opt.id != null && opt.id.equals(selectedOptId) && optIsCorrect) {
                        isCorrect = true;
                    }

                    optsArray.add(optObj);
                }
            }

            qObj.addProperty("is_correct", isCorrect);
            qObj.add("options", optsArray);

            array.add(qObj);
        }

        return array;
    }

    public static JsonArray buildReviewSnapshotFromAnswers(List<Question> questionList, List<com.example.azotamini.core.model.SubmissionAnswer> answers) {
        Map<String, String> selectedMap = new java.util.HashMap<>();
        if (answers != null) {
            for (com.example.azotamini.core.model.SubmissionAnswer ans : answers) {
                if (ans.questionId != null && ans.selectedOptionId != null) {
                    selectedMap.put(ans.questionId, ans.selectedOptionId);
                }
            }
        }
        return buildReviewSnapshot(questionList, selectedMap);
    }
}
