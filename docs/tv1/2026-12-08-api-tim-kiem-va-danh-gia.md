# API tìm kiếm sân, đánh giá và nối trang với backend thật

**Ngày:** 08/12/2026 · **Người làm:** TV1 · **Nhánh:** `tv1/search-review` · **Use case:** UC-01, UC-08

## Tóm tắt

Backend đã có 6 API của TV1. Các trang tìm sân, bản đồ, chi tiết sân, sân nổi bật ở trang chủ và form đánh giá chạy được với backend thật (`VITE_ENABLE_MOCKS=false`), không cần mock.

| Phương thức, đường dẫn | Quyền | Ghi chú |
| --- | --- | --- |
| `GET /venues` | Công khai | Lọc `q`, `sportId`, `district`, `minPrice`, `maxPrice`, `minRating`, `featured`; sắp xếp `ratingAverage`, `minPricePerHour`, `distance` (cần `lat`, `lng`) (Q21) |
| `GET /venues/{id}` | Công khai | Thông tin sân, sân con đang hoạt động kèm giờ mở cửa, chủ sân, điểm đánh giá. Không có lịch trống (Q09) |
| `GET /venues/{id}/reviews` | Công khai | Phân trang, mới nhất trước; `sort` nhận `createdAt`, `rating` |
| `GET /sports` | Công khai | Phân trang, theo tên |
| `POST /bookings/{id}/reviews` | Chủ đơn | 201 kèm `Location`. Chỉ đơn `COMPLETED` của chính mình |
| `PATCH /reviews/{id}` | Tác giả | Sửa trong 7 × 24 giờ kể từ lúc tạo (Q12). Field không gửi thì giữ nguyên |

Backend 76/76 test qua (thêm 10 test cho TV1). Frontend 93/93 test qua; typecheck, oxlint và Steiger không báo lỗi mới.

## Dữ liệu chưa có thì trả rỗng

Nhánh này tách từ `main`, nơi chưa có bảng giá (`court_price_rules` nằm trên nhánh `feature/tv2-booking-hold`), ảnh, tiện ích và cờ nổi bật. Theo thống nhất, API vẫn trả đủ field nhưng để rỗng:

| Field | Giá trị hiện tại | Khi nào có thật |
| --- | --- | --- |
| `minPricePerHour` | `0`; lọc và sắp xếp theo giá vẫn chạy trên giá trị này | Sau khi nhánh TV2 merge: thay hằng `MIN_PRICE_PER_HOUR` trong `VenueSearchRepository` bằng truy vấn con trên `court_price_rules` |
| `priceTable` | `[]` | Cùng lúc với giá |
| `featured` | `false`, nên `featured=true` trả danh sách rỗng và trang chủ chưa có sân nổi bật | Khi có cột hoặc bảng đánh dấu nổi bật |
| `coverImageUrl`, `imageUrls`, `amenities` | `null` / `[]` | Khi TV4 có `venue_media`, `amenities` và TV5 có API tải tệp |
| `imageUrls` của đánh giá | `[]`. Gửi `imageUploadIds` không rỗng thì nhận 400 `UPLOAD_NOT_FOUND` | Khi có API `/uploads` |

`owner.phone` lấy từ `venues.contact_phone` (số liên hệ của địa điểm), không lấy số cá nhân của chủ sân.

## Đánh giá

- Bảng mới `reviews` (migration **`V8__create_reviews.sql`**; V6, V7 để dành cho migration của TV2). `booking_id` là `UNIQUE` nên mỗi đơn chỉ có một đánh giá, kể cả khi hai request chạy song song. Số sao có `CHECK` 1–5.
- Đơn của người khác hoặc không tồn tại: 404. Đơn chưa `COMPLETED`: 409 `BOOKING_INVALID_STATE`. Đã đánh giá: 409 `REVIEW_ALREADY_EXISTS`. Quá 7 ngày: 409 `REVIEW_EDIT_WINDOW_CLOSED`.
- Đọc đơn qua `BookingPaymentService.find` của module booking, không đọc thẳng repository của TV2.
- `ReviewService.findForBooking(bookingId)` trả `BookingReviewResponse` (`id, rating, content, createdAt, editableUntil`). **TV2:** gọi hàm này để điền trường `review` của `BookingResponse`, vì form đánh giá ở trang chi tiết đơn đọc trường đó.
- Điểm trung bình tính từ bảng `reviews` mỗi lần truy vấn, làm tròn 1 chữ số.

## Thay đổi frontend

- `Sport` bỏ trường `code`, vì bảng `sports` chỉ có tên. Ảnh minh họa ở phần sân nổi bật giờ chọn theo tên môn. Mock cũng bỏ `code` cho khớp.
- Sân có `minPricePerHour = 0` hiện "Chưa có bảng giá" thay vì "Từ 0đ/giờ" (thẻ sân, chi tiết sân, bản đồ, sân nổi bật).
- Ghi chú trong `entities/venue`, `entities/review` những field backend đang trả rỗng.

## Đã kiểm tra với PostgreSQL 17

Chạy backend trên một PostgreSQL 17 tạm, nạp `backend/demo/week2-courts.sql`, đăng ký tài khoản thật qua API rồi gán 2 đơn `COMPLETED` cho tài khoản đó:

- Flyway chạy V1 → V5_2 → V8; Hibernate kiểm tra entity `Review` khớp schema.
- Viết 2 đánh giá (201, có `Location`), viết lại (409), chưa đăng nhập (401), sửa số sao (200, trang sân hiện "đã sửa").
- Lọc theo môn và quận, tìm "hồ TÂY" (không phân biệt hoa thường, có dấu), `minRating`, sắp xếp theo khoảng cách (sân không có tọa độ nằm cuối), 404 với sân không tồn tại.
- Mở các trang `/venues`, `/venues/{id}` và trang chủ với `VITE_ENABLE_MOCKS=false`: 10 sân, môn lấy từ `/sports`, điểm 4.5 (2 đánh giá), giờ mở cửa theo thứ, 4 sân con, danh sách đánh giá.

Lỗi tìm thấy và đã sửa trong lúc thử: sân chưa có tọa độ bị tính khoảng cách 20015 km, vì `LEAST` của cả PostgreSQL và H2 bỏ qua NULL. Đã thêm điều kiện loại sân thiếu tọa độ và test cho trường hợp này.

## Còn dở dang

- Thay giá 0 bằng giá thật sau khi nhánh TV2 merge, và gắn `review` vào `BookingResponse` (cần TV2).
- **Thứ tự migration:** DB nào chạy V8 trước khi có V6, V7 thì Flyway sẽ báo "resolved migration not applied" khi nhánh TV2 merge. DB ở máy thì làm lại bằng `docker compose down -v`. Không nên chạy nhánh này lên DB dùng chung (EC2) trước khi TV2 merge.
- `GlobalExceptionHandler` trả 500 khi tham số query không giải mã được UTF-8 (`InvalidParameterException` của Tomcat). Nên trả 400 `INVALID_QUERY_PARAMETER`; việc này thuộc module `common` (TV5).
- Ô tải ảnh trong form đánh giá sẽ báo lỗi với backend thật cho tới khi có `/uploads`.
