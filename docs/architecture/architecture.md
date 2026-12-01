# Kiến trúc hệ thống

Hệ thống Smart Campus chia thành 5 tầng: trình bày, API, nghiệp vụ, truy cập dữ liệu và cơ sở dữ liệu. Đặc tả API xem tại [openapi-spec.yaml](openapi-spec.yaml).

## Luồng tài khoản hiện tại

Frontend Next.js gọi `/api/v1` qua rewrite đến Spring Boot. Access JWT có thời hạn 15 phút và gắn với phiên đang hoạt động; FE giữ token trong bộ nhớ, tự làm mới bằng refresh token xoay vòng trong cookie HttpOnly. Backend chỉ lưu SHA-256 của refresh token, thu hồi phiên khi đăng xuất, đổi/đặt lại mật khẩu hoặc phát hiện token đã dùng bị phát lại sau khoảng đệm cho yêu cầu đồng thời. Việc thu hồi phiên làm JWT của phiên đó mất hiệu lực ngay. Phiên hết hạn sau 7 ngày không hoạt động hoặc tối đa 30 ngày. Sau 5 lần đăng nhập sai trong 15 phút, định danh email bị khóa trong 15 phút; bảng đăng nhập chỉ lưu HMAC của email. `users.auth_version` từ migration 024 tiếp tục vô hiệu hóa JWT khi mật khẩu thay đổi; migration 029 lưu phiên, token refresh và trạng thái khóa. BE dùng PostgreSQL với các migration `database/migrations/001`–`029`.

Admin có thể tạo tài khoản giảng viên thủ công và nhập hồ sơ sinh viên từ CSV Google Form. Sinh viên được cấp mã/email đăng nhập theo khoa và năm; link kích hoạt được gửi đến email cá nhân trong hồ sơ. Khi người dùng muốn đổi email cá nhân, BE kiểm tra mật khẩu hiện tại rồi gửi link xác thực đến email mới; địa chỉ chỉ cập nhật sau khi link được dùng. Quên mật khẩu dùng email cá nhân đã xác thực, token một lần và trang đặt lại mật khẩu; sau đó người dùng đăng nhập lại. Các đường dẫn, payload và trạng thái triển khai được ghi trong OpenAPI.

![Hình 1. Kiến trúc phân tầng](../images/02_kien_truc_phan_tang.png)

*Hình 1. Kiến trúc phân tầng của hệ thống Smart Campus.*
