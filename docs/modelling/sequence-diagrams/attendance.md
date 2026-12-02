# Sequence diagram — Điểm danh

Luồng hiện hành: quét QR thành công sẽ gửi yêu cầu xác nhận điểm danh ngay. Chỉ khi QR không đọc được, sinh viên mới nhập mã thủ công dự phòng.

```mermaid
sequenceDiagram
    actor Teacher as Giảng viên
    actor Student as Sinh viên
    participant UI as Giao diện web
    participant API as Attendance API
    participant Service as Attendance Service
    participant DB as PostgreSQL

    Teacher->>UI: Mở điểm danh cho buổi học
    UI->>API: Yêu cầu tạo mã QR và mã thủ công
    API->>Service: Kiểm tra quyền và cửa sổ điểm danh
    Service->>DB: Tạo mã có thời hạn tối đa 2 phút
    DB-->>Service: QR token và mã thủ công
    Service-->>UI: Hiển thị QR, mã thủ công và thời hạn

    Student->>UI: Chọn buổi học và quét QR
    alt QR đọc được
        UI->>API: Gửi token với phương thức QR
    else Không quét được QR
        Student->>UI: Nhập mã thủ công dự phòng
        UI->>API: Gửi mã với phương thức mã thủ công
    end
    API->>Service: Kiểm tra mã và lượt đặt ghế
    Service->>DB: Xác nhận mã và ghi nhận điểm danh
    DB-->>Service: Kết quả điểm danh
    Service-->>API: Kết quả theo phương thức đã dùng
    API-->>UI: Hiển thị xác nhận hoặc lý do không thành công
```

Ảnh [07b_sequence_diem_danh.png](../../images/07b_sequence_diem_danh.png) là sơ đồ lịch sử, chưa thể hiện rõ việc quét QR tự gửi xác nhận. Sơ đồ Mermaid phía trên là luồng hiện hành.
