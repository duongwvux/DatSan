# TV2 — Kiểm thử tải tuần 6

Bộ kiểm thử gọi HTTP thật vào `POST /api/v1/bookings`, xác thực JWT/session thật và ghi vào PostgreSQL có đầy đủ Flyway migrations. `BookingLoadServer` chỉ nằm trong test classpath, không được đóng gói vào ứng dụng production.

## Chạy trên Windows

Cần JDK 21, PostgreSQL 18 (có `initdb`, `pg_ctl`, `psql`) và [k6](https://grafana.com/docs/k6/latest/set-up/install-k6/). Không cần khởi động PostgreSQL service hoặc cung cấp mật khẩu DB của dự án. Maven cần mạng ở lần đầu để tải dependencies. Báo cáo gốc được đo trước khi merge thay đổi Java 21 từ main, nên vẫn ghi đúng môi trường JDK 25 của lượt chạy đó.

Từ thư mục gốc repo, sửa đường dẫn cho phù hợp máy:

```powershell
./backend/load-tests/run.ps1 `
  -PgBin 'D:/Program Files/PostgreSQL/18/bin' `
  -K6Path 'C:/tools/k6/k6.exe' `
  -JavaHome 'C:/tools/jdk-21'
```

Mặc định chạy 3 cặp platform/virtual; cặp thứ hai đảo thứ tự. Dùng `-Repeats 1` để chạy nhanh một cặp. Có thể đổi `-PgPort 55432` và `-HttpPort 18080` nếu cổng đang bận. `-SkipBuild` chỉ dùng khi đã biên dịch đúng phiên bản mã nguồn hiện tại và đã có `backend/target/load-classpath.txt`.

Runner tạo cluster riêng trong một thư mục mới `backend/target/week6-<timestamp>-<id>/postgres`, chỉ lắng nghe loopback, và từ chối chạy nếu cổng đã bị chiếm. Database `datsan_loadtest` được tạo mới trước mỗi lượt đo trong cluster này. Runner tự dừng backend và cluster trong `finally`; không thay đổi PostgreSQL service/DB đang dùng của dự án. Cluster dùng trust authentication cục bộ nên chỉ dành cho máy phát triển cá nhân khi chạy kiểm thử.

## Ba kịch bản của mỗi lượt

| Kịch bản | Tải | Điều kiện đạt |
|---|---|---|
| `warmup` | 100 VU × 20 lượt; mỗi VU có sân riêng | 2.000 phản hồi `201` với booking `HOLD` |
| `race` | 100 VU × 1 lượt; 100 tài khoản, cùng sân và cùng giờ | Đúng 1 phản hồi `201/HOLD`, 99 phản hồi `409/BOOKING_SLOT_TAKEN` |
| `throughput` | 100 VU × 200 lượt; mỗi VU có sân riêng và 200 giờ không chồng lấn | 20.000 phản hồi `201/HOLD`, không lỗi |

`per-vu-iterations` bảo đảm mỗi VU chạy đúng số lượt. Một mốc phát chung sau setup giúp 100 VU bắt đầu lượt đầu gần nhau; báo cáo lưu độ lệch thời điểm phát thực tế, không giả định tất cả request đến server cùng một nano giây. Mỗi request dùng `Idempotency-Key` riêng; bài race kiểm tra tranh chấp slot giữa 100 người, không phải phát lại một booking.

Mỗi lượt có 100 tài khoản đã xác thực email, 201 sân và session/token mới. Các slot bắt đầu sau hai ngày, từ 08:00, nằm trong giờ hoạt động và giới hạn đặt trước. Warmup dùng sân khác với throughput. Hai chế độ cùng heap 512 MiB, Hikari tối đa 20 kết nối, cùng dữ liệu/cấu hình ngoài `spring.threads.virtual.enabled`.

Filter trong test launcher trả `X-Load-Thread-Mode` lấy từ `Thread.currentThread().isVirtual()`. k6 kiểm tra header trên mọi phản hồi để xác nhận cấu hình thực sự có tác dụng. Các job TV3 được tắt trong phép đo; logic giữ chỗ/hết hạn của booking vẫn hoạt động.

Runner dừng với lỗi nếu bất kỳ threshold nào thất bại. Sau HTTP, truy vấn DB xác nhận đúng 1 booking race đang `HOLD`, 2.000 booking warmup, 20.000 booking throughput, tổng 22.001 invoice/event HOLD/idempotency row và không có cặp booking hoạt động chồng giờ. Đây là kiểm chứng luồng đặt sân đầy đủ; bài race có cả khóa sân và constraint PostgreSQL, không tách riêng đóng góp của từng cơ chế.

## Đọc kết quả

Trong thư mục kết quả được in ở cuối lệnh:

- `results.json`: môi trường chạy, kết quả từng lượt, xác nhận DB; không chứa token.
- `<round>-<mode>/{warmup,race,throughput}.json`: metric/threshold k6 đầy đủ.
- `<round>-<mode>/database.json`: số đếm hậu kiểm PostgreSQL.
- Log backend/k6/PostgreSQL để tìm nguyên nhân khi chạy lỗi.
- `fixture.json`: chứa JWT thử nghiệm, chỉ giữ trong `target/` đã được Git ignore; không đưa vào báo cáo/commit.

Thông lượng = 20.000 request thành công / thời gian từ lúc phát request đầu đến khi nhận xong request cuối. Khoảng chờ setup không tính vào mẫu số. Latency p95/p99 lấy từ `http_req_duration`; độ trễ chờ mở kết nối không thuộc metric này. Dùng trung vị của 3 lượt mỗi chế độ, kèm kết quả từng lượt để thể hiện dao động.

Đây là benchmark cục bộ có k6, JVM và PostgreSQL cùng dùng tài nguyên máy; tải 100 VU chưa đủ để kết luận lợi ích ở mức tải cao hơn. Virtual threads không bảo đảm tăng tốc nếu DB/CPU hoặc connection pool là nút thắt. Không suy diễn số đo này thành năng lực production.

Kết quả đã chạy: [Báo cáo tuần 6](../../docs/tv2-week6-load-test.md).

Tham khảo k6: [per-VU iterations](https://grafana.com/docs/k6/latest/using-k6/scenarios/executors/per-vu-iterations/), [thresholds](https://grafana.com/docs/k6/latest/using-k6/thresholds/), [expectedStatuses](https://grafana.com/docs/k6/latest/javascript-api/k6-http/expected-statuses/).
