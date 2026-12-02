# Sequence diagram — Giữ ghế

Luồng sinh viên giữ ghế trong buổi học đã được duyệt. Hold hết hạn sau 2 phút; việc giữ, xác nhận hoặc hủy sau giờ kết thúc buổi học bị từ chối.

```mermaid
sequenceDiagram
    actor Student as Sinh viên
    participant UI as Giao diện web
    participant API as Seat Reservation API
    participant Service as SeatReservationService
    participant DB as PostgreSQL

    Student->>UI: Chọn buổi học và ghế còn trống
    UI->>API: POST /seat-reservations/hold
    API->>Service: Kiểm tra sinh viên, lịch và thời gian buổi học
    Service->>DB: hold_class_seat (tạo hold 2 phút)
    DB-->>Service: Hold ID và expiresAt
    Service-->>UI: Hiển thị thời hạn xác nhận
    Student->>UI: Xác nhận ghế
    UI->>API: PATCH /seat-reservations/{id}/confirm
    API->>Service: Xác nhận hold của sinh viên
    Service->>DB: confirm_class_seat
    alt Hold còn hạn và buổi học chưa kết thúc
        DB-->>Service: Lượt giữ chuyển thành ghế đã đặt
        Service-->>API: Trả đặt chỗ đã xác nhận
        API-->>UI: Hiển thị ghế đã được xác nhận
    else Hold hết hạn hoặc buổi học đã kết thúc
        DB-->>Service: Từ chối xác nhận
        Service-->>API: Trả lỗi nghiệp vụ
        API-->>UI: Hiển thị lý do không thể xác nhận
    end
```

Ảnh [07a_sequence_giu_ghe.png](../../images/07a_sequence_giu_ghe.png) là hình minh họa ban đầu; Mermaid phía trên thể hiện thêm mốc khóa sau khi buổi học kết thúc.
