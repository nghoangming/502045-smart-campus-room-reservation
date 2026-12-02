# Mô hình dữ liệu hiện hành

Ảnh [08_erd_tong_the.png](../../images/08_erd_tong_the.png) là ERD từ giai đoạn đầu; ảnh chưa có các bảng tài khoản khôi phục, phiên đăng nhập và khóa đăng nhập được thêm về sau. Dùng các migration `database/migrations/001`–`029` làm nguồn chuẩn khi cần toàn bộ cột, khóa ngoại, chỉ mục, trigger và constraint.

## Các nhóm bảng hiện có

| Nhóm | Bảng chính |
|---|---|
| Tài khoản và quyền | `users`, `roles`, `permissions`, `user_roles`, `role_permissions`, `user_invites`, `faculties`, `student_intake`, `student_code_sequence` |
| Phiên và khôi phục tài khoản | `account_action_tokens`, `auth_sessions`, `auth_refresh_tokens`, `auth_login_attempts`, `auth_login_failures` |
| Phòng và lịch | `rooms`, `seats`, `bookings`, `class_sessions`, `seat_reservations` |
| Điểm danh và báo vắng | `checkin_challenges`, `attendance`, `absence_requests` |
| Vận hành | `resources`, `incidents`, `notifications`, `audit_logs`, cùng các bảng nền cũ `booking_seats` và `checkins` |
| Quy tắc và truy vấn | `workflow_rules`; các view `room_capacity`, `own_attendance`, `class_session_calendar`, `student_faculty_calendar`, `class_seat_availability` |

## Quan hệ nghiệp vụ chính

- `user_roles` liên kết nhiều-nhiều tài khoản với vai trò; `role_permissions` liên kết vai trò với quyền.
- `bookings` tham chiếu phòng và người tạo; `class_sessions` gắn buổi học với booking. `seat_reservations` nối sinh viên, buổi học và ghế.
- `attendance` lưu kết quả của sinh viên trong buổi học; `checkin_challenges` giữ mã QR/mã thủ công có thời hạn. `absence_requests` lưu yêu cầu vắng và người xét duyệt.
- `resources` và `incidents` gắn thiết bị/sự cố với phòng; `notifications` và `audit_logs` lưu kết quả thông báo và lịch sử thao tác.
- `auth_sessions` thuộc về `users`; `auth_refresh_tokens` thuộc về session. Bảng khóa đăng nhập chỉ lưu HMAC của email, không lưu địa chỉ email gốc.

Chi tiết quy tắc và thứ tự cập nhật schema nằm trong [database/README.md](../../../database/README.md). Khi ERD ảnh và migration khác nhau, migration đang áp dụng là định nghĩa có hiệu lực.
