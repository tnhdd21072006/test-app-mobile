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

public interface SupabaseRestApi {
    // Auth/Profile
    @GET("rest/v1/profiles")
    Call<List<UserProfile>> getProfile(@Query("id") String idFilter);

    @PATCH("rest/v1/profiles")
    Call<Void> updateProfileMap(@Query("id") String idEq, @Body Map<String, Object> body);

    @retrofit2.http.PUT("auth/v1/user")
    Call<com.example.azotamini.core.model.auth.AuthResponse> updateAuthUser(@Body Map<String, Object> body);

    @retrofit2.http.Headers({"Content-Type: image/jpeg", "x-upsert: true"})
    @POST("storage/v1/object/avatars/{userId}/avatar.jpg")
    Call<okhttp3.ResponseBody> uploadAvatar(
            @retrofit2.http.Path("userId") String userId,
            @Body okhttp3.RequestBody imageBody
    );

    // feature-teacher
    @GET("rest/v1/exams")
    Call<List<Exam>> getExamsByTeacher(@Query("teacher_id") String teacherIdFilter);

    @POST("rest/v1/exams")
    Call<List<Exam>> createExam(@Header("Prefer") String prefer, @Body Exam exam);

    @PATCH("rest/v1/exams")
    Call<List<Exam>> updateExam(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body Exam exam);

    @PATCH("rest/v1/exams")
    Call<List<Exam>> updateExamMap(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body Map<String, Object> exam);

    @PATCH("rest/v1/exams")
    Call<List<Exam>> updateExamBody(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body okhttp3.RequestBody body);

    @DELETE("rest/v1/exams")
    Call<Void> deleteExam(@Query("id") String idFilter);

    @GET("rest/v1/questions?select=*,options(*)&order=order_index.asc")
    Call<List<Question>> getQuestionsWithOptions(@Query("exam_id") String examIdFilter);

    @POST("rest/v1/questions")
    Call<List<Question>> createQuestion(@Header("Prefer") String prefer, @Body Question question);

    @DELETE("rest/v1/questions")
    Call<Void> deleteQuestion(@Query("id") String idFilter);

    @PATCH("rest/v1/questions")
    Call<Void> updateQuestion(@Query("id") String idFilter, @Body Map<String, Object> body);

    @GET("rest/v1/options")
    Call<List<Option>> getQuestionOptions(@Query("question_id") String questionIdFilter);

    @POST("rest/v1/options")
    Call<Void> createOptions(@Body List<Option> options);

    @PATCH("rest/v1/options")
    Call<Void> updateOption(@Query("id") String idFilter, @Body Map<String, Object> body);

    // feature-exam-room
    @GET("rest/v1/exams")
    Call<List<Exam>> getExamByCode(@Query("exam_code") String examCodeFilter);

    @GET("rest/v1/exams")
    Call<List<Exam>> getExamById(@Query("id") String idFilter);

    @GET("rest/v1/submissions")
    Call<List<Submission>> getSubmission(@Query("exam_id") String examId, @Query("student_id") String studentId, @Query("room_code") String roomCode);

    @POST("rest/v1/submissions")
    Call<List<Submission>> createSubmission(@Header("Prefer") String prefer, @Body Submission submission);

    @PATCH("rest/v1/submissions")
    Call<List<Submission>> updateSubmission(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body Submission submission);

    @retrofit2.http.Headers("Prefer: return=representation")
    @PATCH("rest/v1/submissions")
    Call<List<Submission>> finalizeSubmission(@Query("id") String idFilter, @Body Map<String, String> data);

    @PATCH("rest/v1/submissions")
    Call<Void> updateSubmissionPatchMap(@Query("id") String idFilter, @Body Map<String, Object> data);

    @GET("rest/v1/submissions")
    Call<List<Submission>> getSubmissionsByExam(@Query("exam_id") String examIdFilter);

    @POST("rest/v1/submission_answers?columns=submission_id,question_id,selected_option_id,is_flagged,is_correct")
    Call<List<SubmissionAnswer>> upsertSubmissionAnswers(
            @Header("Prefer") String prefer,
            @Query("on_conflict") String onConflict,
            @Body List<SubmissionAnswer> answers);

    @POST("rest/v1/cheat_logs")
    Call<List<CheatLog>> createCheatLog(@Header("Prefer") String prefer, @Body CheatLog cheatLog);

    @GET("rest/v1/cheat_logs?order=created_at.asc")
    Call<List<CheatLog>> getCheatLogsBySubmission(@Query("submission_id") String submissionIdEq);

    @GET("rest/v1/cheat_logs?order=created_at.asc")
    Call<List<CheatLog>> getCheatLogsByRoom(@Query("exam_id") String examIdEq, @Query("room_code") String roomCodeEq, @Query("student_id") String studentIdEq);

    @PATCH("rest/v1/cheat_logs")
    Call<Void> updateCheatLog(@Query("id") String idEq, @Body CheatLog cheatLog);

    @PATCH("rest/v1/cheat_logs")
    Call<Void> updateCheatLogsSubmissionId(
            @Query("exam_id") String examIdEq,
            @Query("room_code") String roomCodeEq,
            @Query("student_id") String studentIdEq,
            @Query("submission_id") String submissionIdIsNull,
            @Body java.util.Map<String, Object> data);

