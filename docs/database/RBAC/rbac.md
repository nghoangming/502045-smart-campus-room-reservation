# Phân quyền RBAC

Hệ thống có ba vai trò: ADMIN, TEACHER và STUDENT. Mỗi tài khoản được gán vai trò qua bảng `user_roles`, mỗi vai trò gắn với tập quyền qua `role_permissions`. Bộ quyền hiệu lực được tạo và điều chỉnh trong migrations `database/migrations/001`–`029`.

Ảnh [09_rbac.png](../../images/09_rbac.png) là bản chụp cũ; số lượng quyền trong ảnh không được xem là ma trận hiện hành. Khi kiểm tra quyền cụ thể, đối chiếu `permissions`, `role_permissions` và các kiểm tra trong backend.
