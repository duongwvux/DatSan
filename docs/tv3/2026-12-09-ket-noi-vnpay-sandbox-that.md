# Kết nối VNPAY sandbox thật

**Ngày:** 09/12/2026 · **Người làm:** TV3 · **Nhánh:** `tv3-feature/vnpay-sandbox` (PR #15), `tv3-feature/payment-review` · **Chức năng:** F30, F31

## Tóm tắt

Nhóm đã có TMN code và Hash secret của VNPAY sandbox. Hai giá trị này chỉ nằm trong `.env` trên máy TV3, không có trong repo. Đã thử với cổng thật: link do backend ký được VNPAY chấp nhận, và kết quả VNPAY gửi về qua được bước kiểm chữ ký của backend.

## Thay đổi

- URL thanh toán sandbox mặc định đổi từ `https://sandbox.vnpayment.vn/paymentv2/vpcpay.html` sang `https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html`, theo email cấp tài khoản của VNPAY. Sửa ở `PaymentProperties`, `application.yaml`, test và báo cáo 06/12.
- Báo cáo 06/12 bổ sung: nội dung email đăng ký, cách nạp `.env` khi chạy backend bằng `./mvnw`, cách khai báo IPN URL.
- Không đổi logic thanh toán.

## Đã thử với VNPAY sandbox

Dùng đúng class `VnpayGateway` của backend, với khóa trong `.env`:

| Bước | Kết quả |
| --- | --- |
| Ký link thanh toán 10.000 đ và mở link | VNPAY hiện trang "Chọn phương thức thanh toán (Test)". Chữ ký sai thì VNPAY chuyển sang trang lỗi |
| Bấm "Quay lại", rồi "Xác nhận hủy" trên trang VNPAY | VNPAY đưa trình duyệt về Return URL với `vnp_ResponseCode=24`, `vnp_TransactionStatus=02` |
| Kiểm kết quả đó bằng `VnpayGateway.verify` | Chữ ký hợp lệ. Sửa `vnp_Amount` thì bị từ chối |

Backend `./mvnw clean test` lúc đó: 78/78 (tính cả test của các thành viên khác trên `main`).

## Chạy trọn luồng với backend thật

Chạy backend ở máy (profile `dev`, khóa lấy từ `.env`), dùng PostgreSQL 17 riêng (không đụng DB của ai) đã nạp `backend/demo/week2-courts.sql`. Frontend chạy với backend thật. Tài khoản thành viên test đăng ký, xác thực email và đăng nhập qua giao diện.

`main` chưa có API tạo đơn (`POST /api/v1/booking-quotes`) và xem đơn (`GET /api/v1/bookings/{id}`). Hai API này nằm trên nhánh `feature/tv2-booking-hold`. Vì vậy đơn giữ chỗ (`HOLD`, 120.000 đ) được tạo thẳng trong DB như test tích hợp, các bước sau đều đi qua API thật:

| Bước | Kết quả |
| --- | --- |
| `POST /bookings/{id}/payment-requests` | 201, link VNPAY 120.000 đ, hết hạn sau 5 phút |
| Lần 1: để quá giờ trên trang VNPAY | VNPAY trả về Return URL với mã `15`. Lần thanh toán `FAILED`, đơn vẫn `HOLD` |
| Lần 2 (đơn mới): NCB, thẻ test, đồng ý điều khoản, OTP `123456` | VNPAY trả về Return URL rồi về `/me/bookings/{id}/payment` |
| Kiểm tra DB | Đơn `PAID`. Hạn duyệt = min(lúc trả + 24h, giờ bắt đầu − 2h). Lần thanh toán `SUCCEEDED` (`00`). Giao dịch VNPAY `SUCCEEDED`, ngân hàng `NCB`. `owner_receipts` `GATEWAY_PAYMENT` 120.000 đ. Thông báo `BOOKING_PAID` cho thành viên, `BOOKING_PENDING_APPROVAL` cho chủ sân. Email "Đã nhận thanh toán" |

Trang thanh toán hiện "Không tìm thấy đơn" sau khi quay về, vì thiếu `GET /bookings/{id}` nói trên, không phải lỗi thanh toán.

**Chạy lại trên giao diện, sau khi PR #16 của TV2 vào `main`:** đăng nhập, chọn Sân 2 09:00–10:00 ngày 10/12 (báo giá 120.000 đ), "Xác nhận và giữ chỗ", trang thanh toán đếm ngược 5 phút, "Thanh toán 120.000 đ qua VNPAY", NCB, thẻ test, OTP. VNPAY đưa về ứng dụng, giao diện báo "Thanh toán thành công. Chủ sân sẽ xác nhận trước 07:00, 10/12/2026". Trang đơn chuyển sang "Chờ chủ sân xác nhận", có lịch sử trạng thái và thông báo mới. Lần này Flyway chạy đủ 15 migration (đến `V10`) trên PostgreSQL.

## Sửa thêm: khoản thanh toán cần hoàn

Trước đây, khoản khách đã bị trừ tiền nhưng đơn không chuyển `PAID` (về sau hạn giữ chỗ, hoặc trả lần hai cho đơn đã thanh toán) chỉ được lưu `REQUIRES_REVIEW`. Không ai được báo, và không có cách ghi nhận đã hoàn. Trang thanh toán còn báo nhầm lần thanh toán đó là `PAID`.

- **Báo ngay khi phát hiện.**
  - Thành viên nhận thông báo `REFUND_UPDATED` "Khoản thanh toán sẽ được hoàn lại", kèm lý do.
  - Mọi quản trị viên nhận thông báo `SYSTEM` "Có khoản thanh toán cần hoàn", link `/admin/payment-reviews`.
- **API cho quản trị viên.** Giao diện thuộc TV4, cùng nhóm với màn hình hoàn tiền F76.
  - `GET /api/v1/admin/payment-reviews?refunded=false&page=&size=`: danh sách khoản cần hoàn (cũ nhất trước), kèm mã đơn, sân, thành viên (tên, email, điện thoại), số tiền, lý do, mã giao dịch VNPAY và ngân hàng. Đặt `refunded=true` để xem các khoản đã hoàn.
  - `POST /api/v1/admin/payment-reviews/{transactionId}/refunds` với body `{"note": "..."}` (bắt buộc, tối đa 500 ký tự): ghi nhận đã hoàn và báo thành viên. Lỗi trả về: hoàn lần hai thì 409 `PAYMENT_ALREADY_REFUNDED`; giao dịch không phải `REQUIRES_REVIEW` hoặc không tồn tại thì 404; người không phải quản trị viên thì 403.
- **Trang thanh toán.** `GET /bookings/{id}/payment-requests/current` trả thêm hai trạng thái `REFUND_PENDING` và `REFUNDED`, kèm `resultMessage` giải thích. Kiểu `PaymentRequest` ở frontend đã thêm hai giá trị này.
- **Migration `V10__payment_review_refunds.sql`.** Thêm cột `refunded_at`, `refunded_by_admin_id`, `refund_note` vào `payment_transactions`, kèm ràng buộc ba cột cùng có hoặc cùng trống. Đã chạy thử trên PostgreSQL 17 với đủ 13 migration.
- **Mã `15`** (sandbox trả khi khách để quá giờ) được mô tả là "Đã hết thời gian chờ thanh toán.", không còn là "Giao dịch không thành công." chung chung.
- **Tài liệu.**
  - `use-case-api.md`: sửa lý do `REQUIRES_REVIEW`, trạng thái `PaymentRequest`, "mã QR" thành "link thanh toán"; thêm dòng API admin.
  - `DatSan-ERD-v1.1-Chu-thich.md`: sửa phần `payment_requests`, `payment_transactions`, `owner_receipts`, DR-09, DR-17 và sơ đồ theo `V5_2`, `V10`.

Test mới `PaymentReviewIntegrationTest` (2 test) kiểm tra cả hai trường hợp trễ hạn và trả trùng: thông báo, trạng thái trên trang thanh toán, danh sách, ghi nhận hoàn đúng một lần, kiểm tra dữ liệu gửi lên, phân quyền. Backend 80/80, frontend 93/93.

## Cấu hình cho nhóm

- **Không commit** TMN code và Hash secret, không dán vào chat nhóm hay issue. Ai cần chạy thanh toán thật thì xin TV3 qua kênh riêng, rồi điền vào `.env` (chép từ `.env.example`).
- Máy chủ demo (EC2, TV5): đặt `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` trong biến môi trường hoặc trong `.env` cạnh `docker-compose.yml`. Không cần đặt `VNPAY_PAY_URL`.
- Khóa này chỉ dùng cho sandbox. Lên môi trường thật phải khai báo merchant với VNPAY và nhận bộ khóa khác.

## Còn dở dang

- IPN chưa khai báo với VNPAY, vì cần URL công khai. Chưa có IPN vẫn demo được nhờ Return URL.
- TV4: màn hình quản trị cho `/admin/payment-reviews` (danh sách khoản cần hoàn, nút "Đã hoàn" kèm ghi chú).
- DB demo nào đã chạy `main` trước khi PR #16 vào (đã có `V8`, `V9`) sẽ báo `V6`, `V7` của TV2 chạy sau (out of order). Cách xử lý: làm lại DB (`docker compose down -v`).
