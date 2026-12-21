# Hướng dẫn sử dụng module :core cho Nhóm 2 & Nhóm 3

Module `:core` đã cấu hình sẵn Retrofit, Session và toàn bộ API kết nối với Supabase. Các bạn làm theo hướng dẫn sau để lấy dữ liệu.

## 1. Lấy thông tin phiên đăng nhập (Session)
Dùng `SessionManager` để lấy token, userId và thông tin user hiện tại.

```java
SessionManager session = new SessionManager(requireContext());
if (session.isLoggedIn()) {
    String userId = session.getUserId();
    String role = session.getRole();
    // ...
}
```

## 2. Gọi API với Retrofit
`RetrofitClient` là Singleton đóng gói sẵn `SupabaseAuthApi` và `SupabaseRestApi`. Header `apikey` và `Authorization` đã được tự động gắn.

```java
SupabaseRestApi api = RetrofitClient.getInstance(requireContext()).getRestApi();

// Ví dụ: Lấy đề thi theo exam_code (Tính năng của Nhóm 2)
api.getExamByCode("eq.DEMO01").enqueue(new Callback<List<Exam>>() {
    @Override
    public void onResponse(Call<List<Exam>> call, Response<List<Exam>> response) {
        if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
            Exam exam = response.body().get(0);
            // Xử lý exam
        }
    }
    // ... onFailure
});
```

### Các hàm API chính của Nhóm 2 (Exam Room)
- `api.getExamByCode("eq." + examCode)`
- `api.getSubmission("eq." + examId, "eq." + studentId)`
- `api.createSubmission("return=representation", submission)`
- `api.updateSubmission("return=representation", "eq." + submissionId, submission)`
- `api.upsertSubmissionAnswers("resolution=merge-duplicates,return=representation", "submission_id,question_id", answers)`
- `api.createCheatLog(cheatLog)`

### Các hàm API chính của Nhóm 3 (Grading Report)
- `api.getSubmissionDetails("eq." + submissionId)`
- `api.getStudentHistory("eq." + studentId)`
- `api.getClassReport("eq." + examId)`
- `api.getSubmissionAnswers("eq." + submissionId)`
- `api.getCheatLogs("eq." + submissionId)`

Mã đề test mẫu: `DEMO01`
