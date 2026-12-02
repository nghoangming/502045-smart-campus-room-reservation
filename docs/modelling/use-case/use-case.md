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

*Hình 5. Use case hệ thống và thông báo (UC19–UC22, UC36) cùng các use case sử dụng chúng.*
