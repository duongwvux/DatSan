# Đổi vai trò PLAYER → MEMBER và thêm trường đăng ký theo Q03

**Ngày:** 08/12/2026 · **Nhánh:** `tv5-feature/member-register-q03` · **Căn cứ:** Q02, Q03, Q20 trong [use-case-api.md](../use-case-api.md)

## Đã làm

- **Vai trò (Q02):** enum `Role` còn `MEMBER, OWNER, ADMIN`. Tài khoản đăng ký bằng email hay Google đều nhận `MEMBER`. Quyền được nạp lại từ DB ở mỗi request, nên access token cấp trước khi deploy vẫn dùng được.
- **Đăng ký (Q03):** `POST /auth/register` bắt buộc thêm `gender` (`MALE`/`FEMALE`/`OTHER`), `dateOfBirth` (`YYYY-MM-DD`) và `contactAddress` (tối đa 255 ký tự, được trim). Ngày sinh phải từ năm 1900 và đủ 10 tuổi theo ngày Việt Nam, giống `dateOfBirthSchema` ở frontend. Ngày sinh sai trả lỗi trường `dateOfBirth` với mã `INVALID_DATE`; thiếu trường trả `REQUIRED`.
- **`GET /users/me`:** trả thêm `phone` (Q20 có nhưng trước đây thiếu), `gender`, `dateOfBirth`, `contactAddress`, để form sửa hồ sơ điền sẵn. Tài khoản Google chưa bổ sung thì ba trường này là `null`.
- **Migration `V9__member_role_and_profile_fields.sql`:** đổi dữ liệu `user_roles` từ `PLAYER` sang `MEMBER`, thay ràng buộc `ck_user_roles_role`, thêm ba cột có thể để trống vào `users` (tài khoản cũ không có dữ liệu này).
- Frontend không phải sửa: form đăng ký và mock đã gửi đúng ba trường và dùng `MEMBER` từ bản v3.

## Ảnh hưởng tới người khác

- **TV2:** sau khi merge `main` vào `feature/tv2-booking-hold`, cần đổi:
  - `Role.PLAYER` → `Role.MEMBER` trong `MemberBookingService`;
  - `'PLAYER'` → `'MEMBER'` trong `BookingIntegrityTest`, `BookingValidationApiTest`, `MemberBookingApiTest`, `OwnerBookingApiTest` (ràng buộc mới không nhận `PLAYER`).
  
  Ngoài ra, `main` đã có V8 (TV1) và V9 (TV5). **Cập nhật sau khi ghép TV2 ngày 08/12:** giữ số V6/V7 để tương thích các DB đã áp dụng migration TV2; cấu hình `spring.flyway.out-of-order=true` cho phép bổ sung V6/V7 vào DB đã chạy V8/V9. Có `BookingMigrationCompatibilityTest` kiểm tra trường hợp này và việc khởi động lại không chạy lại migration đã áp dụng. Không đổi số thành V10/V11.
- **TV1, TV3:** `SearchFixture` và các test payment, notification đã đổi `'PLAYER'` thành `'MEMBER'` ngay trong nhánh này.
- **Dữ liệu demo:** `backend/demo/week2-courts.sql` đã đổi sang `MEMBER`.

## Còn lại của Q03 và Q20

- `accountCode` do hệ thống sinh: chưa có cột và chưa trả trong `/users/me`.
- Số điện thoại là duy nhất: chưa có ràng buộc UNIQUE. Cần kiểm tra dữ liệu trùng trên server trước khi thêm.
- `PATCH /users/me` để sửa ba trường này dùng lại `User.changePersonalInfo` và `DateOfBirthPolicy`.
- Body có `gender` không thuộc enum, hoặc ngày sai định dạng, đang trả `INVALID_JSON` chung, chưa chỉ ra trường lỗi.
