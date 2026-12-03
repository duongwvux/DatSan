# Gộp frontend auth vào cấu trúc frontend v3

**Ngày:** 03/12/2026 · **Người làm:** TV5 · **Nhánh:** `tv5-feature/auth` · **Chức năng:** F01–F04

## Tóm tắt

PR #6 của TV1 (frontend theo baseline v3) đã có sẵn các trang đăng ký, xác thực email, quên/đặt lại mật khẩu, callback Google và hồ sơ. Các trang này viết song song với phần auth của TV5. Lần gộp này giữ một bản cho mỗi luồng auth: logic lấy theo TV5 vì khớp backend, giao diện và kiểu dữ liệu theo baseline v3 của TV1. Các phần khác của TV1 giữ nguyên.

## Đã gộp thế nào

| Phần | Giữ | Bỏ |
| --- | --- | --- |
| Đăng nhập, Google | `features/auth/login` của TV5 (Google qua `GoogleLoginButton`, `postLoginRedirect`), trang login nằm trong `AuthLayout` | `login/model/login-error.ts`, `OAUTH_RETURN_KEY` (`shared/config/storage-keys.ts`). Hai mã `ACCOUNT_LOCKED`, `RATE_LIMIT_EXCEEDED` của TV1 chuyển vào `login/lib/error-messages.ts` |
| Callback Google | `pages/auth-callback`, route `/auth/callback` (khớp `datsan.auth.oauth2.success-path` của backend) | `pages/oauth-callback`, route `/oauth2/callback` |
| Đăng ký | Logic TV5 (`register/api`, `applyServerFieldErrors`, kiểm tra SĐT khớp `PhoneNormalizer`) + giao diện và các trường Q03 của TV1 (giới tính, ngày sinh, địa chỉ liên hệ) | — |
| Xác thực email | `useVerifyEmail` dạng query, token đọc từ `#token=`, `ResendVerificationButton` có đếm ngược 60 giây. `EmailVerificationBanner` của TV1 giữ lại và dùng nút này | `ResendVerification` (form nhập email) |
| Quên/đặt lại mật khẩu | `pages/forgot-password`, `pages/reset-password`, form của TV5 (đọc `#token=`, đăng xuất mọi tab sau khi đặt lại) | `pages/password-recovery` |
| Hồ sơ | Trang của TV1 (mã tài khoản, sửa hồ sơ, thẻ nộp hồ sơ chủ sân) + phần của TV5: nhắc xác thực email, ẩn đổi mật khẩu với tài khoản chỉ có Google | `features/profile/change-password` (thay bằng `features/auth/change-password`) |
| `sessionApi` | `login`, `logout`, `getMe`, `getSignInMethods`, `restore`, `updateProfile` | `register`, `verifyEmail`, `requestEmailVerification`, `requestPasswordReset`, `resetPassword`, `changePassword`: đã có API riêng trong `features/auth/*` |
| Mock | `frontend/mocks/handlers/auth.ts` của TV1, sửa theo hợp đồng backend: thêm `GET /auth/csrf` và `GET /users/me/sign-in-methods`; đăng ký trả `201 {status, email}`; link email dùng `#token=`; mã lỗi `EMAIL_VERIFICATION_TOKEN_INVALID`, `PASSWORD_RESET_TOKEN_INVALID`; đổi hoặc đặt lại mật khẩu thì thu hồi phiên | `src/app/mocks/` (`handlers.ts`, `auth-handlers.ts`) |

`public/mockServiceWorker.js` được sinh lại cho MSW 3.0.0, khớp `package.json`.

**Cho các thành viên khác:** mock mới để trong `frontend/mocks/handlers/<module>.ts` rồi gộp ở `frontend/mocks/handlers.ts`. Hướng dẫn ở báo cáo ngày 21/11 nhắc tới `src/app/mocks/` là cách cũ.

## Còn lệch giữa backend và baseline v3

Frontend đang theo baseline v3 (`docs/use-case-api.md`). Backend auth chưa theo kịp:

- **Vai trò:** backend dùng `PLAYER`, spec v3 và frontend dùng `MEMBER`. Chạy với backend thật thì `RequireAuth` và các chỗ kiểm tra `MEMBER` sẽ chặn người dùng mới. Cần đổi enum `Role`, ràng buộc `ck_user_roles_role` (migration mới) và test.
- **Đăng ký (Q03):** backend chỉ nhận `fullName, email, phone, password`. Frontend gửi thêm `gender, dateOfBirth, contactAddress`, backend bỏ qua vì Jackson không báo lỗi với trường lạ.
- **`GET /users/me` (Q20):** backend chưa trả `accountCode`, `phone`. Trang hồ sơ sẽ hiện mã tài khoản trống.
- **`PATCH /users/me`** và mã `PHONE_ALREADY_EXISTS` chưa có ở backend. Mock đã có.

## Kiểm tra

- Frontend: `tsc -b`, `oxlint`, `steiger ./src`, `vitest run` (93 test), `vite build` đều qua.
- Backend: `mvnw test` trên H2, 36 test qua.
- Chưa chạy thử giao diện trên trình duyệt sau khi gộp.
