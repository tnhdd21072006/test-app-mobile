package com.example.azotamini.core.network;

import com.example.azotamini.core.model.CheatLog;
import com.example.azotamini.core.model.Exam;
import com.example.azotamini.core.model.ExamRoom;
import com.example.azotamini.core.model.ExamRoomResultStudent;
import com.example.azotamini.core.model.ExamRoomSession;
import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;
import com.example.azotamini.core.model.Submission;
import com.example.azotamini.core.model.SubmissionAnswer;
import com.example.azotamini.core.model.UserProfile;
import com.example.azotamini.core.model.UserSession;
import com.example.azotamini.core.model.RoomParticipant;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Query;

/**
 * Interface Retrofit định nghĩa các API REST endpoint tương tác với backend Supabase.
 * Quản lý các cuộc gọi cho xác thực, bài thi, phòng thi, câu hỏi, nộp bài, gian lận và phiên đăng nhập.
 */
public interface SupabaseRestApi {
    // ==========================================
    // AUTHENTICATION & PROFILE APIS
    // ==========================================

    /** Lấy thông tin hồ sơ người dùng theo ID */
    @GET("rest/v1/profiles")
    Call<List<UserProfile>> getProfile(@Query("id") String idFilter);

    /** Cập nhật thông tin hồ sơ người dùng */
    @PATCH("rest/v1/profiles")
    Call<Void> updateProfileMap(@Query("id") String idEq, @Body Map<String, Object> body);

    /** Cập nhật thông tin tài khoản auth Supabase */
    @retrofit2.http.PUT("auth/v1/user")
    Call<com.example.azotamini.core.model.auth.AuthResponse> updateAuthUser(@Body Map<String, Object> body);

    /** Tải ảnh đại diện (avatar) của người dùng lên Supabase Storage */
    @retrofit2.http.Headers({"Content-Type: image/jpeg", "x-upsert: true"})
    @POST("storage/v1/object/avatars/{userId}/avatar.jpg")
    Call<okhttp3.ResponseBody> uploadAvatar(
            @retrofit2.http.Path("userId") String userId,
            @Body okhttp3.RequestBody imageBody
    );

    // ==========================================
    // FEATURE-TEACHER: QUẢN LÝ ĐỀ THI & CÂU HỎI
    // ==========================================

    /** Lấy danh sách đề thi do giáo viên tạo */
    @GET("rest/v1/exams")
    Call<List<Exam>> getExamsByTeacher(@Query("teacher_id") String teacherIdFilter);

    /** Tạo mới một đề thi */
    @POST("rest/v1/exams")
    Call<List<Exam>> createExam(@Header("Prefer") String prefer, @Body Exam exam);

    /** Cập nhật đề thi bằng đối tượng Exam */
    @PATCH("rest/v1/exams")
    Call<List<Exam>> updateExam(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body Exam exam);

    /** Cập nhật đề thi bằng Map dữ liệu */
    @PATCH("rest/v1/exams")
    Call<List<Exam>> updateExamMap(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body Map<String, Object> exam);

    /** Cập nhật đề thi bằng RequestBody */
    @PATCH("rest/v1/exams")
    Call<List<Exam>> updateExamBody(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body okhttp3.RequestBody body);

    /** Xóa một đề thi */
    @DELETE("rest/v1/exams")
    Call<Void> deleteExam(@Query("id") String idFilter);

    /** Lấy danh sách câu hỏi kèm đáp án theo đề thi */
    @GET("rest/v1/questions?select=*,options(*)&order=order_index.asc")
    Call<List<Question>> getQuestionsWithOptions(@Query("exam_id") String examIdFilter);

    /** Tạo mới một câu hỏi */
    @POST("rest/v1/questions")
    Call<List<Question>> createQuestion(@Header("Prefer") String prefer, @Body Question question);

    /** Xóa một câu hỏi */
    @DELETE("rest/v1/questions")
    Call<Void> deleteQuestion(@Query("id") String idFilter);

