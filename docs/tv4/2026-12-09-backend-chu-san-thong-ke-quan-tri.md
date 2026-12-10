# Backend chủ sân, thống kê hoa hồng và quản trị

**Ngày:** 09/12/2026 · **Người làm:** TV4 · **Nhánh:** `feature/tv4-venue-stats-admin` (tách từ `main` tại `9df2ca1`) · **Phạm vi:** `venue`, `stats`, `admin` theo [use-case-api.md](../use-case-api.md)

## Tóm tắt

Backend đã hoàn thiện các module của TV4 và đồng bộ đầy đủ với các PR đã merge lên `main` (`V1`–`V9`, `Role.MEMBER` Q03, VNPAY sandbox, booking hold & reviews):

- **Quản lý cụm sân & vận hành (`venue`):** thông tin cụm sân, tài khoản nhận tiền, quản lý sân con (tạo/cập nhật/ẩn), giờ mở cửa theo thứ, bảng giá Q10 (`DEFAULT`/`WEEKDAY`/`HOLIDAY`), lịch khóa sân chống trùng đơn đang giữ/đã thanh toán/đã xác nhận, và danh sách đen thành viên theo cụm sân.
- **Thống kê & hoa hồng (`stats`):** thống kê doanh thu/đơn/lấp đầy theo `DAY`/`MONTH`/`YEAR`, chi tiết hoa hồng theo tháng, danh sách sao kê hoa hồng và gửi xác nhận chuyển khoản hoa hồng (idempotent theo trạng thái sao kê).
- **Quản trị hệ thống (`admin`):** xem danh sách & chi tiết hồ sơ đăng ký chủ sân, duyệt/từ chối hồ sơ (tự cấp quyền `OWNER` và tạo cụm sân + tài khoản nhận tiền khi duyệt), tìm kiếm/lọc người dùng, khóa/mở khóa tài khoản (chặn tự khóa chính mình hoặc khóa tài khoản `ADMIN`).

Toàn bộ **167 test backend** đều qua (`0 failures, 0 errors, 6 skipped`), bao gồm 6 integration test mới của TV4 (`VenueAndPricingIntegrationTest`, `OwnerStatsAndCommissionIntegrationTest`, `AdminManagementIntegrationTest`).

## API mới

Đường dẫn đều bắt đầu bằng `/api/v1`. Mã lỗi dùng chung theo `ApiException` (`VALIDATION_FAILED`, `RESOURCE_NOT_FOUND`, v.v.).

### 1. Quản lý cụm sân & vận hành (`OWNER`)

| Phương thức, đường dẫn | Ghi chú |
| --- | --- |
| `GET /owner/venue` | Lấy thông tin cụm sân của chủ sân hiện tại (kèm tiện ích, hình ảnh, tài khoản nhận tiền đang hoạt động) |
| `PATCH /owner/venue` | Cập nhật thông tin cụm sân, tiện ích, ảnh đại diện/thư viện |
| `PUT /owner/venue/payout-account` | Cập nhật tài khoản ngân hàng nhận tiền của cụm sân (tự tắt bản ghi cũ, bật bản ghi mới) |
| `GET /owner/venue/courts` | Danh sách sân thuộc cụm sân (phân trang, lọc) |
| `POST /owner/venue/courts` | Tạo sân mới; trùng tên trong cùng cụm sân → 409 `COURT_NAME_EXISTS` |
| `PATCH /owner/courts/{courtId}` | Cập nhật tên, môn thể thao, trạng thái ẩn/hiện (`isHidden`); sân của chủ khác → 404 |
| `PUT /owner/courts/{courtId}/opening-hours` | Cấu hình khung giờ mở cửa theo thứ trong tuần (1–7) |
| `GET /owner/courts/{courtId}/price-rules` | Danh sách quy tắc giá của sân |
| `POST /owner/courts/{courtId}/price-rules` | Tạo quy tắc giá Q10 (`DEFAULT`/`WEEKDAY`/`HOLIDAY`); trùng khung giờ cùng loại → 409 `PRICE_RULE_CONFLICT` |
| `PATCH /owner/price-rules/{ruleId}` | Cập nhật quy tắc giá; kiểm tra trùng khung giờ |
| `DELETE /owner/price-rules/{ruleId}` | Xóa quy tắc giá |
| `GET /owner/courts/{courtId}/blocks` | Danh sách lịch khóa sân |
| `POST /owner/courts/{courtId}/blocks` | Khóa sân theo khoảng thời gian; trùng đơn `HOLD`/`PAYMENT_GRACE`/`PAID`/`CONFIRMED` → 409 `BLOCK_CONFLICTS_BOOKING` |
| `DELETE /owner/blocks/{blockId}` | Gỡ lịch khóa sân |
| `GET /owner/blacklist-entries` | Danh sách thành viên bị chặn tại cụm sân |
| `POST /owner/blacklist-entries` | Thêm thành viên vào danh sách đen (theo `memberAccountId` hoặc `accountCode`, kèm đơn liên quan và khoản nợ); đã bị chặn → 409 `BLACKLIST_ENTRY_EXISTS` |
| `DELETE /owner/blacklist-entries/{entryId}` | Gỡ chặn (`unblocked_at = now`) |

