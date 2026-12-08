# Báo cáo coverage Backend

| Trường | Nội dung |
|---|---|
| Ngày xác minh | 08/12/2026 |
| Công cụ | JaCoCo 0.8.16, Maven Wrapper |
| Lệnh | `cd backend; .\mvnw.cmd -B verify` |
| Kết quả JUnit | 188 passed, 0 failed, 0 skipped — 40 lớp kiểm thử |
| Line coverage | 1.409 / 1.518 dòng = **92,82%** |
| Instruction coverage | 10.100 / 11.056 lệnh = **91,35%** |
| Branch coverage | 649 / 819 nhánh = **79,24%** |
| Method coverage | 404 / 464 phương thức = **87,07%** |
| Class coverage | 105 / 105 lớp = **100%** |
| Ngưỡng CI | 60% — đạt, hơn 32,82 điểm phần trăm |
| Báo cáo HTML | `backend/target/site/jacoco/index.html` |
| Báo cáo XML | `backend/target/site/jacoco/jacoco.xml` |

## Phân bổ theo gói

| Gói mã nguồn | Dòng đã phủ | Tổng số dòng | Tỷ lệ |
|---|---|---|---|
| `com.smartcampus.service` | 710 | 755 | 94,04% |
| `com.smartcampus.controller` | 343 | 370 | 92,70% |
| `com.smartcampus.auth` | 246 | 267 | 92,13% |
| `com.smartcampus.entity` | 63 | 77 | 81,82% |
| `com.smartcampus.dto` | 15 | 15 | 100% |
| `com.smartcampus.exception` | 31 | 31 | 100% |
| `com.smartcampus` | 1 | 3 | 33,33% |
| **Tổng cộng** | **1.409** | **1.518** | **92,82%** |

## Phạm vi và cách đọc

Đây là coverage dòng lệnh của Backend được tổng hợp bởi JaCoCo trong lần xác minh workspace ngày 08/12/2026, tương ứng với commit `edfabba` trên nhánh `develop`. Tỷ lệ không đo chất lượng assertion, không đại diện cho coverage Frontend hoặc PostgreSQL, và không xác nhận workflow GitHub Actions đã pass. Test context dùng H2; API integration và browser flows được ghi riêng trong [test-plan.md](test-plan.md) và [test-cases.md](test-cases.md).

Mức thấp nhất nằm ở tầng thực thể (81,82%) do các thuộc tính dẫn xuất và phương thức bảo vệ tính bất biến còn ít được gọi trực tiếp; gói gốc `com.smartcampus` chỉ có ba dòng được đo và chỉ một dòng được phủ, nên tỷ lệ 33,33% ở đây không phản ánh chất lượng kiểm thử của toàn hệ thống.

Mỗi lần chạy `mvn verify`, Maven tạo lại báo cáo trong `backend/target/site/jacoco/`. Hãy cập nhật số liệu và ngày tại đây từ báo cáo mới nhất thay vì suy ra từ số lượng test.