    // feature-room-participants
    @GET("rest/v1/room_participants")
    Call<List<RoomParticipant>> getRoomParticipants(@Query("exam_id") String examIdEq, @Query("room_code") String roomCodeEq, @Query("order") String order);

    @POST("rest/v1/room_participants")
    Call<List<RoomParticipant>> upsertRoomParticipant(
            @Header("Prefer") String prefer,
            @Query("on_conflict") String onConflict,
            @Body Map<String, Object> data);

    @PATCH("rest/v1/room_participants")
    Call<Void> updateRoomParticipantStatus(
            @Query("exam_id") String examIdEq,
            @Query("room_code") String roomCodeEq,
            @Query("student_id") String studentIdEq,
            @Body Map<String, Object> data);

    @DELETE("rest/v1/room_participants")
    Call<Void> deleteRoomParticipant(
            @Query("exam_id") String examIdEq,
            @Query("room_code") String roomCodeEq,
            @Query("student_id") String studentIdEq);

    // feature-grading-report
    @GET("rest/v1/submissions?select=*,exams(*),profiles(*)")
    Call<List<Submission>> getSubmissionDetails(@Query("id") String idFilter);

    @GET("rest/v1/submissions?select=*,exams(*),profiles(*)&status=neq.IN_PROGRESS")
    Call<List<Submission>> getStudentHistory(@Query("student_id") String studentIdFilter);

    @GET("rest/v1/submissions?select=*,profiles(*)&status=neq.IN_PROGRESS&order=submitted_at.desc")
    Call<List<Submission>> getClassReport(@Query("exam_id") String examIdFilter);

    @GET("rest/v1/submission_answers?select=*,questions(*,options(*))")
    Call<List<SubmissionAnswer>> getSubmissionAnswers(@Query("submission_id") String submissionIdFilter);

    @GET("rest/v1/cheat_logs?order=left_at.asc")
    Call<List<CheatLog>> getCheatLogs(@Query("submission_id") String submissionIdFilter);

    // feature-exam-room-sessions
    @GET("rest/v1/exam_room_sessions")
    Call<List<ExamRoomSession>> getSessionById(@Query("id") String idFilter);

    @GET("rest/v1/exam_room_sessions")
    Call<List<ExamRoomSession>> getExamRoomSessions(@Query("teacher_id") String teacherIdEq, @Query("order") String order);

    @retrofit2.http.Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/exam_room_sessions")
    Call<List<ExamRoomSession>> upsertExamRoomSession(@Query("on_conflict") String onConflict, @Body Map<String, Object> data);

    @DELETE("rest/v1/exam_room_sessions")
    Call<Void> deleteExamRoomSession(@Query("id") String idFilter);

    @GET("rest/v1/submissions?select=*,profiles(*)")
    Call<List<Submission>> getSubmissionsByRoom(@Query("exam_id") String examIdEq, @Query("room_code") String roomCodeEq);

    // feature-exam-room-result-students
    @retrofit2.http.Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/exam_room_result_students?columns=session_id,exam_id,room_code,student_id,student_name,student_email,status,submission_id,score,total_correct,total_questions,leave_count,started_at,submitted_at")
    Call<List<ExamRoomResultStudent>> upsertExamRoomResultStudents(@Query("on_conflict") String onConflict, @Body List<Map<String, Object>> data);

    @GET("rest/v1/exam_room_result_students")
    Call<List<ExamRoomResultStudent>> getExamRoomResultStudents(@Query("session_id") String sessionIdEq);

    @DELETE("rest/v1/exam_room_result_students")
    Call<Void> deleteExamRoomResultStudents(@Query("session_id") String sessionIdFilter);

    // feature-exam-rooms
    @GET("rest/v1/exam_rooms")
    Call<List<ExamRoom>> getExamRoomsByTeacher(@Query("teacher_id") String teacherIdFilter, @Query("order") String order);

    @GET("rest/v1/exam_rooms")
    Call<List<ExamRoom>> getExamRoomByCode(@Query("room_code") String roomCodeFilter);

    @GET("rest/v1/exam_rooms")
    Call<List<ExamRoom>> getExamRoomById(@Query("id") String idFilter);

    @POST("rest/v1/exam_rooms")
    Call<List<ExamRoom>> createExamRoom(@Header("Prefer") String prefer, @Body Map<String, Object> examRoom);

    @PATCH("rest/v1/exam_rooms")
    Call<List<ExamRoom>> updateExamRoom(@Header("Prefer") String prefer, @Query("id") String idFilter, @Body Map<String, Object> data);

    @DELETE("rest/v1/exam_rooms")
    Call<Void> deleteExamRoom(@Query("id") String idFilter);

    // feature-user-sessions
    @retrofit2.http.Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/user_sessions")
    Call<List<UserSession>> upsertUserSession(@Query("on_conflict") String onConflict, @Body Map<String, Object> data);

    @GET("rest/v1/user_sessions")
    Call<List<UserSession>> getUserSession(@Query("user_id") String userIdFilter);

    @DELETE("rest/v1/user_sessions")
    Call<okhttp3.ResponseBody> deleteUserSession(@Query("user_id") String userIdFilter, @Query("active_session_id") String activeSessionIdFilter);
}
