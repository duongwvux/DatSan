# Chuyển thanh toán từ SePay/VietQR sang VNPAY sandbox

**Ngày:** 06/12/2026 · **Người làm:** TV3 · **Nhánh:** `tv3-feature/payment` · **Chức năng:** F30, F31 (gộp F32)

## Tóm tắt

Thành viên giờ thanh toán qua cổng VNPAY thay cho quét mã VietQR và webhook SePay. Bấm "Thanh toán qua VNPAY" thì được chuyển sang trang của VNPAY, trả bằng thẻ ATM, Internet Banking, thẻ quốc tế hoặc ví, rồi VNPAY đưa về lại trang thanh toán. Lý do đổi: VNPAY sandbox đăng ký miễn phí và có thẻ test, còn SePay cần tài khoản ngân hàng thật và chuyển tiền thật.

Các quy tắc nghiệp vụ không đổi: giữ chỗ 5 phút, 90 giây chờ kết quả, chỉ chuyển `PAID` khi đủ 100% và còn hạn (Q04, Q05). Thông báo, email, hoàn tiền, tác vụ A4–A6 cũng không đổi.

Đặc tả đã được sửa theo: `dac-ta-chuc-nang.md` (F30, F31, F32), `use-case-api.md` (Q04, Q05, Q16, mục 4.3, bảng API, kiểm thử) và `ke-hoach-do-an-dat-san-java.md`.

Backend 66/66 test qua. Frontend 93/93 test qua, kiểm tra kiểu và build đều được.

## Luồng thanh toán

1. Thành viên bấm "Thanh toán qua VNPAY". Frontend gọi `POST /api/v1/bookings/{id}/payment-requests`, backend tạo một lần thanh toán mới:
   - Mã giao dịch `vnp_TxnRef` = mã đơn + 8 ký tự ngẫu nhiên.
   - Link VNPAY đã ký HMAC-SHA512, hết hạn đúng lúc hết 5 phút giữ chỗ.
2. Frontend chuyển trình duyệt sang link đó.
3. Thanh toán xong hoặc bấm hủy, VNPAY báo kết quả theo hai đường:
   - **IPN** `GET /api/v1/payments/vnpay/ipn`: VNPAY gọi thẳng server, cần URL công khai.
   - **Return URL** `GET /api/v1/payments/vnpay/return`: trình duyệt quay về. Backend chuyển tiếp về `/me/bookings/{id}/payment`.
4. Cả hai đường xử lý như nhau và chỉ ghi nhận một lần: kiểm tra chữ ký → khóa lần thanh toán theo `vnp_TxnRef` → kiểm tra số tiền → ghi kết quả.

| Kết quả VNPAY báo | Xử lý | `RspCode` trả VNPAY |
| --- | --- | --- |
| Thành công, đơn còn hạn (kể cả trong 90 giây chờ) | Đơn `PAID`, ghi giao dịch, `owner_receipts`, báo thành viên và chủ sân, gửi email | `00` |
| Khách hủy, thẻ lỗi, sai OTP… | Lần thanh toán đó `FAILED`, đơn vẫn `HOLD`; trang thanh toán hiện lý do và cho thanh toán lại bằng link mới | `00` |
| Thành công nhưng đơn đã hết hạn | Lưu giao dịch `REQUIRES_REVIEW` / `LATE_PAYMENT` để hoàn tiền; đơn không đổi | `00` |
| Thành công lần thứ hai (thanh toán ở hai tab) | Lưu `REQUIRES_REVIEW` / `DUPLICATE_PAYMENT` để hoàn tiền | `00` |
| Kết quả đã ghi nhận rồi (VNPAY gọi lại, IPN và Return URL cùng về) | Không làm gì thêm | `02` |
| Sai số tiền | Từ chối | `04` |
| Không có mã giao dịch | Từ chối | `01` |
| Sai chữ ký, sai TMN code, chưa cấu hình VNPAY | Từ chối | `97` |
| Lỗi hệ thống | Rollback, VNPAY sẽ gọi lại | `99` |

Return URL cũng ghi nhận kết quả, không chỉ để hiển thị. Lý do: khi chạy ở máy, VNPAY không gọi IPN tới `localhost` được, nhưng trình duyệt thì vẫn quay về Return URL. Dữ liệu Return URL cũng do VNPAY ký nên không giả mạo được.

## API thay đổi

| Phương thức, đường dẫn | Thay đổi |
| --- | --- |
| `POST /bookings/{id}/payment-requests` | Luôn trả 201 với một lần thanh toán mới, không trả lại yêu cầu cũ. Response bỏ `transferContent`, `bankName`, `accountNumber`, `accountHolder`, `qrImageUrl`; thêm `provider` (`VNPAY`), `paymentUrl`, `resultMessage`. `status`: `PENDING`, `PAID`, `FAILED`, `EXPIRED`. Chưa cấu hình VNPAY → 503 |
| `GET /bookings/{id}/payment-requests/current` | Trả lần thanh toán gần nhất. `paymentUrl` chỉ có khi `PENDING`; `resultMessage` có khi `FAILED` (ví dụ "Bạn đã hủy giao dịch.") |
| `GET /payments/vnpay/ipn` | Mới. Không dùng JWT; phản hồi `{"RspCode": "..", "Message": ".."}` |
| `GET /payments/vnpay/return` | Mới. Không dùng JWT; trả 302 về trang thanh toán của đơn |
| `POST /payments/sepay/webhook` | Đã bỏ |

