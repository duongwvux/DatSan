# Nhật ký thay đổi của TV5

TV5 phụ trách xác thực và tài khoản (F01–F05: đăng ký, đăng nhập email/Google, quên mật khẩu, hồ sơ, đăng ký làm chủ sân), module `common` của backend, và ghép kèo (F60–F63). Mỗi lần thay đổi có một báo cáo ở đây: đã làm gì, vì sao, ảnh hưởng tới phần của ai, và còn gì dở dang.

Thiết kế xác thực chung của cả hệ thống nằm ở [thiet-ke-xac-thuc-jwt-google.md](../thiet-ke-xac-thuc-jwt-google.md).

| Ngày | Báo cáo | Nhánh |
| --- | --- | --- |
| 21/11/2026 | [Tích hợp xác thực vào frontend](2026-11-21-tich-hop-xac-thuc-frontend.md) | `tv5` |
| 01/12/2026 | [Chạy auth với backend và PostgreSQL thật](2026-12-01-chay-auth-voi-backend-that.md) | `tv5` |
| 03/12/2026 | [Gộp frontend auth vào cấu trúc frontend v3](2026-12-03-gop-auth-voi-frontend-v3.md) | `tv5-feature/auth` |
| 08/12/2026 | [Đổi vai trò PLAYER → MEMBER và thêm trường đăng ký Q03](2026-12-08-vai-tro-member-va-truong-dang-ky.md) | `tv5-feature/member-register-q03` |
| 11/12/2026 | [Hoàn thiện backend TV5: hồ sơ, tải tệp, hồ sơ chủ sân, báo cáo, rate limit, Swagger, CI](2026-12-11-hoan-thien-backend-tv5.md) | `tv5-feature/backend-remaining` |
