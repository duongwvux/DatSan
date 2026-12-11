# Hoàn thiện phần backend của TV5: hồ sơ, tải tệp, hồ sơ chủ sân, báo cáo, rate limit, Swagger, CI

**Ngày:** 11/12/2026 · **Nhánh:** `tv5-feature/backend-remaining` · **Căn cứ:** mục 6.1, 6.2, 7, 7.2, 10.1 của [use-case-api.md](../use-case-api.md)

## Đã làm

### API mới

| Endpoint | Use case | Ghi chú |
| --- | --- | --- |
| `PATCH /users/me` | UC-03 | Nhận `fullName`, `gender`, `dateOfBirth`, `contactAddress`, `phone`, `avatarUploadId`. Trường không gửi (null) thì giữ nguyên; `contactAddress` rỗng thì xóa. Không sửa được email, vai trò, trạng thái. Trả về giống `GET /users/me` |
| `POST /uploads` | chung | Multipart `file` + `purpose` (`AVATAR`, `VENUE_IMAGE`, `REVIEW_IMAGE`, `ANNOUNCEMENT_IMAGE`, `OWNER_DOCUMENT`, `REFUND_PROOF`, `REPORT_EVIDENCE`). Tối đa 5 MiB. Loại tệp nhận diện từ nội dung (magic bytes), không tin Content-Type: ảnh chỉ nhận JPEG/PNG/WebP, giấy tờ nhận thêm PDF |
| `GET /uploads/{id}` | chung | Công khai để thẻ `<img>` dùng được. Tệp riêng tư (giấy tờ, chứng từ, bằng chứng) chỉ trả cho người tải lên, quản trị viên, hoặc người có link kèm `?key=`; còn lại trả 404 |
| `POST /owner-applications`, `GET /owner-applications/me` | UC-04 | Đủ 4 loại giấy tờ, mỗi loại một tệp `OWNER_DOCUMENT` của chính người nộp. Q15: còn hồ sơ PENDING thì 409 `OWNER_APPLICATION_PENDING`; đã là chủ sân thì 409 `ALREADY_OWNER`. Nộp xong báo cho mọi quản trị viên |
| `POST /reports`, `GET /reports/me` | UC-09 | `relatedBookingId` phải là đơn của người gửi hoặc đơn tại địa điểm của chủ sân gửi; tối đa 5 tệp `REPORT_EVIDENCE`. Nộp xong báo cho quản trị viên |
| `GET /admin/reports?status=`, `POST /admin/reports/{id}/resolutions` | UC-20 phần báo cáo | Chỉ ADMIN; xử lý lần hai trả 409 `REPORT_ALREADY_RESOLVED`; báo cho người gửi |

### Thay đổi khác

- **Số điện thoại duy nhất (Q03):** đăng ký và sửa hồ sơ trả 409 `PHONE_ALREADY_EXISTS` khi số đã thuộc tài khoản khác. Chỉ kiểm tra ở tầng ứng dụng, **chưa có UNIQUE trong DB**: dữ liệu thử trên server có thể đã trùng số.
- **`GET /users/me` trả thêm `accountCode`** (Q20).
- **Rate limit (Bucket4j):** theo IP, mỗi phút 20 request cho đăng nhập/đăng ký/quên mật khẩu/gửi lại email, 30 lần tải tệp, 300 request cho API còn lại. Vượt quá trả 429 `RATE_LIMITED` kèm `Retry-After`. IPN/Return URL của VNPAY không bị giới hạn. Chỉnh bằng biến `RATE_LIMIT_*`, tắt bằng `RATE_LIMIT_ENABLED=false`.
- **Swagger UI:** `/swagger-ui.html`, đặc tả `/v3/api-docs` (chỉ các đường dẫn `/api/v1/**`). Bấm Authorize và dán access token để thử API cần đăng nhập. Tắt bằng `SPRINGDOC_ENABLED=false`.
- **Lỗi multipart:** tệp quá lớn trả 413 `FILE_TOO_LARGE`; thiếu phần `file` trả 400 `VALIDATION_FAILED`.
- **Migration `V12__uploads_and_reports.sql`:** thêm `files.purpose`, `files.access_key`; tạo bảng `reports`, `report_attachments` theo ERD; thêm index `users.phone`.
- **Docker:** tệp lưu ở `/app/data/uploads`, Compose gắn volume `datsan-uploads`. Chạy ở máy thì lưu vào `backend/data/uploads` (đã bỏ qua trong git).
- **GitHub Actions** (`.github/workflows/ci.yml`): backend `./mvnw verify` trên Java 21; frontend `lint`, `lint:fsd`, `test:run`, `build`.

## Ảnh hưởng tới người khác

- **TV4:** thêm vào phần của TV4 nhưng không đổi hành vi cũ: factory `OwnerApplication.submit(...)`, constructor `OwnerApplicationDocument(...)`, hai phương thức truy vấn trong `OwnerApplicationRepository`. Bảng `owner_applications` thuộc module user (mục 10.1) nhưng entity đang nằm ở `admin`, nên chỉ bổ sung, không chuyển entity.
- **TV4, TV1:** `files.storage_key` giờ chính là đường dẫn tải về (`/api/v1/uploads/{id}`, tệp riêng tư thêm `?key=...`). Code hiện có của TV4 dùng `storageKey` làm URL ảnh sân và URL giấy tờ trong trang duyệt hồ sơ nên chạy được ngay. **Đừng trả `storageKey` của tệp riêng tư cho người không có quyền xem**, vì link đó mở được tệp mà không cần đăng nhập.
- **Module khác nhận id tệp trong request:** dùng `UploadService.requireOwnUpload(userId, fileId, purpose, field)` để kiểm tra tệp đúng là của người gửi và đúng mục đích. Hiện ảnh sân (TV4), chứng từ hoàn tiền (TV3) mới chỉ kiểm tra tệp tồn tại.
- **Test của mọi người:** profile `test` tắt rate limit và lưu tệp vào `target/test-uploads`. Test tự đăng ký tài khoản qua API cần dùng số điện thoại khác nhau (xem `UserTestData.randomPhone()`).

## Kiểm thử

- `./mvnw test`: tất cả test qua (6 test PostgreSQL bỏ qua khi không có `DATSAN_TEST_PG_URL`). Thêm `UploadApiTest`, `UserProfileApiTest`, `OwnerApplicationApiTest` (gồm cả luồng admin duyệt bằng API của TV4), `ReportApiTest`, `RateLimitFilterTest`, và test trùng số điện thoại khi đăng ký.
- Chạy thật với PostgreSQL 17 (Docker) và profile `dev`: V1–V12 áp dụng từ DB trống; đã thử đăng ký trùng số, tải ảnh và PDF, tệp riêng tư ẩn với khách, tệp 6 MB bị 413, `PATCH /users/me` với tiếng Việt và ảnh đại diện, báo cáo, Swagger, và 429 khi đăng nhập dồn dập.

## Còn lại

- UNIQUE cho `users.phone` ở DB: cần xem dữ liệu trên EC2 có trùng không rồi thêm migration.
- `avatarUploadId: null` chưa xóa được ảnh đại diện (null đang hiểu là giữ nguyên).
- Rate limit giữ trong bộ nhớ của một backend; nếu chạy nhiều instance cần chuyển sang bucket dùng chung (Redis).
- Test E2E bằng Playwright và deploy tự động chưa làm.
