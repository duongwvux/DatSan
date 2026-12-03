# Chạy auth với backend và PostgreSQL thật

**Ngày:** 01/12/2026 · **Người làm:** TV5 · **Nhánh:** `tv5` · **Chức năng:** F01, F02, F03, F04 (đổi mật khẩu)

## Tóm tắt

Lần đầu chạy frontend với backend thật trên PostgreSQL 17 (trước đây frontend chỉ chạy với mock, backend chỉ chạy test trên H2). Mọi luồng auth đều chạy được qua Vite proxy. Lần chạy này lộ ra bốn lỗi mà test không bắt được, và cả bốn đã được sửa. Ngoài ra có thêm API `GET /users/me/sign-in-methods` để trang hồ sơ ẩn form đổi mật khẩu với tài khoản chỉ đăng nhập bằng Google.

## Cách chạy

### 1. Database

Bật Docker Desktop, rồi ở thư mục gốc:

```bash
docker compose up -d db
```

PostgreSQL 17 chạy ở `localhost:5432`, database, user và mật khẩu đều là `datsan`. Dữ liệu nằm trong volume `datsan-db`, nên tắt container vẫn còn. Muốn xóa sạch để Flyway tạo lại schema thì chạy `docker compose down -v`.

Muốn xem bảng bằng công cụ GUI (DBeaver, pgAdmin, extension của VS Code) thì kết nối tới `localhost:5432` với các thông tin trên. Hoặc dùng dòng lệnh: `docker exec -it datsan-db-1 psql -U datsan -d datsan`.

### 2. Backend

Có hai cách:

| Cách | Lệnh | Khi nào dùng |
| --- | --- | --- |
| Chạy trên máy (Java 21) | `cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` | Đang sửa backend, cần khởi động lại nhanh |
| Chạy trong Docker | `docker compose up -d --build` (cả `db` và `backend`) | Chỉ làm frontend, không cần đụng tới Java |

Cả hai đều phục vụ ở `http://localhost:8080`. Profile `dev` cho phép cookie chạy trên HTTP. Flyway tự tạo bảng ở lần chạy đầu tiên. Email chưa gửi thật: link xác thực và link đặt lại mật khẩu được in ra log với tiền tố `[DEV MAIL]` (Docker: `docker compose logs -f backend`).

### 3. Frontend

Tạo `frontend/.env.development.local` (file này không được commit):

```bash
VITE_ENABLE_MOCKS=false
VITE_BACKEND_URL=http://localhost:8080
VITE_ENABLE_GOOGLE_LOGIN=false   # bật khi backend chạy thêm profile google
```

Sau đó chạy `npm run dev` và mở `http://localhost:5173`. Vite proxy chuyển `/api`, `/oauth2`, `/login/oauth2` và `/ws` sang backend, nên trình duyệt chỉ thấy một origin. Nhờ vậy cookie refresh và kiểm tra Origin/CSRF chạy được mà không cần cấu hình CORS. Muốn quay lại dùng mock thì xóa file này (hoặc đặt `VITE_ENABLE_MOCKS=true`).

## Đã kiểm tra với backend thật

Thử trên Chrome và bằng curl qua proxy `localhost:5173`:

- Đăng ký → link `[DEV MAIL]` → xác thực email → đăng nhập. Tên tiếng Việt lưu đúng; số điện thoại lưu dạng `+84…`.
- Tải lại trang thì phiên được khôi phục bằng đúng một lần `refresh`. Backend khởi động lại (khóa JWT tạm đổi) thì phiên vẫn được khôi phục.
- Đăng xuất từ menu header. Báo cáo lần trước chưa thử được bước này.
- Đổi mật khẩu: sai mật khẩu hiện tại trả 400, đúng thì 204, hiện toast và về trang đăng nhập.
- Quên mật khẩu → link → đặt mật khẩu mới. Token biến khỏi thanh địa chỉ ngay khi mở link.
- Refresh xoay token. Dùng lại token cũ thì cả phiên bị thu hồi. Origin lạ hoặc thiếu CSRF bị chặn 403.
- Sai mật khẩu 5 lần thì bị khóa 15 phút (429 `LOGIN_TEMPORARILY_LOCKED`).
- Tài khoản không có mật khẩu (giả lập bằng cách xóa dòng `password_credentials`): trang hồ sơ hiện "Tài khoản này đăng nhập bằng Google…" thay cho form đổi mật khẩu.

**Chưa thử:** Google thật (cần client ID), đồng bộ giữa hai tab trên trình duyệt (đã có unit test), và backend chạy bằng Docker sau các thay đổi này.

## Lỗi tìm thấy và đã sửa