    /** Cập nhật một câu hỏi */
    @PATCH("rest/v1/questions")
    Call<Void> updateQuestion(@Query("id") String idFilter, @Body Map<String, Object> body);

    /** Lấy danh sách lựa chọn/đáp án của một câu hỏi */
    @GET("rest/v1/options")
    Call<List<Option>> getQuestionOptions(@Query("question_id") String questionIdFilter);

    /** Thêm danh sách đáp án cho câu hỏi */
    @POST("rest/v1/options")
    Call<Void> createOptions(@Body List<Option> options);

    /** Cập nhật đáp án */
    @PATCH("rest/v1/options")
    Call<Void> updateOption(@Query("id") String idFilter, @Body Map<String, Object> body);
    
    /** Xóa đáp án */
    @DELETE("rest/v1/options")
    Call<Void> deleteOption(@Query("id") String idFilter);

    // ==========================================
    // FEATURE-EXAM-ROOM: PHÒNG THI VÀ LÀM BÀI
    // ==========================================

    /** Lấy đề thi theo mã đề thi */
    @GET("rest/v1/exams")
    Call<List<Exam>> getExamByCode(@Query("exam_code") String examCodeFilter);

    /** Lấy đề thi theo ID */
    @GET("rest/v1/exams")
    Call<List<Exam>> getExamById(@Query("id") String idFilter);

    /** Gọi RPC lấy câu hỏi đề thi dành cho sinh viên (đã xáo trộn nếu cần) */
    @POST("rest/v1/rpc/student_exam_questions")
    Call<List<Question>> studentExamQuestions(@Body Map<String, Object> room);

    /** Gọi RPC lấy ngữ cảnh làm bài thi của sinh viên */
    @POST("rest/v1/rpc/student_exam_context")
    Call<com.google.gson.JsonObject> studentExamContext(@Body Map<String, Object> room);

    /** Gọi RPC cập nhật tiến độ làm bài thi */
    @POST("rest/v1/rpc/update_exam_progress")
    Call<Void> updateExamProgress(@Body Map<String, Object> progress);

    /** Gọi RPC chấm điểm bài thi */
    @POST("rest/v1/rpc/grade_exam")
    Call<Submission> gradeExam(@Body Map<String, Object> attempt);

    /** Gọi RPC lấy danh sách kết quả thi của sinh viên */
    @POST("rest/v1/rpc/student_results")
    Call<List<Submission>> studentResults(@Body Map<String, String> filters);

    /** Cập nhật thông tin nộp bài (submission) */
    @PATCH("rest/v1/submissions")
    Call<Void> updateSubmissionPatchMap(@Query("id") String idFilter, @Body Map<String, Object> data);

    /** Lấy danh sách lượt nộp bài theo bài thi */
    @GET("rest/v1/submissions")
    Call<List<Submission>> getSubmissionsByExam(@Query("exam_id") String examIdFilter);

    /** Thêm nhật ký chuyển tab/gian lận */
    @POST("rest/v1/cheat_logs")
    Call<List<CheatLog>> createCheatLog(@Header("Prefer") String prefer, @Body CheatLog cheatLog);

    /** Lấy nhật ký gian lận theo submission ID */
    @GET("rest/v1/cheat_logs?order=created_at.asc")
    Call<List<CheatLog>> getCheatLogsBySubmission(@Query("submission_id") String submissionIdEq);

    /** Lấy nhật ký gian lận theo thông tin phòng thi và sinh viên */
    @GET("rest/v1/cheat_logs?order=created_at.asc")
    Call<List<CheatLog>> getCheatLogsByRoom(@Query("exam_id") String examIdEq, @Query("room_code") String roomCodeEq, @Query("student_id") String studentIdEq);

    /** Cập nhật bản ghi gian lận */
    @PATCH("rest/v1/cheat_logs")
    Call<Void> updateCheatLog(@Query("id") String idEq, @Body CheatLog cheatLog);

