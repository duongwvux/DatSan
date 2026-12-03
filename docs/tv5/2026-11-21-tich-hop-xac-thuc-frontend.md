# Tích hợp xác thực (auth) vào frontend

**Ngày:** 21/11/2026 · **Người làm:** TV5 · **Nhánh:** `tv5` · **Chức năng:** F01, F02, F03, F04 (phần đổi mật khẩu)

## Tóm tắt

Frontend đã nối đủ các API auth mà backend đang có: đăng ký, xác thực email, đăng nhập bằng email/mật khẩu và Google, khôi phục phiên khi tải lại trang, đăng xuất, quên/đặt lại mật khẩu và đổi mật khẩu. Hai trang giữ chỗ cũ (`/register`, `/me`) đã thay bằng trang thật. Mock API (MSW) có handler cho mọi endpoint auth, nên làm giao diện không cần chạy backend.

Thiết kế tổng thể vẫn theo [thiet-ke-xac-thuc-jwt-google.md](../thiet-ke-xac-thuc-jwt-google.md). Tài liệu này mô tả phần frontend làm theo thiết kế đó như thế nào, các chỗ phải quyết định thêm, và những gì còn dở.

## Cách chạy và thử

### Dùng mock (mặc định, không cần backend)

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173
```

| Muốn thử | Làm gì |
| --- | --- |
| Đăng nhập | `demo@datsan.vn` / `password` |
| Đăng nhập sai bị khóa tạm | Nhập sai 5 lần: lần thứ 5 báo khóa 15 phút (giống backend) |
| Đăng ký email đã có | Đăng ký với `taken@datsan.vn` hoặc `demo@datsan.vn` |
| Đăng ký thành công | Email bất kỳ khác; link xác thực in ra console trình duyệt |
| Link xác thực email | Mở `/verify-email#token=mock-valid` (thành công) hoặc `#token=mock-expired` (hết hạn) |
| Quên mật khẩu | `/forgot-password`, link in ra console |
| Đặt lại mật khẩu | Mở `/reset-password#token=mock-valid`; token khác để thử link hết hạn |
| Đổi mật khẩu | Đăng nhập, vào `/me`. Mật khẩu hiện tại là `password` (hoặc mật khẩu vừa đổi) |
| Lỗi đăng nhập Google | Mở `/login?error=OAUTH2_ACCOUNT_LINK_REQUIRED` (các mã khác ở bảng lỗi bên dưới) |

Mock giữ trạng thái "đã đăng nhập" và mật khẩu đã đổi trong `sessionStorage` của tab, đóng tab là về lại ban đầu. Nút Google bị ẩn khi dùng mock vì MSW không chặn được điều hướng cả trang sang Google.

### Gọi backend thật

Tạo `frontend/.env.development.local`:

```bash
VITE_ENABLE_MOCKS=false
VITE_BACKEND_URL=http://localhost:8080
```

Chạy backend với profile `dev` (cookie không cần HTTPS khi chạy ở máy). Thêm profile `google` cùng `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` nếu muốn thử Google; redirect URI khai báo ở Google Console là `http://localhost:5173/login/oauth2/code/google`. Khi chưa có dịch vụ email, backend in link xác thực và link đặt lại mật khẩu ra log với tiền tố `[DEV MAIL]`.

Vite proxy chuyển `/api`, `/oauth2`, `/login/oauth2` sang backend, nên frontend và backend cùng origin `http://localhost:5173`. Nhờ vậy cookie refresh (`SameSite=Lax`, `Path=/api/v1/auth`) và kiểm tra Origin của backend chạy đúng mà không cần CORS.

## Trang và đường dẫn

