# Backlog chức năng Smart Campus

Backlog này đối chiếu phạm vi yêu cầu với mã nguồn hiện tại. “Đã có trong mã nguồn” không đồng nghĩa với việc đã được kiểm thử hoặc triển khai production.

| ID | Nhóm | Hạng mục | Tiêu chí chấp nhận chính | Hiện trạng |
| --- | --- | --- | --- | --- |
| SC-01 | Tài khoản | Đăng nhập và phân quyền theo vai trò | Tài khoản hợp lệ đăng nhập được; API chặn thao tác ngoài quyền. | Đã có trong mã nguồn |
| SC-02 | Phòng | Xem phòng, sức chứa, trạng thái và lịch | Có thể tra cứu phòng và khoảng thời gian sử dụng. | Đã có trong mã nguồn |
| SC-03 | Đặt phòng | Sinh viên đặt phòng tự học | Khoảng giờ hợp lệ, không xung đột thì trả về đặt phòng đã xác nhận ngay; giờ quá khứ hoặc trùng lịch bị từ chối bằng thông báo dễ hiểu. | Đã có trong mã nguồn |
| SC-04 | Đặt phòng | Giảng viên yêu cầu phòng lớp học | Yêu cầu chờ quản trị viên duyệt hoặc từ chối; chỉ lịch đã duyệt mới cho phép sinh viên đặt ghế. | Đã có trong mã nguồn |
| SC-05 | Đặt phòng | Ngăn trùng lịch | Các khoảng thời gian giao nhau không được cùng giữ một phòng; kiểm tra vẫn có hiệu lực khi ghi đồng thời. | Đã có trong mã nguồn |
| SC-06 | Buổi học | Tạo và quản lý buổi học gắn với yêu cầu phòng | Buổi học gắn phòng, thời gian, học phần và giảng viên; dữ liệu phục vụ lịch giảng dạy. | Đã có trong mã nguồn |
| SC-07 | Chỗ ngồi | Giữ, xác nhận và hủy chỗ | Chỉ chọn ghế phù hợp trước khi buổi học kết thúc; lượt giữ hết hạn sau 2 phút; mỗi sinh viên tối đa một ghế/buổi và không trùng lịch học. | Đã có trong mã nguồn |
| SC-08 | Điểm danh | Quét QR để xác nhận tự động | QR hợp lệ ghi nhận ngay phương thức `QR`, không yêu cầu nhập lại mã. | Đã có trong mã nguồn |
| SC-09 | Điểm danh | Nhập mã thủ công dự phòng | Có thể nhập mã riêng khi không quét được QR; lưu riêng phương thức `MANUAL_CODE`. | Đã có trong mã nguồn |
| SC-10 | Điểm danh | Xem và điều chỉnh kết quả | Giảng viên xem danh sách, chốt vắng và điều chỉnh kết quả kèm lý do theo quyền. | Đã có trong mã nguồn |
| SC-11 | Báo vắng | Gửi và xét duyệt yêu cầu báo vắng | Yêu cầu được gửi tới đúng người xét duyệt; kết quả được lưu và thông báo. | Đã có trong mã nguồn |
| SC-12 | Sự cố | Báo cáo và theo dõi sự cố phòng | Có thể báo sự cố và cập nhật tiến độ/phân công theo quyền. | Đã có trong mã nguồn |
| SC-13 | Quản trị | Quản lý phòng, thiết bị và tài khoản | Quản trị viên thao tác được theo quyền; phòng có lịch sử không bị xóa tùy tiện. | Đã có trong mã nguồn |
| SC-14 | Thông báo | Hiển thị thông báo bằng câu tiếng Việt | Thông báo dùng nội dung dễ hiểu, không phơi bày mã trạng thái nội bộ hoặc lỗi tiếng Anh. | Đã cập nhật giao diện và nội dung thông báo |

## Quy tắc xử lý hai loại đặt phòng

- **Phòng tự học của sinh viên:** xác nhận tự động ngay khi không có xung đột và dữ liệu hợp lệ.
- **Phòng lớp học của giảng viên:** tạo yêu cầu chờ quản trị viên xét duyệt; duyệt thì lịch được xác nhận, từ chối thì yêu cầu bị từ chối.
- Quy tắc trên là hai luồng riêng và cần được giữ nhất quán trong giao diện, API, tài liệu và kiểm thử.
