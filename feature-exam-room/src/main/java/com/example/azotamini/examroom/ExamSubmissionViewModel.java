package com.example.azotamini.examroom;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.network.SupabaseRestApi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * ViewModel quản lý quá trình nộp bài thi và chấm điểm tự động thông qua RPC Supabase (`grade_exam`).
 * Theo dõi trạng thái gửi bài (SENDING, FAILED, COMPLETE) và đảm bảo bài làm không bị mất kể cả khi lỗi mạng.
 */
public class ExamSubmissionViewModel extends ViewModel {
    /** Trạng thái quy trình nộp bài thi */
    enum Status {
        /** Đang gửi dữ liệu bài thi lên server */
        SENDING,
        /** Gửi thất bại hoặc gặp lỗi kết nối/server */
        FAILED,
        /** Nộp bài và nhận điểm thành công */
        COMPLETE
    }

    /** LiveData quan sát trạng thái nộp bài */
    final MutableLiveData<Status> status = new MutableLiveData<>();
    /** Danh sách câu hỏi trong đề thi */
    final List<Question> questions = new ArrayList<>();
    /** Tiến độ bài làm của sinh viên */
    ExamProgress progress;
    /** Đối tượng lưu kết quả bài nộp sau khi chấm điểm thành công */
    Submission submission;
    /** Nhãn thiết bị bị kick (nếu có) */
    String kickLabel;
    /** Thông báo lỗi khi nộp bài thất bại */
    String error;
    /** Call Retrofit đang thực thi */
    private Call<Submission> active;

    /** Tạo map tham số thông tin phòng thi cho RPC request */
    static Map<String, Object> room(String roomId, String examId, String code) {
        Map<String, Object> request = new HashMap<>();
        request.put("p_room_id", roomId);
        request.put("p_exam_id", examId);
        request.put("p_code", code);
        return request;
    }

    /** Tạo payload tổng hợp bài làm (câu hỏi, đáp án đã chọn, cờ phân vân, vi phạm) gửi server chấm điểm */
    static Map<String, Object> attempt(String roomId, String examId, String code,
                                        List<Question> questions, ExamProgress progress) {
        Map<String, Object> request = room(roomId, examId, code);
        List<Map<String, Object>> answers = new ArrayList<>();
        for (Question question : questions) {
            Map<String, Object> answer = new HashMap<>();
            answer.put("question_id", question.id);
            answer.put("selected_option_id", progress.selections.get(question.id));
            answer.put("is_flagged", progress.flags.contains(question.id));
            answers.add(answer);
        }
        request.put("p_answers", answers);
        request.put("p_leave_count", progress.violations);
        return request;
    }

    /**
     * Gửi yêu cầu nộp bài và chấm điểm lên backend Supabase.
     *
     * @param api     SupabaseRestApi client
     * @param roomId  ID phòng thi
     * @param examId  ID đề thi
     * @param code    Mã phòng thi
     * @param device  Tên thiết bị
     */
    void send(SupabaseRestApi api, String roomId, String examId, String code, String device) {
        if (active != null || status.getValue() == Status.COMPLETE) return;
        kickLabel = device;
        status.setValue(Status.SENDING);
        active = api.gradeExam(attempt(roomId, examId, code, questions, progress));
        active.enqueue(new Callback<Submission>() {
            @Override public void onResponse(Call<Submission> call, Response<Submission> response) {
                if (active != call) return;
                active = null;
                Submission row = response.body();
                if (!response.isSuccessful() || row == null || row.id == null || row.score == null
                        || row.totalCorrect == null || row.totalQuestions == null
                        || !examId.equals(row.examId) || !code.equals(row.roomCode)
                        || !"SUBMITTED".equals(row.status)) {
                    if (response.errorBody() != null) response.errorBody().close();
                    fail(response.code());
                    return;
                }
                submission = row;
                progress.submissionId = row.id;
                status.setValue(Status.COMPLETE);
            }

            @Override public void onFailure(Call<Submission> call, Throwable t) {
                if (active != call) return;
                active = null;
                fail(0);
            }
        });
    }

    private void fail(int code) {
        error = code == 403 || code == 400
                ? "Không thể chấm bài. Hãy kiểm tra trạng thái phòng với giáo viên."
                : "Chưa nhận được điểm. Bài đã lưu trên máy, hãy kiểm tra mạng và bấm Nộp lại.";
        status.setValue(Status.FAILED);
    }

    @Override protected void onCleared() {
        if (active != null) active.cancel();
        active = null;
    }
}