| Đường dẫn | Trang | Ghi chú |
| --- | --- | --- |
| `/login` | Đăng nhập | Đọc `?error=` do backend gắn khi Google thất bại. Đã đăng nhập thì chuyển về trang trước đó |
| `/register` | Đăng ký | Thành công thì hiện màn "Kiểm tra email" kèm nút gửi lại |
| `/verify-email#token=…` | Xác thực email | Link trong email do backend tạo |
| `/forgot-password` | Quên mật khẩu | Luôn báo trung tính, không cho biết email có tồn tại không |
| `/reset-password#token=…` | Đặt mật khẩu mới | Mở trang không tiêu thụ token, chỉ khi gửi form |
| `/auth/callback` | Sau khi Google thành công | Chỉ chờ phiên được khôi phục rồi chuyển trang |
| `/me` | Hồ sơ | Thông tin tài khoản, gửi lại email xác thực, đổi mật khẩu. Cần đăng nhập |

Các trang auth (trừ `/me`) dùng chung khung `AuthLayout`: form bên trái, ảnh sân bên phải ở màn hình lớn. Đường dẫn đều khai báo trong `shared/config/routes.ts`.

## Các luồng

### Đăng nhập và khôi phục phiên

```mermaid
sequenceDiagram
    participant U as Trình duyệt
    participant F as Frontend
    participant B as Backend
    U->>F: Gửi form đăng nhập
    F->>B: POST /auth/login
    B-->>F: accessToken + Set-Cookie datsan_refresh, XSRF-TOKEN
    F->>B: GET /users/me (Bearer)
    B-->>F: CurrentUser
    F->>F: Lưu token và User trong bộ nhớ, báo các tab khác
    Note over U,B: Tải lại trang
    F->>B: GET /auth/csrf (chỉ khi chưa có cookie XSRF-TOKEN)
    F->>B: POST /auth/refresh (cookie + X-XSRF-TOKEN)
    B-->>F: accessToken mới + cookie refresh đã xoay
    F->>B: GET /users/me
```

- Access token chỉ nằm trong bộ nhớ của tab (`shared/api/access-token.ts`), không ghi `localStorage`. Cookie refresh là HttpOnly nên JavaScript không đọc được.
- Request nào bị 401 thì frontend gọi refresh một lần rồi gửi lại request đó. Không bao giờ tự refresh cho các API `/auth/*`, vì ở đó 401 là lỗi nghiệp vụ (sai mật khẩu, link hết hạn).
- Bị 403 `ACCOUNT_LOCKED` hoặc refresh bị từ chối khi đang dùng thì frontend xóa phiên phía client, báo "Phiên đăng nhập đã hết hạn" và `RequireAuth` đưa về trang đăng nhập.

### Đăng nhập Google

```mermaid
sequenceDiagram
    participant F as Frontend
    participant B as Backend
    participant G as Google
    F->>F: Lưu trang cần quay lại vào sessionStorage
    F->>B: Điều hướng cả trang tới /oauth2/authorization/google
    B->>G: Redirect (state, nonce, PKCE)
    G-->>B: /login/oauth2/code/google
    alt Thành công
        B-->>F: Set-Cookie refresh + redirect /auth/callback
        F->>B: POST /auth/refresh (do SessionBootstrap gọi khi tải trang)
        F->>F: /auth/callback thấy đã đăng nhập, chuyển về trang đã lưu
    else Thất bại
        B-->>F: redirect /login?error=MÃ_LỖI
        F->>F: Trang đăng nhập hiện thông báo theo mã
    end
```

Trang `/auth/callback` không tự gọi `/auth/refresh`. Khi trình duyệt quay về từ Google, cả ứng dụng tải lại và `SessionBootstrap` đã refresh rồi. Nếu callback gọi thêm một lần, backend sẽ thấy cùng một refresh token bị dùng hai lần và thu hồi cả phiên (thiết kế mục 7).

### Đăng ký và xác thực email

1. `POST /auth/register` → 201, chưa có phiên. Trang hiện "Kiểm tra email" với nút gửi lại.
2. Nút gửi lại gọi `POST /auth/email-verification-requests` và khóa 60 giây, khớp `resend-cooldown` của backend.
3. Người dùng mở link `/verify-email#token=…`. Trang đọc token trong fragment, xóa nó khỏi thanh địa chỉ rồi gọi `POST /auth/email-verifications`.
4. Nếu đang đăng nhập ở tab đó, frontend tải lại `/users/me` để cập nhật `emailVerified`.

