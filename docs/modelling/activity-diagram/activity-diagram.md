# Activity diagram

## Sinh viên và buổi học

![Hình 1. Đặt chỗ ngồi](../../images/05a_activity_dat_cho_ngoi.png)

*Hình 1. Activity diagram — Đặt chỗ ngồi.*

Quy tắc thời gian bổ sung: sau khi buổi học kết thúc, sinh viên không thể giữ, xác nhận hoặc hủy ghế; lịch sử ghế vẫn đọc được. Xem [quy tắc database](../../../database/README.md).

Ảnh [05b_activity_diem_danh.png](../../images/05b_activity_diem_danh.png) là bản minh họa ban đầu. Luồng hiện hành ở phần Mermaid bên dưới phân biệt QR tự xác nhận và nhập mã dự phòng.

## Đặt phòng

Ảnh [05c_activity_dat_phong.png](../../images/05c_activity_dat_phong.png) là bản minh họa ban đầu. Dùng luồng Mermaid bên dưới để xem quy tắc đặt phòng hiện hành.

### Luồng đang triển khai

```mermaid
flowchart TD
    A[Chọn loại yêu cầu và khung giờ] --> B{Thời gian bắt đầu ở tương lai<br/>và trước thời gian kết thúc?}
    B -- Không --> X[Hiển thị lỗi thời gian bằng tiếng Việt]
    B -- Có --> C{Loại yêu cầu}
    C -- Sinh viên: phòng tự học --> D[Kiểm tra phòng hoạt động và lịch trùng]
    D --> E{Có xung đột?}
    E -- Có --> Y[Thông báo khung giờ không còn trống]
    E -- Không --> F[Tạo đặt phòng đã được xác nhận]
    F --> G[Thông báo đặt phòng thành công]
    C -- Giảng viên: phòng lớp học --> H[Kiểm tra phòng hoạt động và lịch trùng]
    H --> I{Có xung đột?}
    I -- Có --> Y
    I -- Không --> J[Tạo yêu cầu chờ quản trị viên xét duyệt]
    J --> K{Quản trị viên quyết định}
    K -- Duyệt --> L[Thông báo yêu cầu đã được duyệt]
    K -- Từ chối --> M[Thông báo yêu cầu đã bị từ chối]
```

## Luồng điểm danh hiện hành

```mermaid
flowchart TD
    A[Giảng viên mở cửa sổ điểm danh] --> B[Tạo QR và mã thủ công dự phòng]
    B --> C{Sinh viên quét được QR?}
    C -- Có --> D[Gửi QR để xác nhận điểm danh tự động]
    C -- Không --> E[Nhập mã thủ công]
    D --> F{Mã còn hiệu lực và sinh viên đã đặt ghế?}
    E --> F
    F -- Có --> G[Ghi nhận điểm danh theo phương thức QR hoặc mã thủ công]
    F -- Không --> H[Hiển thị lý do không thể điểm danh]
```

## Báo vắng

![Hình 4. Báo vắng của giảng viên](../../images/05d_activity_bao_vang_gv.png)

*Hình 4. Activity diagram — Báo vắng của giảng viên.*

![Hình 5. Báo vắng của sinh viên](../../images/05e_activity_bao_vang_sv.png)

*Hình 5. Activity diagram — Báo vắng của sinh viên.*