## Thay đổi chính trong code

**Backend:**
- Bỏ webhook SePay, VietQR, phần dò mã đơn trong nội dung chuyển khoản và phần tài khoản nhận tiền (`PayoutAccountResolver`…).
- Thêm `VnpayGateway` (ký link, kiểm chữ ký, theo đúng cách ký của VNPAY 2.1.0), `VnpayResultService` (ghi nhận kết quả) và `VnpayController`.
- `SecurityConfig`: mở `GET /api/v1/payments/vnpay/ipn` và `/return` cho mọi người, không đọc Bearer ở hai đường dẫn này.
- **Migration mới `V5_2__switch_payment_to_vnpay.sql`.** `V5`/`V5_1` (bản SePay) đã lên `main` qua PR #11 nên giữ nguyên, không sửa. V5_2 dùng `ALTER TABLE` để đổi `payment_requests` và `payment_transactions` sang VNPAY, và đổi giá trị `owner_receipts.source` từ `GATEWAY_TRANSFER` thành `GATEWAY_PAYMENT`. Đã thử trên PostgreSQL 17: DB đã chạy `main` nâng lên V5_2 cho schema giống hệt bản tạo mới. Nếu bảng đã có dữ liệu SePay thì migration dừng và rollback, không mất gì; khi đó làm lại DB demo (`docker compose down -v`).
- Bỏ `findIdsByUpperBookingCodes` (TV3 tự thêm vào `BookingRepository`, `BookingPaymentService` trước đây), vì VNPAY trả đúng mã giao dịch nên không phải dò mã đơn nữa.

**Frontend:**
- Trang thanh toán (`payment-panel.tsx`): bỏ khung mã QR và số tài khoản. Thêm nút "Thanh toán … qua VNPAY". Báo lý do khi lần trước thất bại, và báo "đang chờ kết quả" khi vừa quay về.
- Mock: link thanh toán trỏ về lại chính trang thanh toán, đơn được giả lập trả tiền thành công sau vài giây. Bật, tắt hoặc làm ngay bằng công cụ demo.
- Sửa câu chữ "chuyển khoản/VietQR" thành "thanh toán/VNPAY" ở trang đặt sân (`booking-checkout`), chi tiết đơn và các bước trên trang chủ (`booking-steps`, của TV1). Hình minh họa mã QR trên trang chủ giữ nguyên, vì VNPAY cũng cho quét QR.

## Đăng ký và cấu hình VNPAY sandbox

1. Đăng ký tại <https://sandbox.vnpayment.vn/devreg/> (trang này chuyển sang `pay.vnpaytest.vn`). VNPAY gửi email có **TMN code** (`vnp_TmnCode`), **Hash secret** (`vnp_HashSecret`), URL thanh toán test (`https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html`) và thẻ test. Tài liệu tích hợp: <https://sandbox.vnpaytest.vn/apis/docs/gioi-thieu/>.
2. Đặt biến môi trường, hoặc điền vào `.env` ở thư mục gốc khi chạy `docker compose`:

   | Biến | Mặc định | Ý nghĩa |
   | --- | --- | --- |
   | `VNPAY_TMN_CODE` | trống | Mã website. Trống thì không tạo được link (503) và mọi kết quả gửi về bị từ chối |
   | `VNPAY_HASH_SECRET` | trống | Khóa ký HMAC. Chỉ để ở backend, không đưa ra frontend, không commit |
   | `VNPAY_PAY_URL` | `https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html` | Đổi khi lên môi trường thật |
   | `VNPAY_RETURN_URL` | `${APP_PUBLIC_BASE_URL}/api/v1/payments/vnpay/return` | Thường không cần đặt, vì `/api` đã được proxy (Vite ở máy, Vercel khi deploy) chuyển sang backend |

3. **IPN URL** (để VNPAY báo kết quả kể cả khi người mua đóng trình duyệt): khai báo `https://<tên miền công khai>/api/v1/payments/vnpay/ipn` với VNPAY. Email đăng ký không kèm tài khoản trang quản trị, nên gửi IPN URL cho bộ phận kỹ thuật ghi trong email. Bản deploy dùng tên miền Vercel. Khi chạy ở máy cần mở đường hầm (ngrok, cloudflared) tới cổng 5173 hoặc 8080. Chưa có IPN vẫn demo được nhờ Return URL.

### Thẻ test của VNPAY sandbox

Theo email đăng ký sandbox của VNPAY.

| Ngân hàng | Số thẻ | Tên chủ thẻ | Ngày phát hành | OTP |
| --- | --- | --- | --- | --- |
| NCB | `9704198526191432198` | `NGUYEN VAN A` | `07/15` | `123456` |