Backend cho phép tài khoản chưa xác thực email đăng nhập. Trang hồ sơ hiện mục "Xác thực email" kèm nút gửi lại khi `emailVerified = false`.

### Quên và đặt lại mật khẩu

`/forgot-password` gọi `POST /auth/password-reset-requests` (luôn 202) rồi hiện thông báo trung tính. Link `/reset-password#token=…` mở form mật khẩu mới; `POST /auth/password-resets` thành công thì backend thu hồi mọi phiên của tài khoản. Nếu trình duyệt đó đang đăng nhập, frontend cũng xóa phiên phía client và báo các tab khác.

### Đổi mật khẩu

Ở `/me`, `POST /users/me/password-changes`. Thành công (204) thì backend thu hồi mọi phiên kể cả phiên hiện tại và xóa cookie. Frontend xóa phiên, hiện toast "Đã đổi mật khẩu…", và `RequireAuth` đưa người dùng về `/login`. Sai mật khẩu hiện tại thì backend trả `VALIDATION_FAILED` với field `currentPassword`, lỗi hiện ngay dưới ô đó.

### Đăng xuất

`useLogout` xóa phiên phía client trước khi gọi mạng, để một refresh đang chạy dở không đăng nhập lại người dùng. Sau đó nó gọi `POST /auth/logout` (cookie + CSRF) và báo các tab khác. Nếu request lỗi mạng, cookie HttpOnly có thể vẫn còn, nên frontend hiện toast "Chưa đăng xuất hẳn được…" kèm nút **Thử lại** chứ không báo là đã xong.

## Quyết định kỹ thuật

| Vấn đề | Cách làm | Vì sao |
| --- | --- | --- |
| CSRF cho `/auth/refresh`, `/auth/logout` | `cookieAuthPost()` đọc cookie `XSRF-TOKEN`, gửi lại qua header `X-XSRF-TOKEN`. Không có cookie thì gọi `GET /auth/csrf`. Bị 403 `CSRF_INVALID` thì lấy token mới và thử lại đúng một lần | Backend chặn CSRF ở filter, trước khi đụng tới refresh token, nên thử lại không làm tiêu thụ token hai lần. Không dựa vào XSRF tự động của Axios vì nó chỉ chạy khi cùng origin |
| Nhiều request 401 cùng lúc | Gộp thành một lần refresh trong tab (`refreshPromise`) | Tránh gửi cùng một cookie nhiều lần |
| Nhiều tab cùng refresh | Khóa `navigator.locks` tên `datsan:auth-refresh`. Trình duyệt không hỗ trợ thì bỏ qua khóa | Cookie dùng chung giữa các tab. Tab sau chờ tab trước xoay xong rồi mới dùng cookie mới |
| Refresh lỗi mạng hoặc 5xx | Không coi là đã đăng xuất, không tự thử lại. Khi tải trang thì hiện toast "Không kết nối được máy chủ" có nút Thử lại | Thiết kế mục 7: gửi lại refresh mà response trước bị mất sẽ bị coi là dùng lại token |
| Đăng xuất trong lúc refresh đang chạy | `accessTokenStore.revoke()` tăng số `generation`; kết quả refresh hoặc khôi phục phiên bắt đầu trước đó bị bỏ | Không đăng nhập lại người vừa đăng xuất |
| Đồng bộ giữa các tab | `BroadcastChannel('datsan:session')` với hai sự kiện `login`, `logout` | Access token và User nằm trong bộ nhớ từng tab |
| Token trong link email | Đọc từ fragment `#token=` rồi xóa khỏi URL bằng `navigate(…, { replace: true })` | Fragment không gửi lên server và không lọt vào Referer. Xóa để không nằm lại trong lịch sử trình duyệt |
| Gửi token xác thực email đúng một lần | `useQuery` với `retry: false`, `staleTime: Infinity` thay vì `useMutation` trong `useEffect` | StrictMode chạy effect hai lần ở môi trường dev; lần thứ hai sẽ báo link đã dùng |
| Quay lại đúng trang sau Google | Lưu đường dẫn vào `sessionStorage`, chỉ nhận đường dẫn nội bộ (`safeRedirectPath`) | Điều hướng cả trang làm mất `location.state`. Kiểm tra để tránh open redirect kiểu `//evil.example` |
| Kiểm tra form | zod khớp quy tắc backend: mật khẩu tối thiểu 8 ký tự và tối đa 72 byte UTF-8, không trim; số di động VN như `PhoneNormalizer` | Báo lỗi sớm. Backend vẫn là nơi kiểm tra cuối; lỗi field của backend được gắn vào đúng ô (`applyServerFieldErrors`) |
| Nút Google | Biến `VITE_ENABLE_GOOGLE_LOGIN`; mặc định tắt khi dùng mock, bật khi gọi backend thật | Backend chỉ có Google khi chạy profile `google` |

