# Kịch bản demo thanh toán, hoàn tiền và thông báo

Dành cho buổi bảo vệ: người demo phần TV3 và người hỗ trợ trên máy thứ hai. Thời lượng khoảng 8 phút cho phần chính, thêm 2 phút nếu demo hoàn tiền.

## 1. Chuẩn bị trước buổi demo

**Một ngày trước, khi còn mạng:**

- [ ] Server demo (TV5) đã có `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`, `VNPAY_PAY_URL` của sandbox. Khóa chỉ nằm trong `.env` của server và `.env` gốc trên máy TV3, không đưa lên repo hay slide.
- [ ] Thanh toán thử một lần trên server demo bằng thẻ test NCB (xem [bảng thẻ test](2026-12-06-chuyen-thanh-toan-sang-vnpay.md)). Đơn chuyển "Chờ chủ sân xác nhận" là đạt.
- [ ] Dữ liệu demo (TV2, TV4) có:
  - tài khoản thành viên và tài khoản chủ sân, đã xác thực email;
  - một sân `ACTIVE` có giá, mở cửa đủ lâu;
  - một đơn `COMPLETED` của thành viên chưa có đánh giá, để demo thông báo đánh giá mới;
  - một đơn đã thanh toán, để chủ sân từ chối khi demo hoàn tiền (hoặc tạo ngay trong buổi demo).
- [ ] Hộp thư của tài khoản thành viên mở được trên máy demo, để cho xem email.
- [ ] Chuẩn bị phương án dự phòng mức 2 (mục 4) trên máy TV3: `docker compose pull`, `npm ci`, `npx playwright install chromium`, chạy `./mvnw -q -DskipTests package` một lần để Maven tải đủ thư viện.

**Trước giờ demo 15 phút:**

- [ ] Mở hai cửa sổ trình duyệt cạnh nhau: trái là thành viên, phải là chủ sân (dùng hai profile Chrome hoặc một cửa sổ ẩn danh). Đăng nhập sẵn.
- [ ] Dán sẵn số thẻ, tên chủ thẻ, ngày phát hành vào một ghi chú để copy nhanh. Hạn giữ chỗ chỉ 5 phút.
- [ ] Khung giờ đặt phải cách lúc demo ít nhất 3 giờ (quy tắc đặt trước 3 giờ đến 30 ngày).

## 2. Cảnh demo chính

| # | Thao tác | Kết quả cần chỉ cho hội đồng | Ý cần nói |
|---|---|---|---|
| 1 | Thành viên chọn sân, chọn khung giờ, bấm "Xác nhận và giữ chỗ" | Trang thanh toán có đồng hồ đếm ngược 5 phút | Đơn ở `HOLD`, khung giờ đã bị khóa với người khác |
| 2 | Bấm "Thanh toán … qua VNPAY" | Chuyển sang trang sandbox của VNPAY, đúng số tiền | Backend tạo link có chữ ký HMAC-SHA512; hash secret chỉ ở server, không bao giờ xuống trình duyệt |
| 3 | Chọn thẻ nội địa → NCB → nhập thẻ test → "Đồng ý & Tiếp tục" → OTP `123456` | VNPAY đưa về trang thanh toán của đơn, hiện "Thanh toán thành công. Chủ sân sẽ xác nhận trước …" | Return URL và IPN đều được kiểm chữ ký và số tiền, chỉ ghi nhận một lần |
| 4 | Nhìn cửa sổ chủ sân, không tải lại trang | Chuông hiện thông báo "Có đơn chờ duyệt" ngay | Thông báo đẩy qua WebSocket sau khi commit |
| 5 | Mở hộp thư thành viên | Email "Đã nhận thanh toán – đơn …" | Email gửi bất đồng bộ, lỗi email không làm hỏng thanh toán |
| 6 | Chủ sân vào mục Đơn đặt, bấm "Duyệt" | Cửa sổ thành viên: chuông "Đặt sân thành công", đơn "Đã xác nhận"; email "Đặt sân thành công – đơn …" | Hạn duyệt = min(lúc trả + 24h, giờ chơi − 2h); quá hạn đơn tự hủy và hoàn tiền (A3) |
| 7 | Thành viên mở đơn `COMPLETED` đã chuẩn bị, gửi đánh giá | Chuông chủ sân: "Có đánh giá mới" | F42: chủ sân được báo khi có đơn mới, đơn hủy, đánh giá mới |

## 3. Cảnh phụ: thanh toán lỗi và hoàn tiền

Chỉ làm khi còn thời gian.

