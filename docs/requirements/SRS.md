# Đặc tả yêu cầu phần mềm (SRS)

**Sản phẩm:** Smart Campus – Quản lý phòng và hoạt động học tập

**Phiên bản tài liệu:** 1.2

**Cập nhật:** 30/11/2026

**Trạng thái:** Mô tả hành vi hiện có trong kho mã nguồn

## 1. Mục đích và phạm vi

Tài liệu mô tả yêu cầu của ứng dụng web Smart Campus theo các luồng đang được triển khai. Khi có khác biệt với mô hình hoặc mô tả cũ, các quy tắc nghiệp vụ tại tài liệu này phản ánh hành vi hiện tại của mã nguồn.

Hệ thống hỗ trợ quản lý phòng học, phòng tự học, buổi học, chỗ ngồi, điểm danh, báo vắng, thiết bị và sự cố. Các tác nhân chính là sinh viên, giảng viên và quản trị viên.

## 2. Tác nhân và quyền hạn

| Tác nhân | Nhu cầu chính |
| --- | --- |
| Sinh viên | Đặt phòng tự học; đặt hoặc hủy chỗ ngồi trong buổi học đủ điều kiện; điểm danh; gửi yêu cầu báo vắng; xem thông báo và lịch sử cá nhân. |
| Giảng viên | Gửi yêu cầu đặt phòng lớp học; quản lý buổi học được phân công; mở điểm danh QR, xem/chỉnh sửa kết quả điểm danh; báo vắng; gửi báo cáo sự cố. |
| Quản trị viên | Duyệt hoặc từ chối yêu cầu đặt phòng lớp học; quản lý phòng, thiết bị, người dùng và các yêu cầu cần xử lý. |
| Hệ thống | Xác thực tài khoản, kiểm tra quyền, lịch phòng và chỗ ngồi; ngăn đặt trùng; lưu lịch sử và phát thông báo. |

## 3. Yêu cầu chức năng

| Mã | Yêu cầu |
| --- | --- |
| FR-01 | Người dùng đăng nhập bằng tài khoản đã xác thực và chỉ được thao tác theo vai trò, quyền được cấp. |
| FR-02 | Người dùng có quyền xem danh sách phòng, loại phòng, sức chứa, trạng thái và lịch sử sử dụng phòng. |
| FR-03 | Sinh viên tạo yêu cầu đặt phòng tự học cho một phòng tự học đang hoạt động và một khoảng thời gian hợp lệ. Nếu không trùng lịch, hệ thống xác nhận đặt phòng ngay và thông báo thành công. |
| FR-04 | Giảng viên gửi yêu cầu sử dụng phòng lý thuyết hoặc phòng thực hành. Yêu cầu ở trạng thái chờ xét duyệt; quản trị viên có thể duyệt hoặc từ chối. Buổi học và việc cho sinh viên đặt ghế chỉ được sử dụng khi phòng đã được duyệt. |
| FR-05 | Hệ thống từ chối thời gian bắt đầu không ở tương lai hoặc không sớm hơn thời gian kết thúc. Hệ thống từ chối phòng không hoạt động, sai loại hoặc có lịch đang giữ phòng giao nhau về thời gian. |
| FR-06 | Sinh viên đặt tối đa một ghế trong mỗi buổi học đã được duyệt. Hệ thống tạo lượt giữ ghế có thời hạn 2 phút để sinh viên xác nhận; ghế đã giữ, đã đặt hoặc không thuộc phòng học không thể được chọn. Lịch học giao nhau của cùng sinh viên cũng bị từ chối. Sinh viên chỉ có thể giữ, xác nhận hoặc hủy ghế trước khi buổi học kết thúc. |
| FR-07 | Trong cửa sổ điểm danh của buổi học, giảng viên có thể tạo mã QR và mã thủ công dự phòng. Sinh viên đã đặt ghế quét QR để gửi điểm danh; khi xác thực QR thành công, hệ thống tự ghi nhận điểm danh. Nếu không quét được QR, sinh viên có thể nhập mã thủ công. Hai phương thức được ghi nhận riêng. |
| FR-08 | Điểm danh mở từ phút thứ 5 đến trước mốc sớm hơn giữa phút thứ 20 và giờ kết thúc buổi học. Mỗi mã QR/mã thủ công có hiệu lực tối đa 2 phút. Mặc định, check-in từ phút thứ 15 được phân loại là trễ; ngưỡng này được cấu hình trong `workflow_rules.late_after_minutes`. Giảng viên có thể điều chỉnh kết quả kèm lý do. |
| FR-09 | Sinh viên gửi yêu cầu báo vắng; giảng viên hoặc quản trị viên xem xét theo loại yêu cầu và quyền hạn. Kết quả được lưu và thông báo cho người liên quan. |
| FR-10 | Người dùng có quyền gửi báo cáo sự cố. Quản trị viên theo dõi, phân công và cập nhật trạng thái xử lý; trạng thái hiển thị bằng nhãn tiếng Việt. |
| FR-11 | Quản trị viên quản lý phòng, tài nguyên/thiết bị và tài khoản theo quyền được cấp. |
| FR-12 | Người dùng xem và đánh dấu đã đọc thông báo. Nội dung thông báo trình bày bằng câu tiếng Việt tự nhiên, không hiển thị mã trạng thái nội bộ. |
| FR-13 | Access JWT mặc định có hạn 15 phút; phiên tiếp tục khi refresh token được xoay vòng và còn trong hạn 7 ngày không hoạt động / 30 ngày tuyệt đối. Đăng xuất, đổi mật khẩu hoặc đặt lại mật khẩu thu hồi phiên. Sau 5 lần nhập sai trong 15 phút, đăng nhập theo email bị khóa 15 phút. |

