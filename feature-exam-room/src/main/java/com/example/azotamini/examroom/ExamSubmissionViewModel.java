package com.example.azotamini.examroom;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.model.SubmissionAnswer;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Retains the frozen attempt and the current write across Activity recreation. */
public class ExamSubmissionViewModel extends ViewModel {
    enum Status { SENDING, FAILED, COMPLETE }

    final MutableLiveData<Status> status = new MutableLiveData<>();
    final List<Question> questions = new ArrayList<>();
    ExamProgress progress;
    Submission submission;
    String kickLabel;
    String error;
    private SupabaseRestApi api;
    private List<SubmissionAnswer> answers;
    private boolean answersSaved;
    private boolean finalized;
    private Call<?> active;

    void send(SupabaseRestApi service, Submission attempt, List<SubmissionAnswer> rows, String device) {
        if (active != null || status.getValue() == Status.COMPLETE) return;
        api = service;
        kickLabel = device;
        if (submission == null) {
            submission = attempt;
            answers = rows;
        }
        status.setValue(Status.SENDING);
        if (progress.submissionId != null) {
            saveDetails();
        } else if (progress.creationAttempted) {
            // If the response was lost, the server may already have saved this submission.
            request(api.getSubmission("eq." + submission.examId, "eq." + submission.studentId,
                    "eq." + submission.roomCode), records -> {
                if (records == null) {
                    fail();
                } else if (records.isEmpty()) {
                    create();
                } else {
                    Submission previous = records.get(0);
                    if (records.size() != 1 || previous == null || previous.startedAt == null ||
                            !Objects.equals(DateTimeUtils.parseIsoToEpochMillis(previous.startedAt),
                                    DateTimeUtils.parseIsoToEpochMillis(submission.startedAt))) {
                        fail();
                        return;
                    }
                    acceptId(previous);
                }
            });
        } else {
            create();
        }
    }

    // A student reopening the room must finish the frozen submission, not start another exam.
    void resumePending(SupabaseRestApi service, String id, String exam, String student, String room) {
        if (active != null || status.getValue() == Status.COMPLETE) return;
        api = service;
        status.setValue(Status.SENDING);
        request(api.getSubmission("eq." + exam, "eq." + student, "eq." + room), records -> {
            Submission pending = records != null && records.size() == 1 ? records.get(0) : null;
            if (pending == null || !id.equals(pending.id) || pending.score == null
                    || pending.totalCorrect == null || pending.totalQuestions == null
                    || pending.submittedAt == null || pending.reviewSnapshot == null
                    || pending.reviewSnapshot.size() != pending.totalQuestions || pending.totalQuestions <= 0) {
                fail();
                return;
            }
            progress.submissionId = id;
            progress.submittedAt = pending.submittedAt;
            submission = pending;
            if ("SUBMITTED".equals(pending.status)) {
                finalized = true;
                markParticipant();
                return;
            }
            if (!"IN_PROGRESS".equals(pending.status)) {
                fail();
                return;
            }
            answers = new ArrayList<>();
            Gson gson = new Gson();
            try {
                for (com.google.gson.JsonElement item : pending.reviewSnapshot) {
                    SubmissionAnswer answer = gson.fromJson(item, SubmissionAnswer.class);
                    if (answer == null || answer.questionId == null || answer.isCorrect == null) {
                        fail();
                        return;
                    }
                    answers.add(answer);
                }
            } catch (JsonParseException invalid) {
                fail();
                return;
            }
            saveDetails();
        });
    }

    private void create() {
        progress.creationAttempted = true;
        request(api.createSubmission("return=representation", submission), records -> {
            if (records == null || records.size() != 1) fail();
            else acceptId(records.get(0));
        });
    }

    private void acceptId(Submission created) {
        if (created == null || created.id == null || created.id.isEmpty()) {
            fail();
            return;
        }
        progress.submissionId = created.id;
        saveDetails();
    }

    private void saveDetails() {
        if (answersSaved) {
            finalizeSubmission();
            return;
        }
        for (SubmissionAnswer answer : answers) answer.submissionId = progress.submissionId;
        request(api.upsertSubmissionAnswers("resolution=merge-duplicates,return=representation",
                "submission_id,question_id", answers), saved -> {
            if (saved == null || saved.size() != answers.size()) {
                fail();
                return;
            }
            answersSaved = true;
            finalizeSubmission();
        });
    }

    private void finalizeSubmission() {
        if (finalized) {
            markParticipant();
            return;
        }
        request(api.finalizeSubmission("eq." + progress.submissionId,
                Collections.singletonMap("status", "SUBMITTED")), rows -> {
            if (rows == null || rows.size() != 1 || rows.get(0) == null
                    || !progress.submissionId.equals(rows.get(0).id) || !"SUBMITTED".equals(rows.get(0).status)) {
                fail();
                return;
            }
            finalized = true;
            markParticipant();
        });
    }

    private void markParticipant() {
        request(api.updateRoomParticipantStatus("eq." + submission.examId, "eq." + submission.roomCode,
                "eq." + submission.studentId, Collections.singletonMap("status", "SUBMITTED")),
                ignored -> status.setValue(Status.COMPLETE));
    }

    private <T> void request(Call<T> call, Consumer<T> next) {
        active = call;
        call.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> call, Response<T> response) {
                if (active != call) return;
                active = null;
                if (response.isSuccessful()) {
                    next.accept(response.body());
                } else {
                    if (response.errorBody() != null) response.errorBody().close();
                    fail();
                }
            }

            @Override public void onFailure(Call<T> call, Throwable t) {
                if (active != call) return;
                active = null;
                fail();
            }
        });
    }

    private void fail() {
        error = finalized ? "Đã lưu bài. Hãy thử lại để cập nhật trạng thái phòng."
                : "Chưa nộp xong. Bài làm đã khóa, hãy kiểm tra mạng và bấm Nộp lại.";
        status.setValue(Status.FAILED);
    }

    @Override protected void onCleared() {
        if (active != null) active.cancel();
        active = null;
    }
}
