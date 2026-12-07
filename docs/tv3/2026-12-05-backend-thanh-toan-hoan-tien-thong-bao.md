# Backend thanh toán, hoàn tiền và thông báo

> **Đã thay đổi (06/12/2026):** phần thanh toán SePay/VietQR, các biến `SEPAY_*`, `PAYOUT_*` trong báo cáo này đã được thay bằng VNPAY sandbox. Bảng thanh toán được đổi lại bằng migration `V5_2` (V5 giữ nguyên). Xem [Chuyển thanh toán sang VNPAY](2026-12-06-chuyen-thanh-toan-sang-vnpay.md). Phần hoàn tiền, thông báo, email và tác vụ nền vẫn đúng.

**Ngày:** 05/12/2026 · **Người làm:** TV3 · **Nhánh:** `tv3-feature/payment` (tách từ `feature/tv2-booking-hold`) · **Chức năng:** F30–F35, F40–F42, tác vụ nền A4–A6

## Tóm tắt

Backend đã có đủ phần của TV3 theo [use-case-api.md](../use-case-api.md):

- Thành viên lấy mã VietQR cho đơn đang giữ chỗ. SePay gọi webhook khi tiền về, backend đối soát và chuyển đơn sang `PAID`.
- Luồng hoàn tiền đủ các bước: chủ sân báo đã hoàn, thành viên xác nhận đã nhận, quá hạn thì chuyển quản trị viên, quản trị viên ghi kết quả xử lý.
- Thông báo trong ứng dụng có API danh sách và đánh dấu đã đọc. Email gửi qua SMTP; chưa cấu hình SMTP thì chỉ ghi ra log.
- Ba tác vụ nền: A4 chuyển khoản hoàn tiền quá hạn lên quản trị viên, A5 nhắc chủ sân chốt kết quả, A6 nhắc thành viên trước giờ chơi.

Có 24 test mới; cả 63 test của backend đều qua. Phần frontend đã có sẵn kiểu dữ liệu và mock khớp với các API này.

