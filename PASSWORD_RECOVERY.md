# Quên mật khẩu trên AzotaMini

Giáo viên và sinh viên sử dụng chung luồng khôi phục bằng mã email.

## Cấu hình Supabase

Trong dự án Supabase của ứng dụng, mở **Authentication → Email Templates → Reset Password**. Nếu mẫu hiện tại chỉ chứa liên kết, thay nội dung bằng mẫu dưới đây để người dùng có mã nhập trong ứng dụng. Thay đổi này áp dụng cho mọi ứng dụng dùng chung dự án Supabase.

```html
<h2>Đặt lại mật khẩu AzotaMini</h2>
<p>Nhập mã sau trong ứng dụng để đặt lại mật khẩu.</p>
<p><strong>{{ .Token }}</strong></p>
<p>Không chia sẻ mã với người khác. Nếu bạn không yêu cầu đổi mật khẩu, hãy bỏ qua email này.</p>
```

Lưu mẫu và kiểm tra cấu hình gửi thư của dự án. Xem [tài liệu mẫu email của Supabase](https://supabase.com/docs/guides/auth/auth-email-templates).

## Kiểm tra

- Chạy `gradlew.bat :core:testDebugUnitTest :app:assembleDebug`. Dự án dùng Java, XML và JUnit 4. Các bài kiểm thử ViewModel dùng phản hồi HTTP giả lập, không liên hệ Supabase.
- Dùng tài khoản thử nghiệm đã đăng ký, chọn đúng vai trò, nhập email rồi chọn **Quên mật khẩu?** → **Gửi mã xác minh**.
- Nhập mã từ email. Nếu gửi lại, dùng mã mới nhất. Nhập và xác nhận mật khẩu mới rồi lưu.
- Kiểm tra màn hình đăng nhập giữ đúng vai trò và email, xóa mật khẩu cũ. Đăng nhập bằng mật khẩu mới.