### Thử ở máy

1. Chép `.env.example` thành `.env` ở thư mục gốc rồi điền `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`. `docker compose up` tự đọc `.env`. Chạy `./mvnw spring-boot:run` thì nạp trước bằng `set -a; . ../.env; set +a` (trong thư mục `backend`). Chạy frontend với backend thật (`VITE_ENABLE_MOCKS=false`, xem `docs/tv5`).
2. Đặt sân → trang thanh toán → bấm "Thanh toán qua VNPAY" → chọn thẻ nội địa NCB, nhập thẻ test → OTP `123456`.
3. VNPAY đưa về trang thanh toán, đơn sang `PAID` và trang tự chuyển sang chi tiết đơn.
4. Thử thêm nhánh hủy: bấm "Hủy" trên trang VNPAY. Trang thanh toán báo "Bạn đã hủy giao dịch." và cho thanh toán lại.

## Ảnh hưởng tới các thành viên khác

- **TV2:**
  - Không cần làm gì thêm so với báo cáo 05/12. Vẫn phát `BookingStatusChanged`, gọi `RefundService.open` khi hủy đơn đã trả tiền và đẩy realtime như cũ.
  - Mã đơn không còn bị ràng buộc định dạng để dò trong nội dung chuyển khoản. Backend tự lọc ký tự không phải chữ hoặc số khi tạo `vnp_TxnRef`.
  - Migration: TV3 thêm `V5_2`, đứng trước `V6__member_booking_checkout.sql` và `V7__owner_booking_requests.sql` của TV2. Không trùng số và không đụng bảng của nhau. Nếu PR của TV3 merge trước PR của TV2 thì không ai phải đổi gì. DB ở máy TV2 đã chạy V6, V7 sẽ báo V5_2 "chạy sau" (out of order), chỉ cần làm lại DB. Nếu TV2 merge trước thì TV3 đổi `V5_2` thành `V8` trước khi merge.
- **TV4:** không cần tạo `PayoutAccountResolver` nữa. Tiền về tài khoản merchant VNPAY của nền tảng (Q16 mới). Tài khoản nhận tiền của chủ sân vẫn giữ trên màn hình chủ sân, dùng cho việc chuyển tiền cho chủ sân, ngoài phạm vi demo. Thống kê vẫn đọc `owner_receipts`, chỉ đổi giá trị `source` thành `GATEWAY_PAYMENT`.
- **TV5:** xem lại `SecurityConfig` (đổi từ webhook SePay sang hai đường dẫn GET của VNPAY). Trên EC2 thì đặt `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` thay cho các biến `SEPAY_*`, `PAYOUT_*` cũ.
- **TV1:** câu chữ bước "Thanh toán" trên trang chủ đã đổi (mục trên); xem lại nếu muốn chỉnh giọng văn hoặc hình minh họa.

## Test

| Test | Kiểm tra |
| --- | --- |
| `VnpayGatewayTest` | Chuỗi ký sắp xếp đúng, bỏ giá trị rỗng, dấu cách thành `+`. HMAC khớp giá trị tính độc lập bằng Python. Link chứa đủ tham số, giờ Việt Nam. Từ chối dữ liệu bị sửa, sai terminal, thiếu chữ ký |
| `VnpayIntegrationTest` | Thành công → `PAID` kèm giao dịch, `owner_receipts`, sự kiện trạng thái, thông báo, email. IPN lặp → `02`. Return URL ghi nhận khi không có IPN. Giả mạo, không có đơn, sai số tiền. Hủy rồi thanh toán lại. Trong 90 giây chờ thì nhận, trễ hạn thì lưu để hoàn. Thanh toán hai lần |
| `VnpayNotConfiguredTest` | Chưa cấu hình thì tạo link trả 503 và IPN trả `97` |
| `PaymentRequestApiTest` | Link có đủ tham số và chữ ký, mỗi lần gọi một link mới, các trường hợp 404/409/401 |

`cd backend && ./mvnw clean test`: 66/66. Máy dùng JDK thấp hơn 25 thì thêm `-Djava.version=21`.

## Còn dở dang

- ~~Chưa chạy với VNPAY sandbox thật.~~ Đã thử với sandbox thật ngày 09/12, xem [báo cáo 09/12](2026-12-09-ket-noi-vnpay-sandbox-that.md).
- Chưa có API hoàn tiền tự động qua VNPAY. Hoàn tiền vẫn theo luồng chủ sân xác nhận, thành viên xác nhận như đặc tả. Giao dịch `REQUIRES_REVIEW` (trễ hạn, thanh toán trùng) chưa có màn hình xử lý.
- ERD (`DatSan-ERD-v1.1-Chu-thich.md`) còn mô tả cột cũ của `payment_requests` (thông tin tài khoản nhận); cần cập nhật theo migration V5_2.
- Chưa chạy test chung với nhánh `feature/tv2-booking-hold` (giữ chỗ, WebSocket, V6, V7). Nên chạy lại khi một trong hai PR đã vào `main`.