| Lỗi | Nguyên nhân | Sửa |
| --- | --- | --- |
| Backend chạy trên Windows không kết nối được PostgreSQL: `invalid value for parameter "TimeZone": "Asia/Saigon"` | JVM trên Windows đặt múi giờ bằng tên cũ `Asia/Saigon`, PostgreSQL 17 không nhận tên này. Test dùng H2 nên không thấy | `BackendApplication.main` đổi sang `Asia/Ho_Chi_Minh`. Đây là cùng một múi giờ nên giờ giấc không đổi |
| Đăng nhập không đặt cookie `XSRF-TOKEN`, dù code có gọi `CsrfCookies.ensureIssued` | `ResponseEntity.header(SET_COOKIE, …)` ghi đè mọi `Set-Cookie` đã thêm trước đó trên Tomcat. MockMvc lưu cookie riêng nên test không bắt được | `AuthController` ghi cookie refresh bằng `response.addHeader`. Test kiểm tra header thô, có cả hai cookie |
| Sau mỗi lời gọi API Bearer, cookie `XSRF-TOKEN` thành rỗng, nên lần tải trang nào cũng phải gọi thêm `GET /auth/csrf` | Spring Security xóa CSRF token mỗi khi xác thực thành công (`CsrfAuthenticationStrategy`), tức mọi request Bearer. Cookie customizer lại ép `maxAge` 8 ngày cả khi xóa, nên cookie xóa thành cookie rỗng sống 8 ngày | `SecurityConfig`: tắt strategy đó (API stateless, không có phiên để chống fixation). Khi xóa token thì không đặt `maxAge`. Thêm test `bearerRequestsKeepCsrfCookie` |
| Đăng nhập xong, tab tự gọi `refresh` thêm một lần | `broadcastSession` mở một `BroadcastChannel` mới để gửi. BroadcastChannel giao tin cho mọi instance khác, kể cả instance `subscribeSession` trong chính tab đó, nên tab tự nhận sự kiện `login` của mình | `session-sync.ts` dùng một channel chung cho cả gửi và nhận. Thêm `session-sync.test.ts` |

Sửa thêm:

- **Test chập chờn** `protectedApiRejectsMissingInvalidAndExpiredTokens`: test đổi ký tự cuối của chữ ký JWT, nhưng ký tự đó có 4 bit đệm, nên đổi `A`↔`B` đôi khi vẫn ra đúng chữ ký cũ. Test giờ đổi ký tự đầu của chữ ký.
- **Mock khóa đăng nhập** khóa ở lần sai thứ 6, còn backend khóa ở lần thứ 5. Mock đã được sửa cho giống backend.

## API mới: `GET /api/v1/users/me/sign-in-methods`

```json
{ "hasPassword": false, "providers": ["GOOGLE"] }
```

Cần Bearer. Thiết kế mục 10 yêu cầu giữ nguyên DTO `/users/me`, nên thông tin này được tách thành endpoint riêng. Trang hồ sơ gọi API này qua `sessionQueries.signInMethods(userId)` (`@/entities/session`). Nếu API lỗi, trang vẫn hiện form đổi mật khẩu như trước, và backend vẫn kiểm tra mật khẩu hiện tại.

## Ảnh hưởng tới phần của người khác

- **Ai chạy backend trên Windows:** trước đây không kết nối được PostgreSQL 17 (lỗi múi giờ ở trên), giờ đã chạy được.
- **Ai viết controller trả cookie:** đừng đặt `Set-Cookie` qua `ResponseEntity.header(...)` nếu trong cùng request có chỗ khác cũng đặt cookie. Hãy dùng `HttpServletResponse.addHeader`.
- **Frontend:** không đổi cách dùng. `broadcastSession` và `subscribeSession` vẫn như cũ.

## Còn dở dang

- Thử Google thật và chạy backend bằng Docker sau các thay đổi này.
- Thêm tài khoản OWNER/ADMIN để thử với backend thật. Hiện chưa có seed hay API cấp vai trò, phải sửa bảng `user_roles` bằng tay.
- Sửa hồ sơ (`PATCH /users/me`), đăng ký làm chủ sân (F05), đặt mật khẩu cho tài khoản chỉ có Google: chưa làm.
- Dòng Q20 trong `use-case-api.md` vẫn ghi `/users/me` có `accountCode` và `phone`, lệch với thiết kế mục 10 và với backend. Cần cả nhóm chốt lại.
- 61 file frontend chưa theo Prettier (có từ trước, không thuộc lần này).

## File đã sửa

**Backend:** `BackendApplication.java`, `auth/controller/AuthController.java`, `auth/config/SecurityConfig.java`, `auth/repository/OAuthIdentityRepository.java`. Mới: `auth/controller/SignInMethodsController.java`, `auth/service/SignInMethodsService.java`, `auth/dto/SignInMethodsResponse.java`. Test: `AuthFlowIntegrationTest.java` (3 test mới hoặc sửa, 1 test hết chập chờn).

**Frontend:** `entities/session/` (`session-sync.ts`, `api/session-api.ts`, `model/types.ts`, `index.ts`, test mới `model/__tests__/session-sync.test.ts`), `pages/profile/ui/profile-page.tsx`, `app/mocks/auth-handlers.ts`.

**Tài liệu:** báo cáo này, `README.md`, dòng khóa đăng nhập trong báo cáo 21/11, endpoint mới trong `thiet-ke-xac-thuc-jwt-google.md`.

## Kiểm tra đã chạy

- Backend: `./mvnw test` cho 36 test, chạy hai lần liền đều qua.
- Frontend: `npm run typecheck`, `lint`, `lint:fsd`, `test:run` (47 test) và `build` đều qua.
