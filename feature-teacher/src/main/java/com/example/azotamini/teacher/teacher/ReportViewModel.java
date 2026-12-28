package com.example.azotamini.teacher.teacher;

import android.app.Application;
import android.net.Uri;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.network.SupabaseRestApi;
import com.example.azotamini.core.utils.DateTimeUtils;
import com.example.azotamini.teacher.teacher.TeacherRoomResultDetailActivity.StudentResultItem;
import com.google.gson.JsonArray;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Response;

/**
 * ViewModel quản lý việc tổng hợp và xuất dữ liệu báo cáo kết quả thi ra file Excel bất đồng bộ trên luồng phụ.
 */
public class ReportViewModel extends AndroidViewModel {
    enum State { IDLE, LOADING, DISPLAY, PICK_FILE, PICKING, WRITING, SAVED, LOAD_FAILED, WRITE_FAILED }

    final MutableLiveData<State> state = new MutableLiveData<>(State.IDLE);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    RoomReport report;

    public ReportViewModel(Application app) {
        super(app);
    }

    void prepare(SupabaseRestApi api, String title, String code, List<StudentResultItem> students, boolean export) {
        if (state.getValue() != State.IDLE) return;
        state.setValue(State.LOADING);
        List<StudentResultItem> rows = new ArrayList<>(students);
        worker.execute(() -> {
            try {
                Map<String, JsonArray> snapshots = new HashMap<>();
                List<String> missing = new ArrayList<>();
                for (StudentResultItem row : rows) {
                    if (!row.isSubmitted()) continue;
                    Submission sub = row.submission;
                    String id = sub == null ? row.snapshotSubmissionId : sub.id;
                    if (id == null) continue;
                    if (sub != null && sub.reviewSnapshot != null) snapshots.put(id, sub.reviewSnapshot);
                    else missing.add(id);
                }
                for (int i = 0; i < missing.size(); i += 40) {
                    if (Thread.currentThread().isInterrupted()) return;
                    List<String> batch = missing.subList(i, Math.min(i + 40, missing.size()));
                    Response<List<Submission>> result = api.reportSnapshots("in.(" + String.join(",", batch) + ")").execute();
                    if (!result.isSuccessful() || result.body() == null) {
                        if (result.errorBody() != null) result.errorBody().close();
                        throw new IOException("Cannot load report");
                    }
                    for (Submission sub : result.body()) snapshots.put(sub.id, sub.reviewSnapshot);
                }
                RoomReport built = new RoomReport(title, code);
                for (StudentResultItem row : rows) {
                    Submission sub = row.submission;
                    String id = sub == null ? row.snapshotSubmissionId : sub.id;
                    built.add(row.studentName, row.studentEmail, row.isSubmitted(), row.getScore(),
                            sub == null ? row.snapshotTotalCorrect : sub.totalCorrect,
                            sub == null ? row.snapshotTotalQuestions : sub.totalQuestions,
                            sub == null ? row.snapshotViolations : sub.leaveCount,
                            date(row.getStartedAt()), date(row.getSubmittedAt()), snapshots.get(id));
                }
                report = built;
                state.postValue(export ? State.PICK_FILE : State.DISPLAY);
            } catch (IOException | RuntimeException e) {
                state.postValue(State.LOAD_FAILED);
            }
        });
    }

    private static String date(String value) {
        return value == null ? "" : DateTimeUtils.formatVietnamDateTime(value, "dd/MM/yyyy HH:mm:ss");
    }

    void save(Uri uri) {
        if (uri == null) {
            state.setValue(State.IDLE);
            return;
        }
        RoomReport data = report;
        if (data == null) {
            state.setValue(State.WRITE_FAILED);
            return;
        }
        state.setValue(State.WRITING);
        worker.execute(() -> {
            try (OutputStream out = getApplication().getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new IOException("No document stream");
                ExcelReport.write(out, data);
            } catch (IOException | RuntimeException e) {
                state.postValue(State.WRITE_FAILED);
                return;
            }
            state.postValue(State.SAVED);
        });
    }

    @Override protected void onCleared() {
        worker.shutdown();
    }
}
