# Sequence diagram — Báo vắng

## Sinh viên xin vắng

Sinh viên chỉ gửi yêu cầu khi có ghế đã xác nhận; yêu cầu phải được gửi trước giờ học ít nhất 15 phút. Giảng viên phụ trách quyết định; khi duyệt, kết quả điểm danh được ghi là vắng có phép.

```mermaid
sequenceDiagram
    actor Student as Sinh viên
    actor Teacher as Giảng viên phụ trách
    participant UI as Giao diện web
    participant API as Absence API
    participant DB as PostgreSQL

    Student->>UI: Gửi lý do xin vắng
    UI->>API: POST /absence-requests/class-sessions/{sessionId}
    API->>DB: Kiểm tra ghế đã xác nhận và hạn gửi
    DB-->>API: Lưu yêu cầu chờ xét duyệt
    API-->>UI: Thông báo đã gửi yêu cầu
    Teacher->>UI: Duyệt hoặc từ chối yêu cầu
    UI->>API: PATCH /absence-requests/{id}
    API->>DB: Lưu quyết định; nếu duyệt, cập nhật điểm danh EXCUSED
    DB-->>UI: Trả kết quả xử lý
```

## Giảng viên báo vắng

Giảng viên gửi yêu cầu ít nhất 60 phút trước giờ bắt đầu. Quản trị viên xét duyệt; lịch của sinh viên chỉ thay đổi sau khi yêu cầu được duyệt, lúc đó booking và ghế liên quan được giải phóng.

```mermaid
sequenceDiagram
    actor Teacher as Giảng viên
    actor Admin as Quản trị viên
    participant UI as Giao diện web
    participant API as Class Session API
    participant DB as PostgreSQL

    Teacher->>UI: Gửi yêu cầu báo vắng cho buổi dạy
    UI->>API: PATCH /class-sessions/{id}/absence
    API->>DB: Kiểm tra quyền sở hữu buổi học và hạn 60 phút
    DB-->>API: Lưu yêu cầu chờ duyệt
    API-->>UI: Thông báo đã gửi yêu cầu
    Admin->>UI: Duyệt hoặc từ chối yêu cầu
    UI->>API: PATCH /class-sessions/{id}/absence/approve hoặc /reject
    API->>DB: Lưu quyết định
    Note over DB: Khi duyệt, booking và ghế được giải phóng; lịch được cập nhật và thông báo tạo ra
```

Ảnh [07d_sequence_bao_vang.png](../../images/07d_sequence_bao_vang.png) là bản minh họa ban đầu. Sơ đồ Mermaid ở trên mô tả các bước và người xét duyệt theo API hiện hành.
