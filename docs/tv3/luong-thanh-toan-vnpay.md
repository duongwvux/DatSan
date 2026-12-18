# Luồng thanh toán VNPAY và hoàn tiền

Sơ đồ theo mã nguồn ngày 14/12/2026, dùng cho báo cáo và khi trả lời câu hỏi về phần TV3. Hợp đồng API chi tiết ở [`openapi-tv3.yaml`](../openapi-tv3.yaml).

## Thanh toán một đơn

```mermaid
sequenceDiagram
    participant U as Thành viên
    participant F as Frontend
    participant B as Backend
    participant D as PostgreSQL
    participant V as VNPAY sandbox
    U->>F: Xác nhận và giữ chỗ
    F->>B: POST /bookings (TV2)
    B->>D: Đơn HOLD, giữ chỗ 5 phút
    U->>F: Thanh toán qua VNPAY
    F->>B: POST /bookings/{id}/payment-requests
    B->>D: Khóa đơn, kiểm tra HOLD còn hạn
    B->>B: Ký link bằng HMAC-SHA512 (hash secret chỉ ở server)
    B->>D: Lưu PaymentRequest PENDING
    B-->>F: 201, paymentUrl
    F->>V: Chuyển trình duyệt sang paymentUrl
    U->>V: Chọn ngân hàng, nhập thẻ, OTP
    par IPN (server gọi server, cần URL công khai)
        V->>B: GET /payments/vnpay/ipn?vnp_...
        B->>B: Kiểm chữ ký, khóa PaymentRequest theo vnp_TxnRef, so số tiền
        B->>D: Giao dịch SUCCEEDED, tiền thực nhận, đơn PAID, thông báo
        B-->>V: RspCode 00
    and Return URL (trình duyệt quay về)
        V->>B: GET /payments/vnpay/return?vnp_...
        B->>B: Xử lý giống IPN, đã ghi rồi thì bỏ qua (02)
        B-->>F: 302 về /me/bookings/{id}/payment
    end
    F->>B: GET /bookings/{id}/payment-requests/current
    B-->>F: status PAID
    F-->>U: Thanh toán thành công, chờ chủ sân xác nhận
    Note over B: Sau commit: email cho thành viên,<br/>đẩy thông báo tới chuông của thành viên và chủ sân qua STOMP
```

Kết quả ghi nhận theo trạng thái đơn lúc backend nhận được kết quả:

| Tình huống | Lần thanh toán (giao diện) | Đơn | Giao dịch |
|---|---|---|---|
| Trả thành công, đơn còn HOLD hoặc PAYMENT_GRACE | `PAID` | `PAID` | `SUCCEEDED` |
| Khách hủy, thẻ lỗi, hết thời gian ở VNPAY | `FAILED`, thanh toán lại bằng link mới | giữ nguyên | không tạo |
| Trả thành công nhưng đơn đã hết hạn hoặc đã hủy | `REFUND_PENDING` | giữ nguyên | `REQUIRES_REVIEW`, `LATE_PAYMENT` |
| Trả thành công lần thứ hai cho cùng đơn | `REFUND_PENDING` | giữ nguyên | `REQUIRES_REVIEW`, `DUPLICATE_PAYMENT` |
| Admin đã hoàn khoản cần hoàn | `REFUNDED` | giữ nguyên | ghi `refunded_at` |

## Hoàn tiền khi đơn đã thanh toán bị hủy

```mermaid
stateDiagram-v2
    [*] --> PENDING: Đơn PAID/CONFIRMED bị hủy hoặc từ chối<br/>(hạn 24h nếu thành viên hủy, 12h các trường hợp khác)
    PENDING --> OWNER_CONFIRMED: Chủ sân xác nhận đã chuyển<br/>POST /owner/refunds/{id}/completions
    OWNER_CONFIRMED --> COMPLETED: Thành viên xác nhận đã nhận<br/>POST /refunds/{id}/member-confirmations<br/>đơn CANCELLED → REFUNDED
    COMPLETED --> [*]
    note right of PENDING
        A4 mỗi 5 phút: quá dueAt mà chưa COMPLETED
        thì ghi escalatedAt và báo quản trị viên.
        Admin ghi kết quả xử lý trong 48h,
        không đổi trạng thái khoản hoàn.
    end note
```

## Tác vụ nền

| Mã | Chu kỳ | Việc | Lớp |
|---|---|---|---|
| A4 | 5 phút | Khoản hoàn quá hạn: ghi `escalatedAt`, báo quản trị viên | `RefundEscalationJob` |
| A5 | 15 phút | Đơn `CONFIRMED` đã qua giờ chơi mà chưa chốt: nhắc chủ sân một lần | `BookingReminderJob` |
| A6 | 5 phút | Đơn `CONFIRMED` sắp tới giờ chơi: email nhắc trước 2 giờ, một lần | `BookingReminderJob` |
