# Test E2E (Playwright)

Ba luồng chính chạy trên backend thật và PostgreSQL thật, không dùng MSW:

| File | Luồng |
| --- | --- |
| `booking.e2e.ts` | Thành viên chọn sân và khung giờ trên giao diện, đặt sân, đơn ở trạng thái `HOLD` |
| `payment.e2e.ts` | Thành viên thanh toán qua VNPAY, đơn chuyển sang `PAID` ("Chờ chủ sân xác nhận") |
| `owner-approval.e2e.ts` | Chủ sân duyệt một đơn đã thanh toán, đơn chuyển sang `CONFIRMED`, thành viên thấy "Đã xác nhận" |

## Cách chạy

1. Bật database (ở thư mục gốc repo):

   ```bash
   docker compose up -d db
   ```

2. Bật backend với các biến môi trường dành cho E2E (thư mục `backend`, JDK 21):

   ```bash
   export APP_PUBLIC_BASE_URL=http://localhost:5174
   export VNPAY_TMN_CODE=E2ETEST1
   export VNPAY_HASH_SECRET=E2EHASHSECRETE2EHASHSECRET123456
   export RATE_LIMIT_ENABLED=false
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
   ```

   - `VNPAY_HASH_SECRET` phải trùng với secret mà test dùng (`E2E_VNPAY_HASH_SECRET`), vì test đóng vai VNPAY và tự ký kết quả thanh toán.
   - `APP_PUBLIC_BASE_URL` là địa chỉ mà VNPAY Return URL chuyển hướng về, tức Vite chạy cho E2E.

3. Chạy test (thư mục `frontend`):

   ```bash
   npx playwright install chromium   # chỉ cần lần đầu
   npm run e2e
   npm run e2e:report                # xem báo cáo HTML khi có test lỗi
   ```

   Playwright tự bật Vite ở cổng `5174` với `VITE_ENABLE_MOCKS=false`, trỏ proxy vào backend.

## Dữ liệu test

`global-setup.ts` tạo một bộ dữ liệu mới cho mỗi lần chạy, nên chạy nhiều lần không bị trùng lịch:

- Một chủ sân và một thành viên đăng ký qua API, số điện thoại ngẫu nhiên.
- Ghi thẳng vào DB: xác thực email, gán vai trò `OWNER`, tạo môn thể thao và một sân `ACTIVE`.
- Chủ sân tạo sân con "Sân E2E 1" qua API, mở cửa 06:00–22:00 mỗi ngày, giá mặc định 100.000đ/giờ.
- Ngày chơi là 3 ngày sau theo giờ Việt Nam. Mỗi test dùng một khung giờ riêng: 08:00, 10:00 và 14:00.

Thông tin được lưu vào `e2e/.seed.json`. File này đã có trong `.gitignore`.

## Giả lập VNPAY

Test không gọi sandbox VNPAY thật. Khi trình duyệt mở trang `vpcpay.html`, test chặn request đó rồi:

1. Gọi IPN của backend với chữ ký HMAC-SHA512 hợp lệ, xem `support/vnpay.ts`.
2. Chuyển hướng trình duyệt về Return URL kèm tham số đã ký, giống VNPAY thật.

## Biến môi trường tùy chọn

| Biến | Mặc định |
| --- | --- |
| `E2E_APP_PORT` | `5174` |
| `E2E_API_URL` | `http://localhost:8080` |
| `E2E_DATABASE_URL` | `postgres://datsan:datsan@localhost:5432/datsan` |
| `E2E_VNPAY_HASH_SECRET` | `E2EHASHSECRETE2EHASHSECRET123456` |