## Mã lỗi và thông báo

Frontend rẽ nhánh theo `code`, không theo `message` (use-case-api.md mục 8).

| Tình huống | HTTP / mã | Frontend hiện |
| --- | --- | --- |
| Sai email hoặc mật khẩu | 401 `INVALID_CREDENTIALS` | "Email hoặc mật khẩu không đúng." |
| Sai quá 5 lần | 429 `LOGIN_TEMPORARILY_LOCKED` + `Retry-After` | "…thử lại sau N phút", N tính từ `Retry-After` |
| Email đã có tài khoản | 409 `EMAIL_ALREADY_EXISTS` | Lỗi dưới ô email: "Email này đã có tài khoản. Hãy đăng nhập." |
| Dữ liệu không hợp lệ | 400 `VALIDATION_FAILED` + `errors[]` | Lỗi dưới đúng ô; field lạ gom vào lỗi chung của form |
| Link xác thực email hỏng | 400 `EMAIL_VERIFICATION_TOKEN_INVALID` | "Link không còn dùng được" + cách nhận link mới |
| Link đặt lại mật khẩu hỏng | 400 `PASSWORD_RESET_TOKEN_INVALID` | "Link không còn dùng được" + nút gửi link mới |
| Phiên hết hạn khi đang dùng | 401 rồi refresh bị từ chối | Toast "Phiên đăng nhập đã hết hạn…", về trang đăng nhập |
| Tài khoản bị khóa khi đang dùng | 403 `ACCOUNT_LOCKED` | Như trên |
| Google: người dùng hủy | `?error=OAUTH2_CANCELLED` | "Bạn đã hủy đăng nhập bằng Google." |
| Google: lỗi chung | `?error=OAUTH2_LOGIN_FAILED` | "Không đăng nhập được bằng Google…" |
| Google: email chưa xác minh | `?error=OAUTH2_EMAIL_NOT_VERIFIED` | Gợi ý đăng ký bằng email và mật khẩu |
| Google: email đã có tài khoản DatSan | `?error=OAUTH2_ACCOUNT_LINK_REQUIRED` | Gợi ý đăng nhập bằng email và mật khẩu |
| Google: tài khoản bị khóa | `?error=ACCOUNT_LOCKED` | "Tài khoản của bạn đang bị khóa…" |
| Mã `?error=` không có trong danh sách | | Dùng thông báo lỗi chung, không in mã ra giao diện |

## Ảnh hưởng tới phần của bạn

