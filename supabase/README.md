# Chấm điểm và tra cứu bài thi

Hai tệp trong thư mục migrations đã được áp dụng trực tiếp trên dự án Supabase của AzotaMini ngày 22/12/2026. Không chạy lại trên cùng cơ sở dữ liệu. Khi chuyển sang môi trường khác, cần có sẵn các bảng của AzotaMini. Áp dụng cả hai tệp theo thứ tự tên trước khi mở phòng mới. Cập nhật ứng dụng trên thiết bị giáo viên và sinh viên trong cùng đợt triển khai.

## Migration mới cần áp dụng

`202612250001_exam_live_progress_and_clock.sql` là migration bổ sung, chưa được áp dụng trên Supabase. Chạy sau hai migration ngày 22/12/2026 trước khi cài bản ứng dụng này. Migration thêm các cột tiến độ vào `room_participants` và hai RPC `student_exam_context`, `update_exam_progress`; không xóa dữ liệu hiện có.

## Các thao tác của sinh viên

- Sau khi tham gia phòng và chuyển sang IN_PROGRESS, ứng dụng gọi `student_exam_questions` với mã định danh phòng, đề và mã vào phòng. Kết quả không có trường đánh dấu phương án đúng.
- `grade_exam` xác định tài khoản từ phiên đăng nhập. Mỗi câu có một mục gồm mã câu, mã phương án đã chọn nếu có và cờ đánh dấu. Máy chủ kiểm tra mã câu, phương án, tính điểm trên thang 10 và làm tròn đến một chữ số thập phân. Một giao dịch ghi bài, chi tiết và trạng thái phòng. Gửi lại cùng bài trả về điểm đã lưu.
- `student_results` chỉ trả bài đã nộp của người gọi. Không truyền mã bài để xem lịch sử. Truyền mã bài để xem chi tiết. Quyền xem đáp án được chốt theo cấu hình phòng lúc nộp.
- Đồng hồ làm bài lấy `exam_started_at`, `server_now` và thời lượng từ RPC `student_exam_context`, rồi đếm bằng monotonic clock của Android. Máy chủ hiện chưa từ chối bài nộp muộn độc lập theo deadline. Bài làm tạm trên thiết bị vẫn cần mạng để gửi.
- `update_exam_progress` lưu câu hiện tại, số câu đã trả lời và số câu đánh dấu. Giáo viên nhận các thay đổi `room_participants` qua Realtime.

## Báo cáo của giáo viên

Mở chi tiết ca thi rồi chọn **Thống kê** hoặc **Xuất Excel**. Báo cáo tính trên cả phòng, kể cả khi đang lọc danh sách. Điểm trống không tính vào trung bình. Các nhóm điểm phân tách tại 5, 6,5 và 8. Tỷ lệ đúng của một câu tính trên các bài có dữ liệu của chính câu đó, kể cả trường hợp bỏ trống. Dữ liệu cũ có thể thiếu chi tiết, số bài dùng được hiển thị trong thống kê.

Tệp Excel có ba trang tính. Bảng điểm chứa họ tên và email, nên lưu ở vị trí có giới hạn người xem. Android cho chọn nơi lưu qua bộ chọn tài liệu hệ thống.

## Kiểm tra sau triển khai

Dùng hai tài khoản thử để kiểm tra đăng nhập, phòng chờ, đảo đề, khôi phục, gửi lại cùng bài, lịch sử, quyền xem, báo cáo sau khi đóng phòng và tệp Excel. Đối chiếu cả trường hợp giáo viên bật và tắt xem đáp án. Không đưa khóa quản trị Supabase vào ứng dụng Android.