    /** Gán submission_id cho các nhật ký gian lận chưa gán */
    @PATCH("rest/v1/cheat_logs")
    Call<Void> updateCheatLogsSubmissionId(
            @Query("exam_id") String examIdEq,
            @Query("room_code") String roomCodeEq,
            @Query("student_id") String studentIdEq,
            @Query("submission_id") String submissionIdIsNull,
            @Body java.util.Map<String, Object> data);

    // ==========================================
    // ROOM PARTICIPANTS: QUẢN LÝ THÍ SINH TRONG PHÒNG
    // ==========================================

    /** Lấy danh sách thí sinh đang trong phòng thi */
    @GET("rest/v1/room_participants")
    Call<List<RoomParticipant>> getRoomParticipants(@Query("exam_id") String examIdEq, @Query("room_code") String roomCodeEq, @Query("order") String order);

    /** Thêm hoặc cập nhật (upsert) thông tin thí sinh trong phòng thi */
    @POST("rest/v1/room_participants")
    Call<List<RoomParticipant>> upsertRoomParticipant(
            @Header("Prefer") String prefer,
            @Query("on_conflict") String onConflict,
            @Body Map<String, Object> data);

    /** Cập nhật trạng thái của thí sinh trong phòng thi */
    @PATCH("rest/v1/room_participants")
    Call<Void> updateRoomParticipantStatus(
            @Query("exam_id") String examIdEq,
            @Query("room_code") String roomCodeEq,
            @Query("student_id") String studentIdEq,
            @Body Map<String, Object> data);

    /** Xóa thí sinh khỏi danh sách phòng thi */
    @DELETE("rest/v1/room_participants")
    Call<Void> deleteRoomParticipant(
            @Query("exam_id") String examIdEq,
            @Query("room_code") String roomCodeEq,
            @Query("student_id") String studentIdEq);

    // ==========================================
    // GRADING & REPORT: BÁO CÁO & CHẤM ĐIỂM
    // ==========================================

    /** Lấy chi tiết bài nộp kèm thông tin bài thi và người dùng */
    @GET("rest/v1/submissions?select=*,exams(*),profiles(*)")
    Call<List<Submission>> getSubmissionDetails(@Query("id") String idFilter);

    /** Lấy snapshot xem lại bài làm */
    @GET("rest/v1/submissions?select=id,review_snapshot")
    Call<List<Submission>> reportSnapshots(@Query("id") String idFilter);

    /** Lấy danh sách báo cáo làm bài của toàn lớp */
    @GET("rest/v1/submissions?select=*,profiles(*)&status=neq.IN_PROGRESS&order=submitted_at.desc")
    Call<List<Submission>> getClassReport(@Query("exam_id") String examIdFilter);

    /** Lấy câu trả lời chi tiết của một lượt nộp bài */
    @GET("rest/v1/submission_answers?select=*,questions(*,options(*))")
    Call<List<SubmissionAnswer>> getSubmissionAnswers(@Query("submission_id") String submissionIdFilter);

    /** Lấy danh sách ghi nhận vi phạm theo lượt nộp */
    @GET("rest/v1/cheat_logs?order=left_at.asc")
    Call<List<CheatLog>> getCheatLogs(@Query("submission_id") String submissionIdFilter);

    // ==========================================
    // EXAM ROOM SESSIONS: PHIÊN PHÒNG THI ĐÃ ĐÓNG
    // ==========================================

    /** Lấy thông tin phiên phòng thi theo ID */
    @GET("rest/v1/exam_room_sessions")
    Call<List<ExamRoomSession>> getSessionById(@Query("id") String idFilter);

    /** Lấy danh sách các phiên phòng thi của giáo viên */
    @GET("rest/v1/exam_room_sessions")
    Call<List<ExamRoomSession>> getExamRoomSessions(@Query("teacher_id") String teacherIdEq, @Query("order") String order);

