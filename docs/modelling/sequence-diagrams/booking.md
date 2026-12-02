# Sequence diagram — Đặt phòng

Sơ đồ dưới đây mô tả luồng hiện hành. Sinh viên đặt phòng tự học được xác nhận tự động khi hợp lệ; đặt phòng lớp học của giảng viên cần quản trị viên xét duyệt.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as Giao diện web
    participant API as Reservation API
    participant Service as Reservation Service
    participant DB as PostgreSQL
    actor Admin as Quản trị viên

    Người dùng->>UI: Chọn phòng và khung giờ
    UI->>API: Gửi yêu cầu đặt phòng
    API->>Service: Kiểm tra dữ liệu, loại phòng và quyền
    Service->>Service: Kiểm tra thời gian bắt đầu ở tương lai
    Service->>DB: Khóa phòng và tìm lịch đang chờ/đã duyệt bị giao nhau
    alt Thời gian sai, phòng không hợp lệ hoặc trùng lịch
        DB-->>Service: Có lỗi hoặc xung đột
        Service-->>API: Trả lỗi nghiệp vụ
        API-->>UI: Câu báo lỗi tiếng Việt
    else Sinh viên đặt phòng tự học
        Service->>DB: Lưu yêu cầu đã được xác nhận
        DB-->>Service: Đã lưu
        Service-->>API: Kết quả đặt phòng đã xác nhận
        API-->>UI: Thông báo đặt phòng thành công
    else Giảng viên đặt phòng lớp học
        Service->>DB: Lưu yêu cầu chờ xét duyệt
        DB-->>Service: Đã lưu yêu cầu
        Service-->>API: Kết quả đang chờ xét duyệt
        API-->>UI: Thông báo đã gửi yêu cầu
        Admin->>UI: Duyệt hoặc từ chối yêu cầu
        UI->>API: Gửi quyết định
        API->>DB: Cập nhật kết quả xét duyệt
        DB-->>API: Kết quả đã lưu
        API-->>UI: Thông báo yêu cầu đã được duyệt hoặc bị từ chối
    end
```

Ảnh [07c_sequence_dat_phong.png](../../images/07c_sequence_dat_phong.png) là sơ đồ lịch sử, mô tả mọi yêu cầu ở trạng thái chờ duyệt. Sơ đồ Mermaid phía trên mới là luồng hiện hành.
