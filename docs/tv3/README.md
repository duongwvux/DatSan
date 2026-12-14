# Nhật ký thay đổi của TV3

TV3 phụ trách thanh toán và thông báo: thanh toán qua VNPAY, IPN/Return URL và đối soát (F30–F32), hoàn tiền (F33–F35), thông báo trong ứng dụng và email (F40–F42), cùng các tác vụ nền A4–A6. Mỗi lần thay đổi có một báo cáo ở đây: đã làm gì, vì sao, ảnh hưởng tới phần của ai, và còn gì dở dang.

| Ngày | Báo cáo | Nhánh |
| --- | --- | --- |
| 05/12/2026 | [Backend thanh toán, hoàn tiền và thông báo](2026-12-05-backend-thanh-toan-hoan-tien-thong-bao.md) | `tv3-feature/payment` |
| 06/12/2026 | [Chuyển thanh toán từ SePay/VietQR sang VNPAY sandbox](2026-12-06-chuyen-thanh-toan-sang-vnpay.md) | `tv3-feature/payment` |
| 09/12/2026 | [Kết nối VNPAY sandbox thật, xử lý khoản thanh toán cần hoàn](2026-12-09-ket-noi-vnpay-sandbox-that.md) | `tv3-feature/vnpay-sandbox`, `tv3-feature/payment-review` |
| 14/12/2026 | [Thông báo realtime, báo chủ sân khi có đánh giá, OpenAPI và kịch bản demo](2026-12-14-thong-bao-realtime-openapi.md) | `tv3-feature/notifications-openapi` |

## Tài liệu tham khảo

- [Hợp đồng API của TV3 (OpenAPI)](../openapi-tv3.yaml)
- [Luồng thanh toán VNPAY và hoàn tiền](luong-thanh-toan-vnpay.md)
- [Kịch bản demo thanh toán và phương án dự phòng](kich-ban-demo-thanh-toan.md)
