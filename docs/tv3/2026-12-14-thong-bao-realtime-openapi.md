# Thông báo realtime, báo chủ sân khi có đánh giá, OpenAPI và kịch bản demo

**Ngày:** 14/12/2026 · **Người làm:** TV3 · **Nhánh:** `tv3-feature/notifications-openapi` · **Chức năng:** F41, F42; tài liệu API của TV3

## Tóm tắt

Rà lại phần TV3 theo `dac-ta-chuc-nang.md`, `use-case-api.md` và kế hoạch, sau khi `main` đã có PR #18 đến #22. Thanh toán, hoàn tiền, email và tác vụ A4–A6 đã đủ. Còn thiếu hai chỗ trong thông báo và phần tài liệu, nay đã làm:

1. **Chuông thông báo chưa realtime (F41).** `NotificationService` có phát sự kiện `NotificationCreated` nhưng không lớp nào nhận để đẩy qua WebSocket. Frontend đã subscribe `/user/queue/notifications` nên chuông chỉ cập nhật khi tự tải lại mỗi 60 giây.
2. **Chủ sân không được báo khi có đánh giá mới (F42).** Đơn mới và đơn bị hủy đã có thông báo, đánh giá thì chưa.
3. **Chưa có OpenAPI cho API của TV3** (kế hoạch mục phân công), chưa có sơ đồ luồng thanh toán (việc tuần 2) và kịch bản demo (việc tuần 8).

## Thay đổi

| Phần | File | Nội dung |
| --- | --- | --- |
| Realtime | `realtime/NotificationPublisher.java` (mới) | Nghe `NotificationCreated` sau khi commit, gửi `{eventId, notification}` tới `/user/queue/notifications` của người nhận. Transaction rollback thì không gửi. Lỗi gửi chỉ ghi log vì thông báo đã lưu và chuông vẫn tự tải lại. |
| F42 | `NotificationType` (backend) và `entities/notification/model/types.ts` (frontend) | Thêm loại `REVIEW_CREATED`. Cột `notification_type` là `VARCHAR(40)` không có CHECK nên không cần migration. |
| F42 | `review/service/ReviewService.java` (của TV1) | Sau khi lưu đánh giá, gọi `NotificationService.notify` cho chủ sân: "Có đánh giá mới", nội dung gồm mã đơn, sân, số sao; bấm vào mở trang sân. Thêm 1 field và 1 hàm riêng, không đổi logic đánh giá. Cùng cách các module khác (ưu đãi, báo cáo) đang gửi thông báo. |
| Tài liệu | `docs/openapi-tv3.yaml` (mới) | 13 endpoint: thanh toán (2), VNPAY gọi về (2), hoàn tiền (5), khoản cần hoàn (2), thông báo (2); kèm `x-realtime` cho `/user/queue/notifications`. Cùng khuôn với `openapi-tv2.yaml`. |
| Tài liệu | `docs/tv3/luong-thanh-toan-vnpay.md` (mới) | Sơ đồ tuần tự thanh toán (IPN và Return URL), bảng kết quả theo tình huống, sơ đồ trạng thái hoàn tiền, bảng tác vụ A4–A6. |
| Tài liệu | `docs/tv3/kich-ban-demo-thanh-toan.md` (mới) | Chuẩn bị, 11 cảnh demo, 3 mức dự phòng (mức 2 dùng Playwright của TV5 đóng vai VNPAY khi mất mạng), câu hỏi hay gặp. |
| Kế hoạch | `docs/ke-hoach-do-an-dat-san-java.md` | Đánh dấu xong các việc của TV3, ghi chú phần SePay đã thay bằng VNPAY. |

## Kiểm thử

- Test mới `realtime/NotificationWebSocketTest`: kết nối STOMP thật với access token, subscribe `/user/queue/notifications`. Thông báo bị rollback và thông báo của tài khoản khác không tới; thông báo đã commit tới đúng một lần, đúng nội dung.
- `ReviewApiTest` thêm kiểm tra: chủ sân nhận đúng một thông báo `REVIEW_CREATED` (lần gửi đánh giá trùng bị 409 không tạo thêm).
- OpenAPI: parse được, mọi `$ref` trỏ đúng; đối chiếu với spec springdoc sinh từ code thì khớp cả 13 endpoint và tên trường của 13 schema.
- Backend `./mvnw clean test` và frontend: xem mô tả PR.

## Ảnh hưởng tới thành viên khác

- **TV1:** `ReviewService` có thêm phụ thuộc `NotificationService`. Nhờ xem lại khi review PR.
- **TV2:** file mới nằm trong package `realtime` của TV2, cạnh `BookingStatusPublisher`, đúng như chú thích cũ của `NotificationCreated` ("module realtime nghe sau khi commit").
- **TV4:** có thể dùng `openapi-tv3.yaml` khi làm màn hình `/admin/payment-reviews`.
- **TV5:** kịch bản demo mức 2 dựa vào bộ E2E Playwright; cần giữ cho bộ đó chạy được.

## Còn dở dang

- IPN chưa khai báo với VNPAY: cần URL công khai sau khi TV5 deploy, rồi gửi yêu cầu cho bộ phận kỹ thuật của VNPAY.
- TV4: màn hình quản trị cho `/admin/payment-reviews`.
- Kiểm thử chéo module TV4 và chương báo cáo phần TV3.
