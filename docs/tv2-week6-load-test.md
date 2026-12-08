# TV2 — Kết quả tuần 6: k6 và virtual threads

Ngày thực hiện: **08/12/2026**, đối chiếu nhiệm vụ TV2 tuần 6 trong [kế hoạch dự án](ke-hoach-do-an-dat-san-java.md). Phạm vi là luồng tạo booking; không nâng cấp database đang chạy của dự án.

## Kết quả

- **Đạt:** 100 request tranh cùng một slot → đúng **1 `201/HOLD`**, **99 `409/BOOKING_SLOT_TAKEN`**. Lặp lại 3 lần ở mỗi chế độ thread, cả 6 lượt đều đạt.
- **Đạt:** bật `spring.threads.virtual.enabled: true` trong [application.yaml](../backend/src/main/resources/application.yaml). Kiểm tra `Thread.currentThread().isVirtual()` trên request HTTP thật, không chỉ đọc giá trị cấu hình.
- **Đạt:** đo và so sánh thông lượng trước/sau bằng 3 cặp chạy, mỗi lượt có 2.000 request warmup và 20.000 request tạo booking thành công.
- **Nhận xét:** trung vị virtual threads thấp hơn platform threads **7,38%** trong phép đo này. Kết quả không cho thấy lợi ích tăng thông lượng ổn định ở tải 100 VU trên máy hiện tại; virtual threads vẫn được bật theo yêu cầu kế hoạch.

## Môi trường và phương pháp

Windows `10.0.26300.0`, 20 logical processors, OpenJDK **25.0.2**, Spring Boot **4.1.1**, PostgreSQL **18.6**, k6 **2.4.0**. Backend, PostgreSQL và k6 chạy cùng máy qua loopback. JVM heap cố định 512 MiB, Hikari tối đa 20 kết nối cho cả hai chế độ.

Mỗi lượt khởi động JVM mới và database `datsan_loadtest` mới trong cluster PostgreSQL riêng tại `backend/target/`, cổng 55432. Backend lắng nghe cổng 18080. Flyway chạy toàn bộ migration thật; k6 sử dụng 100 tài khoản, JWT và session thật. Kết thúc runner tự dừng các tiến trình kiểm thử.

Thứ tự chạy: **platform → virtual → virtual → platform → platform → virtual**. Warmup và throughput dùng sân khác nhau; mỗi VU có sân riêng, các lượt tạo booking dùng giờ không chồng lấn. Bài race dùng chung một sân, một khoảng giờ, 100 người khác nhau và 100 khóa idempotency khác nhau.

Thông lượng được tính bằng `20.000 / (thời điểm nhận xong response cuối − thời điểm phát request đầu)`, bỏ khoảng chờ đồng bộ trước khi phát tải. Thời gian đo thực tế mỗi lượt khoảng 8,8–11,4 giây. Trước đó có lượt chạy thăm dò 2.000 request để xác nhận bộ chạy; số liệu thăm dò không trộn vào bảng chính.

## So sánh thông lượng

| Cặp | Chế độ | Booking/giây | Thời gian đo (giây) | p95 HTTP (ms) | p99 HTTP (ms) |
|---|---|---:|---:|---:|---:|
| 1 | Platform | 2.137,67 | 9,356 | 85,77 | 203,48 |
| 1 | Virtual | 2.284,93 | 8,753 | 73,85 | 130,59 |
| 2 | Platform | 1.865,85 | 10,719 | 98,49 | 286,37 |
| 2 | Virtual | 1.747,34 | 11,446 | 98,63 | 196,06 |
| 3 | Platform | 1.926,78 | 10,380 | 98,29 | 263,70 |
| 3 | Virtual | 1.784,60 | 11,207 | 96,42 | 195,46 |

Trung vị: **platform 1.926,78 booking/giây**, **virtual 1.784,60 booking/giây**. Thay đổi: `(1.784,60 / 1.926,78 − 1) × 100 ≈ −7,38%`.