Để chạy được trọn luồng, TV2, TV4 và TV5 cần làm thêm một số việc. Các việc đó nằm ở mục [Việc các thành viên khác cần làm](#việc-các-thành-viên-khác-cần-làm).

## API mới

Đường dẫn đều bắt đầu bằng `/api/v1`. Mã lỗi theo hợp đồng chung (`ApiException`, `VALIDATION_FAILED`, `INVALID_QUERY_PARAMETER`).

| Phương thức, đường dẫn | Ai gọi | Ghi chú |
| --- | --- | --- |
| `POST /bookings/{id}/payment-requests` | Thành viên sở hữu đơn | Tạo mã VietQR khi đơn đang `HOLD` và còn trong 5 phút giữ chỗ: lần đầu trả 201, các lần sau trả 200 với cùng mã. Đơn đã quá 5 phút hoặc đang `PAYMENT_GRACE` → 409 `PAYMENT_GRACE_NO_NEW_REQUEST`. Trạng thái khác → 409 `BOOKING_INVALID_STATE`. Đơn của người khác, đơn đặt hộ Guest → 404. Chưa cấu hình tài khoản nhận → 503 |
| `GET /bookings/{id}/payment-requests/current` | Thành viên sở hữu đơn | `status` là `PENDING`, `PAID` hoặc `EXPIRED` |
| `POST /payments/sepay/webhook` | SePay | Không dùng JWT; header `Authorization: Apikey <key>`. Sai key → 401 `{"success":false}`. Mọi trường hợp còn lại → 200 `{"success":true,"outcome":...}` để SePay không gửi lại |
| `GET /notifications?page&size&sort=createdAt,desc` | Người đã đăng nhập | Kèm `unreadCount`. `size` từ 1 đến 100; chỉ sắp xếp được theo `createdAt` |
| `PATCH /notifications/{id}` | Người nhận | Body `{"read": true}`. Thông báo của người khác → 404 |
| `POST /refunds/{id}/member-confirmations` | Thành viên của đơn | Chủ sân chưa báo đã hoàn → 409 `REFUND_NOT_OWNER_CONFIRMED`. Thành công thì đơn chuyển `CANCELLED → REFUNDED` |
| `GET /owner/refunds?status&page&size` | Chủ sân | Chỉ khoản hoàn của sân mình |
| `POST /owner/refunds/{id}/completions` | Chủ sân | Bắt buộc header `Idempotency-Key` (UUID). Gửi lại cùng key và cùng nội dung → nhận lại kết quả cũ. Cùng key, nội dung khác → 409 `IDEMPOTENCY_KEY_REUSED`. Số tiền khác số đã thu → 409 `REFUND_AMOUNT_MISMATCH` |
| `GET /admin/refunds?escalated&page&size` | Quản trị viên | Kèm `resolutionDueAt` = lúc chuyển lên + 48 giờ |
| `POST /admin/refunds/{id}/resolutions` | Quản trị viên | Chỉ khoản đã chuyển lên quản trị viên. Chỉ ghi nhận kết quả, không đổi trạng thái khoản hoàn hay đơn (AT-UCS-40) |

## Quy tắc đối soát webhook

Webhook tìm đơn theo mã đơn trong nội dung chuyển khoản. Nội dung có token trùng đúng một mã đơn thì nhận đơn đó. Nếu không có, webhook bỏ dấu cách và ký tự đặc biệt rồi dò mã thanh toán trong 7 ngày gần nhất, vì nhiều ngân hàng làm dính mã vào chữ khác. Chỉ nhận khi dò ra đúng một đơn.

Sau khi tìm được đơn, xét theo thứ tự dưới đây. Mọi giao dịch đều được lưu, kể cả giao dịch bị đánh dấu cần xem lại.

| Tình huống | Kết quả |
| --- | --- |
| Không khớp đơn thành viên nào, hoặc tiền vào sai tài khoản nhận | `REQUIRES_REVIEW` / `UNMATCHED_BOOKING` |
| Đơn đã được thanh toán bởi giao dịch khác | `DUPLICATE_PAYMENT` |
| Tiền về sau hạn đối soát (5 phút giữ chỗ + 90 giây), tính theo giờ backend nhận webhook | `LATE_PAYMENT` |
| Thiếu hoặc thừa tiền (Q04: phải đúng 100%, không cộng dồn) | `UNDERPAID` / `OVERPAID` |
| Đúng tiền, đúng hạn | Đơn `PAID`, `approvalDeadline = min(paidAt + 24h, startAt − 2h)`, ghi `owner_receipts`, báo thành viên và chủ sân |
| SePay gửi lại cùng `id` | `DUPLICATE_WEBHOOK`, không ghi gì thêm |
| `transferType = out` | `IGNORED` |

Giao dịch `REQUIRES_REVIEW` chưa có màn hình xử lý; hiện chỉ xem được trong bảng `payment_transactions`.

## Thay đổi cơ sở dữ liệu

- `V5__create_payment_refund_notification.sql`: các bảng `payment_requests`, `payment_transactions`, `owner_receipts`, `refunds`, `notifications`, `booking_reminders`. Dùng `VARCHAR` thay `TEXT` để chạy được trên H2 khi test.
- `db/vendor/postgresql/V5_1__protect_payments.sql`: chỉ chạy trên PostgreSQL. Gồm partial unique index chặn hai giao dịch `SUCCEEDED` cho cùng một đơn, và index cho thông báo chưa đọc.

Nếu nhánh của ai đã dùng `V5`, cần thống nhất đánh số lại trước khi gộp.

## Sửa vào phần của người khác

| File | Chủ | Sửa gì |
| --- | --- | --- |
| `booking/entity/Booking.java` | TV2 | Thêm hằng số thời hạn và các hàm `holdExpiresAt()`, `graceExpiresAt()`, `markPaid()`, `markRefunded()` |
| `booking/repository/BookingRepository.java` | TV2 | Thêm `lockById` (khóa ghi) và `findIdsByUpperBookingCodes` |
| `booking/service/BookingPaymentService.java`, `BookingSnapshot`, `BookingSnapshotRepository`, `BookingStatusEvent`, `event/BookingStatusChanged` | TV2 (file mới) | Hợp đồng giữa đơn đặt sân và thanh toán. TV3 chỉ đổi trạng thái đơn qua service này; mỗi lần đổi đều ghi `booking_status_events` và phát `BookingStatusChanged` |
| `common/web/PageResponse`, `PageParams`, `common/config/AsyncSchedulingConfig` | TV5 (file mới) | Phân trang dùng chung; bật `@EnableAsync` và `@EnableScheduling` |
| `auth/config/SecurityConfig.java` | TV5 | Mở `POST /api/v1/payments/sepay/webhook` cho mọi người, và bỏ qua header Bearer ở đường dẫn này |
| `user/repository/UserRepository`, `user/service/UserAccountService` | TV5 | Thêm hàm lấy id các tài khoản đang hoạt động theo vai trò, để gửi thông báo cho mọi quản trị viên |
| `pom.xml` | chung | Thêm `spring-boot-starter-mail` |
| `docker-compose.yml` | chung | Truyền các biến email, SePay, tài khoản nhận tiền vào container backend |
| `.gitignore` (mới, ở thư mục gốc), `.env.example` (mới) | chung | Bỏ qua `.env` ở thư mục gốc để không commit mật khẩu SMTP, API key; `.env.example` là mẫu |

`NotificationAuthMailer` thay cho `LoggingAuthMailer`: email xác thực và đặt lại mật khẩu của TV5 giờ đi qua `MailService`. Chưa cấu hình SMTP thì vẫn in ra log với tiền tố `[DEV MAIL]` như cũ.

## Việc các thành viên khác cần làm

### TV2 (đặt sân, realtime)

1. **Phát `BookingStatusChanged` ở mọi lần đổi trạng thái đơn**, trong cùng transaction. TV3 nghe sau khi commit để gửi thông báo và email. Đơn `CONFIRMED`, `EXPIRED`, `CANCELLED` sẽ không có thông báo nếu thiếu sự kiện này. Có thể dùng lại hàm ghi sự kiện trong `BookingPaymentService`.
2. **Gọi `RefundService.open(bookingId, reason)` khi đơn đã trả tiền bị hủy**, trong cùng transaction với lần chuyển sang `CANCELLED`. Gọi lại nhiều lần vẫn chỉ tạo một khoản hoàn.

   | Chuyển trạng thái | `reason` |
   | --- | --- |
   | T12: chủ sân từ chối đơn `PAID` | `OWNER_REJECTED` (hạn 12 giờ) |
   | T13, T15: thành viên hủy đơn `PAID` hoặc `CONFIRMED` | `MEMBER_CANCELLED` (hạn 24 giờ) |
   | T14 (A2): chủ sân không duyệt kịp hạn | `APPROVAL_TIMEOUT` (hạn 12 giờ) |
   | T16: chủ sân hủy đơn `CONFIRMED` | `OWNER_CANCELLED` (hạn 12 giờ) |

3. **Đơn đặt hộ Guest:** khi chủ sân nhập số tiền đã thu, gọi `OwnerReceiptService.setGuestReceivedAmount`. Khi chủ sân hủy và hoàn tiền (T23), gọi `RefundService.recordGuestRefund`. Số tiền hoàn phải đúng bằng số đã thu; khoản hoàn được tạo ở trạng thái `COMPLETED` (Q14).
4. **`BookingResponse.refund`:** lấy từ `RefundService.findByBooking(bookingId)`.
5. **Mã đơn:** cần là chữ hoa và số, dài từ 6 ký tự trở lên, không có dấu gạch. Mã như vậy vẫn đọc được khi ngân hàng làm mất dấu cách hoặc ký tự đặc biệt. Mã đơn đồng thời là nội dung chuyển khoản.
6. **Realtime:** nghe `BookingStatusChanged` để đẩy tới `/user/queue/bookings`; `payment-panel.tsx` cần sự kiện này khi đơn sang `PAID`. Nghe `NotificationCreated` để đẩy `{eventId, notification}` tới `/user/queue/notifications` của `recipientAccountId`. Cả hai đều nghe bằng `@TransactionalEventListener(AFTER_COMMIT)`.
7. **A5:** chỉ báo `resultOverdue = CONFIRMED && now > endAt + 24h` trong response, không cần job riêng. Việc nhắc chủ sân đã có trong `BookingReminderJob`.

### TV4 (chủ sân, thống kê)

- **Tài khoản nhận tiền:** khi có bảng tài khoản của chủ sân, tạo một bean `@Primary` cài `PayoutAccountResolver`. Hiện bản demo dùng một tài khoản cấu hình sẵn cho mọi địa điểm (Q16). Mã thanh toán đã chụp lại thông tin ngân hàng tại lúc tạo, nên đổi tài khoản không ảnh hưởng mã đã phát.
- **Thống kê doanh thu:** lấy từ `owner_receipts`. Bảng này gồm tiền nhận qua SePay (`GATEWAY_TRANSFER`) và tiền chủ sân tự ghi cho đơn Guest (`OWNER_RECORDED`).
- Màn hình hoàn tiền của chủ sân ở frontend đã khớp với `GET /owner/refunds` và `POST /owner/refunds/{id}/completions`.

### TV5 (xác thực, common)

- Xem lại thay đổi trong `SecurityConfig` (mục trên).
- `refunds.proof_file_id` chưa có khóa ngoại vì chưa có bảng `files`. Khi có module tải file thì thêm khóa ngoại.
- `accountCode` trong danh sách hoàn tiền đang để `null` vì chưa có cột tương ứng.

## Cấu hình

| Biến môi trường | Mặc định | Ý nghĩa |
| --- | --- | --- |
| `SEPAY_WEBHOOK_API_KEY` | trống | API key nhập ở mục Webhooks của SePay (chứng thực "API Key"). Để trống thì webhook từ chối mọi request |
| `PAYOUT_BANK_BIN` | `970422` | Mã BIN ngân hàng của tài khoản nhận (970422 là MB Bank) |
| `PAYOUT_BANK_NAME` | `MB Bank` | Tên ngân hàng hiển thị cho người chuyển |
| `PAYOUT_ACCOUNT_NUMBER` | trống | Số tài khoản đã liên kết SePay. Để trống thì không tạo được mã thanh toán (503) |
| `PAYOUT_ACCOUNT_HOLDER` | trống | Tên chủ tài khoản, viết hoa không dấu |
| `MAIL_HOST` | trống | Máy chủ SMTP, ví dụ `smtp.gmail.com`. Để trống thì không gửi, email chỉ được ghi ra log với tiền tố `[DEV MAIL]` |
| `MAIL_PORT` | `587` | Cổng SMTP (STARTTLS bắt buộc) |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | trống | Tài khoản SMTP. Với Gmail là địa chỉ Gmail và App Password |
| `MAIL_FROM` | trống | Người gửi, ví dụ `DatSan <ten@gmail.com>`. Để trống thì dùng `MAIL_USERNAME` |
| `JOBS_ENABLED` | `true` | Bật hoặc tắt A4 (5 phút một lần), A5 (15 phút), A6 (5 phút). Khi test thì tắt |

Chạy bằng `docker compose` thì điền các biến này vào file `.env` ở thư mục gốc (chép từ `.env.example`); file này đã được git bỏ qua. Chạy backend trên máy thì đặt biến môi trường như bình thường hoặc khai báo trong cấu hình chạy của IDE.

## Gửi email thật bằng Gmail

Cấu hình SMTP đã có sẵn trong `application.yaml` (cổng 587, bắt buộc STARTTLS, hết thời gian chờ sau 10 giây). Chỉ cần đặt biến môi trường:

1. Bật Xác minh 2 bước cho tài khoản Gmail dùng để gửi.
2. Tạo App Password ở <https://myaccount.google.com/apppasswords>. Google trả về 16 ký tự; đây không phải mật khẩu đăng nhập Gmail.
3. Đặt biến môi trường (hoặc điền vào `.env`):

   ```bash
   MAIL_HOST=smtp.gmail.com
   MAIL_USERNAME=ten@gmail.com
   MAIL_PASSWORD=abcdefghijklmnop   # App Password, bỏ dấu cách
   ```

4. Khởi động lại backend, đăng ký một tài khoản bằng email thật rồi kiểm tra hộp thư, kể cả mục Spam.

Gửi lỗi (sai App Password, mất mạng) chỉ ghi log `Failed to send email` và không làm hỏng request. Gmail cá nhân gửi được khoảng 500 email mỗi ngày, đủ cho demo. Gmail luôn đặt người gửi là tài khoản đăng nhập, nên `MAIL_FROM` chỉ nên đổi tên hiển thị hoặc dùng alias đã xác minh.

Có hai chỗ cố ý:

- Health check (`/actuator/health`) không kiểm tra SMTP (`management.health.mail.enabled: false`). Nhờ vậy Gmail chậm hay lỗi không làm backend bị coi là hỏng.
- Spring Boot vẫn tạo bộ gửi mail khi `MAIL_HOST` là chuỗi rỗng, ví dụ `docker compose` truyền biến trống vào. Vì vậy `MailService` tự kiểm tra host: trống thì chỉ ghi log `[DEV MAIL]`.

## Cách thử webhook ở máy

Chưa có API tạo đơn, nên phải tạo đơn `HOLD` kèm hóa đơn bằng SQL. Có thể làm theo `PaymentFixture.memberBooking` trong test. Sau đó:

1. Chạy backend với `SEPAY_WEBHOOK_API_KEY=dev-key` và `PAYOUT_ACCOUNT_NUMBER=0123456789`.
2. Đăng nhập bằng tài khoản của đơn, gọi `POST /api/v1/bookings/{id}/payment-requests` để lấy mã thanh toán.
3. Giả lập SePay báo tiền về:

```bash
curl -X POST http://localhost:8080/api/v1/payments/sepay/webhook \
  -H 'Authorization: Apikey dev-key' \
  -H 'Content-Type: application/json' \
  -d '{"id": 1001, "gateway": "MBBank", "transactionDate": "2026-12-05 14:02:37",
       "accountNumber": "0123456789", "code": null, "content": "<MÃ ĐƠN> thanh toan",
       "transferType": "in", "transferAmount": <TỔNG HÓA ĐƠN>, "accumulated": 0,
       "subAccount": null, "referenceCode": "FT0001", "description": ""}'
```

Kết quả `"outcome":"PAID"` nghĩa là đơn đã chuyển sang `PAID`. Gửi lại đúng request đó sẽ nhận `DUPLICATE_WEBHOOK`.

Muốn SePay thật gọi về máy thì mở đường hầm (ngrok hoặc cloudflared) tới cổng 8080. Sau đó khai báo URL `https://<tên miền>/api/v1/payments/sepay/webhook` ở SePay, chọn chứng thực API Key, rồi chuyển một khoản nhỏ vào tài khoản đã liên kết.

## Test

`cd backend && ./mvnw clean test` cho kết quả 63/63. Nếu `pom.xml` ở máy đặt `java.version` cao hơn JDK đang dùng, thêm `-Djava.version=21`.

| Test | Kiểm tra |
| --- | --- |
| `PaymentRequestApiTest` | Chỉ tạo một mã thanh toán cho mỗi đơn. Không tạo mã mới sau 5 phút giữ chỗ. Đơn đã trả hoặc đã hủy bị từ chối. Đơn của người khác và đơn Guest trả 404 |
| `SepayWebhookIntegrationTest` | Sai API key. Đúng tiền → `PAID`, ghi sự kiện trạng thái, `owner_receipts`, thông báo và email. Webhook lặp, thanh toán lặp, thiếu tiền, thừa tiền, không khớp đơn. Nội dung bị dính chữ. Tiền về trong 90 giây ân hạn so với trễ hạn. Sai tài khoản nhận. Thông báo hết hạn sau khi commit |
| `RefundFlowIntegrationTest` | Trọn luồng hoàn tiền với đủ mã lỗi và idempotency. Quá hạn chuyển quản trị viên, quản trị viên ghi kết quả. Hoàn tiền đơn Guest phải đúng số đã thu |
| `NotificationApiTest` | Phân trang, `unreadCount`, đánh dấu đã đọc, không đụng được thông báo của người khác, tham số sai |
| `BookingReminderServiceTest` | A5 và A6 chỉ nhắc một lần và chỉ nhắc đơn nằm trong khung thời gian |
| `MailServiceTest` | Host trống thì chỉ ghi log. Người gửi mặc định là tài khoản Gmail; `MAIL_FROM` được ưu tiên nếu có. Lỗi SMTP không làm hỏng nơi gọi |

## Còn dở dang

- Chưa thử với PostgreSQL thật, SePay thật và Gmail thật; test chạy trên H2 và dùng bộ gửi mail giả.
- Chưa có màn hình cho giao dịch `REQUIRES_REVIEW` (thiếu tiền, trễ hạn, không khớp đơn). Cần thống nhất với nhóm xem ai xử lý và xử lý ra sao.
- Chưa tải được ảnh chứng từ hoàn tiền: `proofFileId` chỉ lưu id, chờ module file.
- Mới có thông báo cho đơn đặt sân và hoàn tiền. Các loại `OWNER_APPLICATION_DECIDED` và `CONTENT_DECIDED` đã khai báo; module của TV5 và TV4 gọi `NotificationService.notify` khi cần.
