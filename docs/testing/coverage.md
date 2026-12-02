# Báo cáo coverage Backend

| Trường | Nội dung |
|---|---|
| Ngày xác minh | 02/12/2026 |
| Công cụ | JaCoCo 0.8.16, Maven Wrapper |
| Lệnh | `cd backend; .\mvnw.cmd -B verify` |
| Kết quả JUnit | 100 passed, 0 failed, 0 skipped |
| Line coverage | 973 / 1.525 dòng = **63,80%** |
| Ngưỡng CI | 60% — đạt, hơn 3,80 điểm phần trăm |
| Báo cáo HTML | `backend/target/site/jacoco/index.html` |
| Báo cáo XML | `backend/target/site/jacoco/jacoco.xml` |

## Phạm vi và cách đọc

Đây là coverage dòng lệnh của Backend được tổng hợp bởi JaCoCo trong lần xác minh workspace ngày 02/12/2026. Tỷ lệ không đo chất lượng assertion, không đại diện cho coverage Frontend hoặc PostgreSQL, và không xác nhận workflow GitHub Actions đã pass. Test context dùng H2; API integration và browser flows được ghi riêng trong [test-plan.md](test-plan.md) và [test-cases.md](test-cases.md).

Mỗi lần chạy `mvn verify`, Maven tạo lại báo cáo trong `backend/target/site/jacoco/`. Hãy cập nhật số liệu và ngày tại đây từ báo cáo mới nhất thay vì suy ra từ số lượng test.