- **Lấy người dùng hiện tại:** `useCurrentUser()`, `useHasRole('OWNER')`, `useSessionStatus()` từ `@/entities/session`. `status` là `'unknown'` cho tới khi khôi phục phiên xong.
- **Trang cần đăng nhập:** đặt route dưới `RequireAuth` trong `app/routes/router.tsx`, thêm `roles={['OWNER']}` nếu cần. Đây chỉ là trải nghiệm; API của bạn vẫn phải kiểm tra quyền ở backend.
- **Gọi API:** tiếp tục dùng `http` từ `@/shared/api`. Bearer token, refresh khi 401 và xử lý phiên hết hạn đã có sẵn. Không tự gọi `/auth/refresh` hay `/auth/logout`.
- **Sau khi quyền người dùng đổi** (ví dụ TV4 duyệt chủ sân): gọi `sessionApi.getMe()` rồi `useSessionStore.getState().setUser(user)` để header và route guard cập nhật.
- **Đăng xuất từ chỗ khác:** dùng `useLogout()` từ `@/features/auth/logout`.
- **Mock của bạn:** để handler riêng trong `frontend/mocks/handlers/` rồi gộp ở `frontend/mocks/handlers.ts` (cập nhật 03/12 sau khi gộp với frontend v3).
- **TV1:** `pages/login` không còn tự vẽ khung chia đôi, phần đó đã chuyển sang `app/layouts/auth-layout.tsx`. Header không đổi.

## Chỗ lệch với tài liệu chung

- `use-case-api.md` Q18 ghi backend chuyển về `/oauth2/callback` sau khi Google thành công. Backend thực tế dùng `/auth/callback` (`datsan.auth.oauth2.success-path`), khớp `thiet-ke-xac-thuc-jwt-google.md`. Frontend làm theo backend. **Cần sửa Q18** cho thống nhất.
- Thiết kế mục 8 ghi "bootstrap lấy CSRF trước refresh". Frontend chỉ gọi `GET /auth/csrf` khi chưa có cookie `XSRF-TOKEN`, vì backend đã đặt cookie này lúc đăng nhập (hạn dài hơn phiên 1 ngày). Kết quả an toàn như nhau nhưng bớt một request mỗi lần tải trang.

## Sửa thêm ngoài phạm vi auth

- **Mock API không chạy được với ai cả.** `public/mockServiceWorker.js` được sinh từ MSW 2.15 trong khi dự án cài MSW 3, nên service worker cũ không chặn request; mọi request đi qua proxy tới backend và trả 502 khi backend tắt. Đã sinh lại bằng `npx msw init public`. Ai đã mở app trước đó cần đóng hết tab `localhost:5173` (hoặc gỡ service worker trong DevTools → Application) để trình duyệt nhận worker mới.
- **Lỗi cũ ở form đăng nhập:** `signIn(accessToken, await sessionApi.getMe())` gọi `/users/me` trước khi token được lưu, nên lần nào cũng bị 401 rồi phải refresh thêm một vòng mới chạy được. Đã sửa: lưu token trước, rồi mới gọi `/users/me`.

## Kiểm tra đã chạy

- `npm run typecheck`, `npm run lint` (0 cảnh báo), `npm run lint:fsd`, `npm run test:run` (44 test), `npm run build` đều qua.
- Test mới:
  - `shared/api/__tests__/cookie-auth.test.ts`: CSRF từ cookie và từ `/auth/csrf`, thử lại khi `CSRF_INVALID`, gộp refresh đồng thời, 401 trả `null`, 5xx giữ phiên, bỏ kết quả khi đã đăng xuất.
  - `shared/lib/__tests__/navigation.test.ts`, `password.test.ts`; `features/auth/register/model/__tests__/register-schema.test.ts`; `features/auth/login/lib/__tests__/error-messages.test.ts`.
  - `features/auth/change-password/ui/__tests__/change-password-form.test.tsx`: lỗi backend gắn vào đúng ô, thành công thì xóa phiên.
- Thử trên Chrome với mock: đăng ký (email trùng và thành công), xác thực email (link đúng và hết hạn), đăng nhập sai và đúng, khôi phục phiên khi tải lại (đúng một lần refresh, kể cả StrictMode), đổi mật khẩu (sai và đúng → toast, về đăng nhập), đặt lại mật khẩu bằng link (token biến khỏi URL), thông báo lỗi Google trên `/login`.
- **Chưa thử trên trình duyệt:** đăng xuất từ menu header (công cụ tự động không mở được menu thả xuống; phần gọi API và CSRF đã có test), đồng bộ giữa hai tab, và mọi luồng với backend thật hoặc Google thật.

