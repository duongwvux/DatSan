# Kết nối VNPAY sandbox thật

**Ngày:** 09/12/2026 · **Người làm:** TV3 · **Nhánh:** `tv3-feature/vnpay-sandbox` · **Chức năng:** F30, F31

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

Backend `./mvnw clean test`: 78/78 (tính cả test của các thành viên khác trên `main`).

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

## Cấu hình cho nhóm

- **Không commit** TMN code và Hash secret, không dán vào chat nhóm hay issue. Ai cần chạy thanh toán thật thì xin TV3 qua kênh riêng, rồi điền vào `.env` (chép từ `.env.example`).
- Máy chủ demo (EC2, TV5): đặt `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` trong biến môi trường hoặc trong `.env` cạnh `docker-compose.yml`. Không cần đặt `VNPAY_PAY_URL`.
- Khóa này chỉ dùng cho sandbox. Lên môi trường thật phải khai báo merchant với VNPAY và nhận bộ khóa khác.

## Còn dở dang

- Luồng đặt sân → thanh toán trên giao diện chỉ chạy được khi API tạo đơn và xem đơn của TV2 lên `main`. Khi đó chạy lại một lần từ trang đặt sân.
- IPN chưa khai báo với VNPAY, vì cần URL công khai. Chưa có IPN vẫn demo được nhờ Return URL.