## 4. Quy tắc nghiệp vụ trọng yếu

1. Khoảng thời gian đặt phòng phải có `thời điểm bắt đầu < thời điểm kết thúc`, và thời điểm bắt đầu phải ở tương lai.
2. Lịch phòng giao nhau bị xem là xung đột nếu lịch hiện có đang chờ duyệt hoặc đã được duyệt. Kiểm tra tại API và ràng buộc cơ sở dữ liệu cùng bảo vệ trước các yêu cầu đồng thời.
3. Đặt phòng tự học đủ điều kiện được xác nhận tự động; đặt phòng lớp học cần quản trị viên duyệt. Không áp dụng cùng một quy trình xét duyệt cho hai loại đặt phòng. Quy tắc này áp dụng cho yêu cầu mới; yêu cầu tự học cũ đang chờ duyệt vẫn giữ trạng thái hiện có.
4. Sinh viên chỉ được đặt ghế cho buổi học đã có đặt phòng được duyệt, trong thời gian buổi học còn hiệu lực và theo phạm vi khoa được cấp.
5. Quét QR thành công là thao tác xác nhận điểm danh. Nhập mã thủ công chỉ là phương án dự phòng và được lưu với phương thức `MANUAL_CODE`.
6. Mã QR và mã thủ công dùng cho cùng một lượt điểm danh có thời hạn ngắn; một sinh viên cần có lượt đặt ghế đã xác nhận.
7. Mã trạng thái nội bộ phục vụ trao đổi giữa API/cơ sở dữ liệu và giao diện phải được chuyển thành nhãn hoặc câu tiếng Việt trước khi hiển thị.

## 5. Yêu cầu phi chức năng

- **Bảo mật:** API cần xác thực; quyền truy cập được kiểm tra theo vai trò và quyền chức năng. Không tin cậy vai trò do client tự gửi. Access JWT có hạn 15 phút; refresh token ngẫu nhiên chỉ lưu dạng hash trong cơ sở dữ liệu, gửi qua cookie HttpOnly/SameSite=Strict và được xoay sau mỗi lần dùng. Phiên hết hạn sau 7 ngày không hoạt động hoặc tối đa 30 ngày. Năm lần nhập sai trong 15 phút khóa email trong 15 phút; bộ đếm lưu mã HMAC thay vì email gốc.
- **Toàn vẹn lịch:** Các thao tác đặt phòng/chỗ ngồi phải chống ghi nhận trùng kể cả khi nhiều yêu cầu xảy ra đồng thời.
- **Dễ sử dụng:** Nội dung hướng dẫn, lỗi, trạng thái và thông báo dành cho người dùng phải bằng tiếng Việt rõ nghĩa; không để lộ câu lỗi tiếng Anh hoặc thông tin lỗi kỹ thuật từ cơ sở dữ liệu.
- **Tương thích:** Giao diện web gọi backend REST API và lưu dữ liệu nghiệp vụ trong PostgreSQL.
- **Lịch sử:** Việc hủy, điều chỉnh điểm danh và thay đổi trạng thái liên quan phải giữ được dấu vết theo quy tắc hiện có.

## 6. Ngoài phạm vi xác nhận của tài liệu

Tài liệu này không khẳng định các chức năng triển khai ngoài những luồng nêu trên, chẳng hạn tích hợp gửi SMS/email thực tế, ứng dụng di động riêng hoặc triển khai production. Trạng thái kiểm thử/phát hành được theo dõi trong tài liệu kiểm thử và quy trình triển khai.

## 7. Liên kết tài liệu

- Danh sách yêu cầu và mức độ hiện thực: [backlog.md](./backlog.md)
- Use case: [use-case.md](../modelling/use-case/use-case.md)
- Luồng đặt phòng: [booking sequence](../modelling/sequence-diagrams/booking.md)
- Hợp đồng API: [OpenAPI](../architecture/openapi-spec.yaml)