## Còn dở dang

- **Chạy với backend thật** (Postgres + profile `dev`) và Google thật. Đây là việc tiếp theo; cần kiểm tra cookie, Origin và CSRF qua Vite proxy.
- **Tài khoản chỉ đăng nhập bằng Google** chưa có mật khẩu, nên form đổi mật khẩu sẽ báo sai mật khẩu hiện tại. `/users/me` chưa cho biết tài khoản có mật khẩu hay không. Cần thêm trường (ví dụ `hasPassword`) để ẩn form này, hoặc làm tính năng "đặt mật khẩu" riêng (thiết kế mục 9).
- **Sửa hồ sơ (F04)**: ảnh đại diện, số điện thoại, khu vực, môn chơi, trình độ. Chờ API `PATCH /users/me`.
- **Đăng ký làm chủ sân (F05)**: chưa làm.
- **Chặn đặt sân khi chưa xác thực email**: backend booking cần trả `403 EMAIL_NOT_VERIFIED`. Frontend (TV2) nên dẫn người dùng tới `/me` để gửi lại email.
- **Bổ sung số điện thoại sau khi đăng nhập Google**: thiết kế mục 6 đề xuất, chưa có API.
- `@testing-library/jest-dom` chưa đăng ký matcher được với Vitest 5 (`toBeInTheDocument` báo "Invalid Chai property"). Test mới tạm dùng `findByText`, vốn tự báo lỗi khi không thấy phần tử. Cần sửa `shared/config/test-setup.ts` cho cả nhóm.

## File đã sửa

**Mới**

- `app/layouts/auth-layout.tsx`, `app/mocks/auth-handlers.ts`
- `shared/api/cookie-auth.ts`; `shared/lib/navigation.ts`, `password.ts`, `form-errors.ts`
- `entities/session/model/session-sync.ts`
- `features/auth/login/`: `lib/error-messages.ts`, `model/post-login-redirect.ts`, `ui/google-login-button.tsx`
- `features/auth/register/`, `features/auth/verify-email/`, `features/auth/reset-password/`, `features/auth/change-password/`
- `pages/register/`, `pages/verify-email/`, `pages/forgot-password/`, `pages/reset-password/`, `pages/auth-callback/`, `pages/profile/`
- Test: `shared/api/__tests__/cookie-auth.test.ts`, `shared/lib/__tests__/{navigation,password}.test.ts`, `features/auth/register/model/__tests__/register-schema.test.ts`, `features/auth/login/lib/__tests__/error-messages.test.ts`, `features/auth/change-password/ui/__tests__/change-password-form.test.tsx`

**Sửa**

- `shared/api/http.ts` (refresh chuyển sang `cookie-auth.ts`, thêm `onSessionExpired`, xử lý `ACCOUNT_LOCKED`), `access-token.ts` (`revoke`, `generation`), `index.ts`
- `shared/config/routes.ts` (thêm route auth), `env.ts` (`googleLoginEnabled`), `vite-env.d.ts`
- `entities/session/`: `session-api.ts` (logout có CSRF, `restore` dùng chung), `session-store.ts` (`useSessionStatus`, `applyRestoredSession`), `index.ts`
- `features/auth/login/ui/login-form.tsx`, `features/auth/logout/model/use-logout.ts`
- `pages/login/ui/login-page.tsx`, `pages/placeholders/ui/placeholder-pages.tsx` (bỏ `RegisterPage`, `ProfilePage`)
- `app/entrypoint/session-bootstrap.tsx`, `app/routes/router.tsx`, `app/mocks/handlers.ts`
- `public/mockServiceWorker.js` (sinh lại cho MSW 3), `.env.development`, `.env.example`, `frontend/README.md`