Cả 6 lượt đều tạo đủ **20.000 booking**, không phản hồi lỗi ngoài dự kiến và không request nào chạy sai chế độ thread. Virtual threads nhanh hơn ở cặp 1 nhưng chậm hơn ở cặp 2 và 3. Với 100 VU, pool kết nối DB hữu hạn và các tiến trình dùng chung máy, chưa thể quy kết chênh lệch này hoàn toàn cho cơ chế thread hoặc suy diễn thành năng lực production. Bộ đo chưa phải kiểm thử tải kéo dài hay xác định điểm bão hòa.

## Bằng chứng chống đặt trùng

| Cặp | Chế độ | HTTP 201/HOLD | HTTP 409/SLOT_TAKEN | Booking race trong DB | Độ lệch phát 100 request (ms) |
|---|---|---:|---:|---:|---:|
| 1 | Platform | 1 | 99 | 1 | 12 |
| 1 | Virtual | 1 | 99 | 1 | 5 |
| 2 | Platform | 1 | 99 | 1 | 10 |
| 2 | Virtual | 1 | 99 | 1 | 4 |
| 3 | Platform | 1 | 99 | 1 | 53 |
| 3 | Virtual | 1 | 99 | 1 | 47 |

100 VU được đồng bộ mốc phát đầu; cột cuối ghi nhận khoảng cách giữa thời điểm phát sớm nhất và muộn nhất trên máy chạy k6. Đây là tải cạnh tranh từ 100 VU, không giả định request đến backend cùng một thời điểm tuyệt đối.

Sau mỗi lượt, hậu kiểm SQL xác nhận:

- 1 booking race ở trạng thái `HOLD`, 2.000 booking warmup, 20.000 booking throughput.
- Tổng **22.001 booking**, **22.001 invoice**, **22.001 event HOLD**, **22.001 bản ghi idempotency**.
- **0 cặp booking hoạt động chồng giờ** trên cùng sân.

Bài race kiểm tra luồng đầy đủ gồm khóa sân và ràng buộc PostgreSQL, không tách riêng cơ chế nào đã chặn từng request.

## Kiểm thử hồi quy

Sau khi bật virtual threads, chạy lại toàn bộ bộ test backend: **153 tests, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESS`). Lượt này bật cả `PostgresBookingIntegrityTest` bằng `DATSAN_TEST_PG_URL`, dùng database `datsan_regression` mới trong chính cluster kiểm thử riêng. Bộ test bao gồm kiểm tra ràng buộc PostgreSQL khi bỏ qua khóa ở service, booking/idempotency, lịch sử/hủy đơn và WebSocket.

Lệnh Maven đã chạy từ `backend/` với JDK 25 và biến môi trường PostgreSQL kiểm thử được thiết lập:

```powershell
./mvnw.cmd -o "-DargLine=-javaagent:$env:USERPROFILE/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar" test
```

## Mã nguồn và chạy lại

- [Kịch bản k6](../backend/load-tests/booking.js): threshold về số response, mã lỗi nghiệp vụ và loại thread.
- [Runner PowerShell](../backend/load-tests/run.ps1): build, cluster riêng, fixture, chạy 3 cặp và hậu kiểm DB.
- [Test launcher](../backend/src/test/java/vn/datsan/backend/booking/BookingLoadServer.java): tạo fixture/session; không đóng gói vào production.
- [Hướng dẫn chạy](../backend/load-tests/README.md).
- [Số liệu tổng hợp](../backend/load-tests/results/2026-12-08/results.json); cùng thư mục có JSON k6 của warmup/race/throughput và hậu kiểm SQL cho từng lượt. Không lưu JWT trong các tệp báo cáo.

Kết quả phù hợp để nghiệm thu hai yêu cầu tuần 6 của TV2: chống đặt trùng ở mức 100 request cạnh tranh và có so sánh đo được khi bật virtual threads.
