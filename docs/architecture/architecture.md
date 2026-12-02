# Kiến trúc hệ thống

Kiến trúc hiện hành gồm Next.js ở phía trình duyệt, Spring Boot REST API và PostgreSQL. Một số phần truy cập dữ liệu dùng Spring Data JPA; phần lớn workflow nghiệp vụ dùng `JdbcTemplate` để gọi SQL, view và hàm trong migrations. Đặc tả API xem tại [openapi-spec.yaml](openapi-spec.yaml).

```mermaid
flowchart LR
    Browser[Trình duyệt] --> Next[Next.js app<br/>UI và proxy /api/v1]
    Next --> Controllers[Spring Boot controllers]
    Controllers --> Auth[Auth, JWT, RBAC]
    Controllers --> Services[Services nghiệp vụ]
    Auth --> Services
    Services --> Data[JdbcTemplate và Spring Data repositories]
    Data --> DB[(PostgreSQL)]
    DB --- Schema[Migrations 001–029<br/>constraints, triggers, views, functions]
```

## Luồng tài khoản hiện tại

Frontend Next.js gọi `/api/v1` qua rewrite đến Spring Boot. Access JWT có thời hạn 15 phút và gắn với phiên đang hoạt động; FE giữ token trong bộ nhớ, tự làm mới bằng refresh token xoay vòng trong cookie HttpOnly. Backend chỉ lưu SHA-256 của refresh token, thu hồi phiên khi đăng xuất, đổi/đặt lại mật khẩu hoặc phát hiện token đã dùng bị phát lại sau khoảng đệm cho yêu cầu đồng thời. Việc thu hồi phiên làm JWT của phiên đó mất hiệu lực ngay. Phiên hết hạn sau 7 ngày không hoạt động hoặc tối đa 30 ngày. Sau 5 lần đăng nhập sai trong 15 phút, định danh email bị khóa trong 15 phút; bảng đăng nhập chỉ lưu HMAC của email. `users.auth_version` từ migration 024 tiếp tục vô hiệu hóa JWT khi mật khẩu thay đổi; migration 029 lưu phiên, token refresh và trạng thái khóa. BE dùng PostgreSQL với các migration `database/migrations/001`–`029`.

Admin có thể tạo tài khoản giảng viên thủ công và nhập hồ sơ sinh viên từ CSV Google Form. Sinh viên được cấp mã/email đăng nhập theo khoa và năm; link kích hoạt được gửi đến email cá nhân trong hồ sơ. Khi người dùng muốn đổi email cá nhân, BE kiểm tra mật khẩu hiện tại rồi gửi link xác thực đến email mới; địa chỉ chỉ cập nhật sau khi link được dùng. Quên mật khẩu dùng email cá nhân đã xác thực, token một lần và trang đặt lại mật khẩu; sau đó người dùng đăng nhập lại. Các đường dẫn, payload và trạng thái triển khai được ghi trong OpenAPI.

Ảnh [02_kien_truc_phan_tang.png](../images/02_kien_truc_phan_tang.png) là bản chụp kiến trúc ban đầu, trước khi bổ sung refresh-token/session và các migration sau đó. Sơ đồ Mermaid và phần mô tả bằng chữ ở trên là mô tả hiện hành.