    /** Lưu/Cập nhật (upsert) phiên phòng thi */
    @retrofit2.http.Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/exam_room_sessions")
    Call<List<ExamRoomSession>> upsertExamRoomSession(@Query("on_conflict") String onConflict, @Body Map<String, Object> data);

    /** Xóa phiên phòng thi */
    @DELETE("rest/v1/exam_room_sessions")
    Call<Void> deleteExamRoomSession(@Query("id") String idFilter);

    /** Lấy các bài nộp theo phòng thi */
    @GET("rest/v1/submissions?select=*,profiles(*)")
    Call<List<Submission>> getSubmissionsByRoom(@Query("exam_id") String examIdEq, @Query("room_code") String roomCodeEq);

    // ==========================================
    // RESULT STUDENTS: KẾT QUẢ THI THEO PHIÊN
    // ==========================================

    /** Lưu kết quả thi của danh sách sinh viên theo phiên */
    @retrofit2.http.Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/exam_room_result_students?columns=session_id,exam_id,room_code,student_id,student_name,student_email,status,submission_id,score,total_correct,total_questions,leave_count,started_at,submitted_at")
    Call<List<ExamRoomResultStudent>> upsertExamRoomResultStudents(@Query("on_conflict") String onConflict, @Body List<Map<String, Object>> data);

    /** Lấy kết quả thi sinh viên theo ID phiên phòng thi */
    @GET("rest/v1/exam_room_result_students")
    Call<List<ExamRoomResultStudent>> getExamRoomResultStudents(@Query("session_id") String sessionIdEq);

    /** Xóa kết quả thi sinh viên theo phiên phòng thi */
    @DELETE("rest/v1/exam_room_result_students")
    Call<Void> deleteExamRoomResultStudents(@Query("session_id") String sessionIdFilter);

    // ==========================================
    // EXAM ROOMS: THÔNG TIN PHÒNG THI
    // ==========================================

    /** Lấy danh sách phòng thi của giáo viên */
    @GET("rest/v1/exam_rooms")
    Call<List<ExamRoom>> getExamRoomsByTeacher(@Query("teacher_id") String teacherIdFilter, @Query("order") String order);

    /** Lấy thông tin phòng thi theo mã phòng */
    @GET("rest/v1/exam_rooms")
    Call<List<ExamRoom>> getExamRoomByCode(@Query("room_code") String roomCodeFilter);

    /** Lấy thông tin phòng thi theo ID */
    @GET("rest/v1/exam_rooms")
    Call<List<ExamRoom>> getExamRoomById(@Query("id") String idFilter);

    /** Tạo phòng thi mới */
    @POST("rest/v1/exam_rooms")
    Call<List<ExamRoom>> createExamRoom(@Header("Prefer") String prefer, @Body Map<String, Object> examRoom);

    /** Cập nhật thông tin phòng thi */
    @PATCH("rest/v1/exam_rooms")
    Call<List<ExamRoom>> updateExamRoom(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body Map<String, Object> data);

    /** Xóa phòng thi */
    @DELETE("rest/v1/exam_rooms")
    Call<Void> deleteExamRoom(@Query("id") String idFilter);

    // ==========================================
    // USER SESSIONS: QUẢN LÝ PHIÊN ĐĂNG NHẬP
    // ==========================================

    /** Lưu/Cập nhật phiên đăng nhập duy nhất của người dùng */
    @retrofit2.http.Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/user_sessions")
    Call<List<UserSession>> upsertUserSession(@Query("on_conflict") String onConflict, @Body Map<String, Object> data);

    /** Lấy thông tin phiên đăng nhập của người dùng */
    @GET("rest/v1/user_sessions")
    Call<List<UserSession>> getUserSession(@Query("user_id") String userIdFilter);

    /** Xóa phiên đăng nhập người dùng */
    @DELETE("rest/v1/user_sessions")
    Call<okhttp3.ResponseBody> deleteUserSession(@Query("user_id") String userIdFilter, @Query("active_session_id") String activeSessionIdFilter);
}