### 2. Thống kê & hoa hồng (`OWNER`)

| Phương thức, đường dẫn | Ghi chú |
| --- | --- |
| `GET /owner/statistics?granularity&from&to&courtId` | Tổng hợp doanh thu thực thu (từ `owner_receipts`), số đơn và chuỗi điểm theo `DAY`/`MONTH`/`YEAR` |
| `GET /owner/commissions?month` | Bảng chi tiết hoa hồng theo tháng (`YYYY-MM`) |
| `GET /owner/commission-statements?page&size` | Danh sách sao kê hoa hồng của cụm sân |
| `POST /owner/commission-statements/{statementId}/remittances` | Gửi thông tin chuyển khoản hoa hồng cho sao kê ở trạng thái `ISSUED`; trạng thái khác → 409 `STATEMENT_INVALID_STATE` |

### 3. Quản trị (`ADMIN`)

| Phương thức, đường dẫn | Ghi chú |
| --- | --- |
| `GET /admin/owner-applications?status&page&size` | Danh sách hồ sơ đăng ký chủ sân |
| `GET /admin/owner-applications/{id}` | Chi tiết hồ sơ kèm tài liệu đính kèm |
| `POST /admin/owner-applications/{id}/decisions` | Duyệt (`APPROVE`) hoặc từ chối (`REJECT`, bắt buộc lý do). Duyệt thành công sẽ cấp `Role.OWNER` và khởi tạo cụm sân + tài khoản nhận tiền |
| `GET /admin/users?q&role&status&page&size` | Tìm kiếm/lọc tài khoản người dùng (hỗ trợ `MEMBER`, `OWNER`, `ADMIN`) |
| `POST /admin/users/{id}/locks` | Khóa tài khoản kèm lý do; từ chối tự khóa chính mình hoặc khóa `ADMIN` |
| `DELETE /admin/users/{id}/locks` | Mở khóa tài khoản |

## Thay đổi cơ sở dữ liệu

- `V11__create_tv4_venue_stats_admin.sql` (đổi từ `V10` sang `V11` để không trùng `V10__payment_review_refunds.sql` của TV3):
  - Bổ sung `account_code`, `lock_reason`, `locked_at` cho bảng `users`.
  - Tạo mới các bảng: `files`, `venue_payout_accounts`, `amenities`, `venue_amenities`, `venue_media`, `court_price_rule_days`, `owner_applications`, `owner_application_sports`, `owner_application_documents`, `commission_statements`, `commission_lines`, `commission_remittances`.
  - Bổ sung cột Q10 (`kind`, `holiday_date`, `start_minute`, `end_minute`, `price_per_hour`, `created_at`, `updated_at`) vào `court_price_rules` và cột `related_booking_id`, `related_booking_code`, `debt_amount` vào `blacklist_entries` (hai bảng này đã được TV2 tạo ở `V6`).
- `db/vendor/postgresql/V11_1__protect_tv4_constraints.sql`: chỉ chạy trên PostgreSQL; bổ sung partial unique index bảo vệ 1 tài khoản nhận tiền active/cụm sân và 1 bản ghi blacklist active/cặp `(venue_id, member_account_id)`.

## Sửa vào phần dùng chung / của thành viên khác

Mọi thay đổi vào file hiện có đều theo hướng **chỉ bổ sung (additive)**, không đổi hành vi cũ:

| File | Chủ | Sửa gì |
| --- | --- | --- |
| `user/entity/User.java`, `user/repository/UserRepository.java`, `user/service/UserAccountService.java` | TV5 | Bổ sung `accountCode`, `lockReason`, `lockedAt`, `search(...)`, `grantRole(...)`, `lockAccount(...)`, `unlockAccount(...)` |
| `venue/entity/Court.java`, `venue/repository/CourtRepository.java` | TV2 | Bổ sung `isHidden`, `update(...)` và các truy vấn phân trang/chống trùng tên theo cụm sân |
| `booking/BookingMigrationCompatibilityTest.java` | TV2 | Giới hạn tập migration giả lập `main` trước merge TV2 ở `majorVersion <= 9` để không chạy `V10`/`V11` trước khi `V6` tồn tại |

> **Lưu ý về `PricingService`:** Service quản lý bảng giá Q10 của TV4 được đặt tên là `PriceRuleService` để không xung đột với `PricingService` tính giá đặt sân của TV2. Khi lưu `CourtPriceRule`, TV4 đồng bộ ghi cả cột của TV2 (`from_time`, `to_time`, `price_per_30min`, `is_active`) và cột Q10 (`kind`, `start_minute`, `end_minute`, `price_per_hour`).

## Kiểm thử

```powershell
Set-Location backend
.\mvnw.cmd test
```

Kết quả trên nhánh `feature/tv4-venue-stats-admin`: `Tests run: 167, Failures: 0, Errors: 0, Skipped: 6` — **BUILD SUCCESS**.
