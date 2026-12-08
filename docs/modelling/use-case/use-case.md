# Use case

## Quy tắc nghiệp vụ hiện hành

Các hình use case bên dưới là mô hình tổng quan theo vai trò; chúng không mô tả đầy đủ điều kiện và trạng thái của từng API. Khi đọc luồng đặt phòng, áp dụng hai kết quả khác nhau theo tác nhân và loại phòng:

- Sinh viên đặt phòng tự học: hệ thống xác nhận ngay nếu thời gian hợp lệ và không trùng lịch.
- Giảng viên đặt phòng lớp học: yêu cầu chờ quản trị viên duyệt hoặc từ chối.
- Sinh viên điểm danh: quét QR hợp lệ tự ghi nhận điểm danh; chỉ nhập mã thủ công khi không quét được QR. Mỗi phương thức được ghi nhận riêng.
- Các thông báo về duyệt, từ chối, hủy hoặc báo vắng phải dùng câu tiếng Việt tự nhiên, không hiển thị mã trạng thái nội bộ.

![Hình 1. Use case tổng quát](../../images/04d_usecase_tong_quat.png)

*Hình 1. Use case tổng quát của hệ thống.*

## Theo tác nhân

![Hình 2. Use case của Sinh viên](../../images/04a_usecase_sinh_vien.png)

*Hình 2. Use case của Sinh viên.*

![Hình 3. Use case của Giảng viên](../../images/04b_usecase_giang_vien.png)

*Hình 3. Use case của Giảng viên.*

![Hình 4. Use case của Admin](../../images/04c_usecase_admin.png)

*Hình 4. Use case của Admin / Ban giám hiệu.*

## Use case hệ thống

![Hình 5. Use case hệ thống và thông báo](../../images/04e_usecase_he_thong.png)

*Hình 5. Use case hệ thống và thông báo (UC-S01–UC-S06, UC-E01) cùng các use case sử dụng chúng.*

## Danh mục mã Use Case

Các hình dùng đúng bộ mã đã chốt trong đặc tả yêu cầu phiên bản 2.2: 28 Use Case nghiệp vụ `UC-01` đến `UC-28` và 7 Use Case kỹ thuật `UC-S01`–`UC-S06`, `UC-E01`. Mã và tác nhân tương ứng được liệt kê đầy đủ tại Bảng 2.4 của báo cáo và tại [Bảng 2.1 – Danh mục Use Case nghiệp vụ](../../report.docx).

| Nhóm | Use Case |
| --- | --- |
| Tài khoản và phiên | UC-01 đăng nhập, UC-02 duy trì phiên, UC-03 đổi mật khẩu, UC-04 đặt lại mật khẩu, UC-05 hồ sơ và xác thực email |
| Quản trị người dùng | UC-06 mời người dùng mới, UC-07 nhập sinh viên CSV, UC-28 quản lý tài khoản |
| Phòng và thiết bị | UC-08 quản lý phòng và sơ đồ ghế, UC-09 tài nguyên thiết bị, UC-14 danh sách phòng và lịch sử sử dụng |
| Đặt phòng | UC-10 đặt phòng tự học, UC-11 yêu cầu phòng lớp học, UC-12 xét duyệt yêu cầu phòng, UC-13 huỷ đặt phòng |
| Buổi học và chỗ ngồi | UC-15 tạo buổi học, UC-16 lịch học và điểm danh của tôi, UC-17 giữ, xác nhận và huỷ chỗ ngồi |
| Điểm danh | UC-18 mở điểm danh bằng QR, UC-19 điểm danh QR hoặc mã thủ công, UC-20 xem và điều chỉnh bảng điểm danh, UC-21 chốt danh sách vắng |
| Báo vắng | UC-22 giảng viên báo nghỉ lớp, UC-23 sinh viên xin phép vắng, UC-24 xét duyệt yêu cầu báo vắng |
| Sự cố và thông báo | UC-25 báo cáo sự cố phòng, UC-26 phân công và xử lý sự cố, UC-27 xem và đánh dấu thông báo |