| # | Thao tác | Kết quả |
|---|---|---|
| 8 | Đặt đơn mới, sang VNPAY rồi bấm "Quay lại", "Xác nhận hủy" trên trang VNPAY | Trang thanh toán báo "Bạn đã hủy giao dịch.", vẫn còn nút thanh toán lại trong 5 phút giữ chỗ |
| 9 | Chủ sân bấm "Từ chối" một đơn đã thanh toán | Thành viên được báo; chủ sân thấy "Đã từ chối đơn. Hãy hoàn tiền cho thành viên trong 12 giờ." |
| 10 | Chủ sân vào mục Hoàn tiền, bấm "Xác nhận đã hoàn", nhập số tiền, mã chuyển khoản | Thành viên được báo "Chủ sân đã hoàn tiền" |
| 11 | Thành viên mở đơn, bấm "Tôi đã nhận được tiền" | Đơn chuyển "Đã hoàn tiền"; chủ sân được báo "Hoàn tiền hoàn tất" |

Nói thêm khi được hỏi: quá hạn hoàn mà chưa xong thì tác vụ A4 chuyển khoản đó lên quản trị viên (mục Hoàn tiền của admin). Tiền về sau hạn giữ chỗ hoặc trả trùng không làm đơn `PAID` mà vào danh sách khoản cần hoàn của admin (`/admin/payment-reviews`).

## 4. Phương án dự phòng

| Sự cố | Cách xử lý |
|---|---|
| VNPAY sandbox chậm hoặc báo lỗi chung | Quay lại trang thanh toán, bấm thanh toán lại: mỗi lần là một link mới. Thử bằng cửa sổ thường (không chặn cookie). |
| Quá 5 phút giữ chỗ khi đang ở VNPAY | Không trả tiền nữa. Đặt đơn mới. Nếu lỡ trả, khoản đó thành "cần hoàn" (đây cũng là một tình huống để giải thích). |
| Mạng chậm, OTP lâu | Người hỗ trợ đọc trước số thẻ; không dừng lâu ở hộp điều khoản. VNPAY trả mã 15 khi hết thời gian chờ. |
| **Mức 2: mất mạng hoặc server demo không vào được** | Chạy toàn bộ trên máy TV3, Playwright đóng vai VNPAY (xem dưới). |
| **Mức 3: máy demo hỏng** | Chiếu video quay sẵn luồng thanh toán thật trên sandbox (TV1 quay, TV3 duyệt nội dung). |

**Mức 2, chạy không cần Internet** (đã chuẩn bị ở mục 1, các bước giống [`frontend/e2e/README.md`](../../frontend/e2e/README.md)):

1. Ở thư mục gốc: `docker compose up -d db`.
2. Ở `backend`, bật backend với khóa test của E2E (không dùng khóa sandbox thật), `APP_PUBLIC_BASE_URL=http://localhost:5174` và `RATE_LIMIT_ENABLED=false`, rồi `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`.
3. Ở `frontend`: `npm run e2e -- payment.e2e.ts owner-approval.e2e.ts --headed`. Trình duyệt tự đặt sân, sang "VNPAY" (do test ký kết quả bằng HMAC-SHA512 giống VNPAY), về trang đơn "Chờ chủ sân xác nhận", rồi chủ sân duyệt.

Cần nói rõ với hội đồng đây là cổng giả lập, phần còn lại (kiểm chữ ký, ghi nhận, chuyển trạng thái, thông báo) là code thật.

## 5. Câu hỏi hay gặp

| Câu hỏi | Trả lời ngắn | Xem code |
|---|---|---|
| Làm sao biết kết quả là của VNPAY, không bị giả? | Kiểm chữ ký HMAC-SHA512 trên toàn bộ tham số `vnp_*` đã sắp xếp, so số tiền với yêu cầu thanh toán; sai thì từ chối (mã 97, 04) | `VnpayGateway.verify`, `VnpayResultService` |
| IPN và Return URL cùng tới thì có ghi hai lần? | Không. Khóa yêu cầu thanh toán (`PESSIMISTIC_WRITE`), chỉ yêu cầu còn `PENDING` mới được ghi; giao dịch duy nhất theo (nhà cung cấp, mã giao dịch) | `PaymentRequestRepository.lockByTxnRef` |
| Tại sao cần cả IPN? | Return URL phụ thuộc trình duyệt khách: đóng tab là mất. IPN do VNPAY gọi thẳng server, cần URL công khai | `VnpayController` |
| Khách trả tiền sau khi hết giữ chỗ? | Không ghi nhận cho đơn (lịch có thể đã cho người khác), lưu giao dịch `REQUIRES_REVIEW` lý do `LATE_PAYMENT`, báo khách và admin để hoàn | `PaymentReviewService` |
| Chủ sân không hoàn tiền thì sao? | Tác vụ A4 mỗi 5 phút đánh dấu khoản quá hạn và báo admin, admin xử lý trong 48 giờ | `RefundEscalationJob` |
| Nhắc lịch gửi trùng không? | Mỗi đơn chỉ gửi một lần nhờ khóa chính (đơn, loại nhắc) của bảng `booking_reminders` | `BookingReminderService` |
| Thông báo realtime hoạt động thế nào? | Lưu thông báo trong transaction nghiệp vụ; sau commit đẩy tới `/user/queue/notifications` qua STOMP; rollback thì không gửi | `NotificationPublisher` |
