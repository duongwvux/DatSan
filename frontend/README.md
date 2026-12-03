# DatSan — Frontend

React 19 + Vite + TypeScript, tổ chức theo **[Feature-Sliced Design (FSD)](https://fsd.how)**.

## Chạy dự án

```bash
cd frontend
npm install
npm run dev          # http://localhost:5173
```

Mặc định `.env.development` bật **mock API (MSW)** nên chạy được khi backend chưa có endpoint.
Tài khoản demo (mật khẩu đều là `password`):

| Email                   | Dùng để demo                                               |
| ----------------------- | ---------------------------------------------------------- |
| `demo@datsan.vn`        | Đủ vai trò MEMBER, OWNER, ADMIN; là chủ "Sân cầu lông Thành Công" |
| `binh@datsan.vn`        | Thành viên thường, có hồ sơ chủ sân đang chờ duyệt         |
| `chuaxacthuc@datsan.vn` | Chưa xác thực email (bị chặn đặt sân)                      |
| `bikhoa@datsan.vn`      | Bị quản trị viên khóa (đăng nhập báo tài khoản bị khóa)    |

Nhập sai mật khẩu 5 lần liên tiếp sẽ bị khóa đăng nhập 15 phút. Link xác thực email / đặt lại mật khẩu
được in ra Console trình duyệt (`[mock email] …`, token nằm sau `#token=` như backend).
Chi tiết các luồng xác thực và cách chạy với backend thật: xem `docs/tv5/`.

**Công cụ demo** (nút tròn góc phải dưới, chỉ có khi bật mock): bật/tắt giả lập chuyển khoản sau 20 giây,
cho đơn đang giữ hết 5 phút / hết hạn hẳn, tua đơn đã xác nhận tới sau giờ chơi (để chốt kết quả),
cho khoản hoàn quá hạn (để admin xử lý), đặt lại dữ liệu demo. Dữ liệu mock lưu trong `sessionStorage`.

Để gọi backend thật, tạo `.env.development.local`:

```bash
VITE_ENABLE_MOCKS=false
VITE_BACKEND_URL=http://localhost:8080
```

Vite proxy chuyển `/api`, `/oauth2`, `/login/oauth2`, `/ws` sang backend, nên frontend và backend
chạy **cùng origin** khi dev: cookie refresh HttpOnly hoạt động, không cần cấu hình CORS.

| Lệnh                        | Mục đích                                                      |
| --------------------------- | ------------------------------------------------------------- |
| `npm run dev`               | Chạy dev server                                               |
| `npm run build`             | Type check + build production (kèm PWA service worker)        |
| `npm run lint`              | Oxlint                                                        |
| `npm run lint:fsd`          | Steiger — kiểm tra quy tắc FSD (import sai tầng, public API…) |
| `npm run typecheck`         | Chỉ kiểm tra kiểu                                             |
| `npm run test` / `test:run` | Vitest (watch / chạy một lần)                                 |
| `npm run format`            | Prettier (tự sắp xếp class Tailwind)                          |

Trước khi mở PR: `npm run typecheck && npm run lint && npm run lint:fsd && npm run test:run`.

## Công nghệ

| Mảng             | Thư viện                                                                                 |
| ---------------- | ---------------------------------------------------------------------------------------- |
| UI               | Tailwind CSS v4, shadcn/ui (Radix), lucide-react, sonner (toast), next-themes (sáng/tối) |
| Routing          | React Router (lazy-load theo trang)                                                      |
| Dữ liệu server   | TanStack Query + Axios                                                                   |
| State client     | Zustand (chỉ cho state thật sự toàn cục, ví dụ phiên đăng nhập)                          |
| Form             | react-hook-form + zod                                                                    |
| Realtime         | @stomp/stompjs (Spring WebSocket STOMP)                                                  |
| Bản đồ / biểu đồ | react-leaflet + OpenStreetMap, Recharts                                                  |
| Mock / test      | MSW, Vitest, Testing Library                                                             |
| PWA              | vite-plugin-pwa                                                                          |

## Cấu trúc FSD

```text
src/
├── app/         # Khởi động ứng dụng: entrypoint, providers, router, layout, style, mock API
├── pages/       # Một trang = một slice. Ghép widgets/features/entities, gần như không có logic
├── widgets/     # Khối UI lớn, tự đủ: header, footer, danh sách sân nổi bật, khung dashboard
├── features/    # Hành động người dùng mang giá trị nghiệp vụ: đăng nhập, tìm sân, đổi theme…
├── entities/    # Thực thể nghiệp vụ: session, venue, booking… (type, API, UI hiển thị)
└── shared/      # Không biết gì về nghiệp vụ: ui kit, http client, config, lib, realtime
```

### Ba quy tắc bắt buộc

1. **Chỉ import từ tầng thấp hơn**: `app → pages → widgets → features → entities → shared`.
   Feature không import feature khác; entity không import entity khác (cần thì dùng `@x`, xem docs FSD).
2. **Chỉ import qua public API** (`index.ts` của slice):
   `import { VenueCard } from '@/entities/venue'` ✅ — `from '@/entities/venue/ui/venue-card'` ❌.
3. **Segment đặt theo mục đích**: `ui/`, `api/`, `model/`, `lib/`, `config/` — không đặt `components/`, `hooks/`, `types/`.

`npm run lint:fsd` (Steiger) bắt các lỗi trên tự động.

### Slice hiện có

| Tầng     | Slice                                                                                                                                                                                                                                                                |
| -------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| entities | `session`, `sport`, `venue`, `court` (lịch trống, giờ mở cửa, bảng giá, khóa lịch, quy tắc chọn giờ), `booking`, `payment`, `refund` (`@x/booking`), `review`, `notification`, `owner-application`, `user`, `revenue`, `blacklist`, `offer`, `report` |
| features | `auth/login`, `auth/logout`, `auth/register`, `auth/verify-email`, `auth/reset-password`, `auth/change-password`, `profile/edit-profile`, `owner-application/submit`, `search-venues`, `select-time-slots`, `create-booking`, `pay-booking`, `cancel-booking`, `confirm-refund-received`, `write-review`, `notification-bell`, `owner-booking-actions`, `guest-booking`, `complete-refund`, `toggle-theme` |
| widgets  | `app-header`, `app-footer`, `featured-venues`, `dashboard-shell`, `venue-map` (lazy), `owner-venue-guard`, `owner-booking-row`                                                                                                                                       |
| pages    | `home`, `login`, `register`, `verify-email`, `forgot-password`, `reset-password`, `auth-callback`, `venues`, `venues-map`, `venue-detail`, `featured`, `profile`, `owner-application`, `my-bookings`, `booking-detail`, `payment`, `my-reports`, `not-found`; nhóm `owner/*` (11 trang), `admin/*` (5 trang) |
| shared   | `api` (http, lỗi, upload), `config`, `lib` (format, đếm ngược, idempotency, mật khẩu, điều hướng an toàn), `realtime` (STOMP + bus mock), `ui`, `map` (Leaflet, chỉ import lazy)                                                                                                                   |

Ví dụ thêm một feature:

```text
src/features/cancel-booking/
├── api/cancel-booking.ts      # gọi POST /bookings/{id}/cancellations
├── model/use-cancel-booking.ts
├── ui/cancel-booking-button.tsx
└── index.ts                   # export { CancelBookingButton } from './ui/cancel-booking-button'
```

## Quy ước

- **Gọi API**: dùng `http` từ `@/shared/api`. Mỗi entity có `xxxApi` (hàm gọi) và `xxxQueries` (query key + queryOptions)
  để các nơi dùng chung key khi invalidate.
- **Lỗi**: interceptor chuyển mọi lỗi thành `ApiError`. Rẽ nhánh theo `error.code` (ví dụ `BOOKING_SLOT_TAKEN`),
  **không** so sánh `message` — đúng hợp đồng ở `docs/use-case-api.md` mục 8.
- **Xác thực**: access token chỉ giữ trong bộ nhớ; 401 tự gọi `/auth/refresh` một lần rồi thử lại request.
  Route guard ở frontend chỉ để trải nghiệm, backend vẫn phải kiểm tra quyền.
  - Lấy người dùng hiện tại: `useCurrentUser()`, `useHasRole('OWNER')`, `useSessionStatus()` từ `@/entities/session`.
  - Trang cần đăng nhập: bọc route bằng `RequireAuth` trong `app/routes/router.tsx` (có `roles` nếu cần).
  - Không tự gọi `/auth/refresh` hay `/auth/logout`: dùng `sessionApi` và `useLogout` (đã lo CSRF, khóa giữa các tab).
  - Chi tiết luồng và quyết định: `docs/tv5/`.
- **Tiền và thời gian**: tiền là số nguyên VND, hiển thị bằng `formatVnd`. Thời gian từ API là UTC,
  hiển thị theo `Asia/Ho_Chi_Minh` bằng các hàm trong `@/shared/lib`.
- **Realtime**: `subscribeTopic()` từ `@/shared/realtime`; sau khi reconnect phải refetch qua REST
  (`onRealtimeReconnect`).
- **Đường dẫn**: dùng `routes` từ `@/shared/config`, không viết cứng URL.
- **Giao diện**: màu, bo góc, font lấy từ design tokens ở `src/app/styles/index.css`. Không dùng mã màu cứng trong component.
  - Font Bricolage Grotesque (`@fontsource-variable/bricolage-grotesque`). `primary` là màu mực gần đen, nút chính dùng nó.
  - Màu mặt sân cho mảng màu và điểm nhấn: `court-green`, `court-green-deep`, `court-mint`, `court-blue`,
    `court-blue-tone`, `court-blue-deep`, `turf`, `ball` (vàng chanh), `chalk`, `ink-field`.
  - `slot-*` cho lưới giờ (TV2): ô đang chọn là `slot-selected` (vàng chanh).
  - Hiệu ứng hiện dần khi cuộn: `Reveal` trong `@/shared/ui`.
  - Không emoji, gradient, đổ bóng cho thứ nằm yên; chữ trên giao diện viết cho khách, không giải thích cơ chế hệ thống.
    Chi tiết và lý do: `docs/tv1/2026-10-31-thiet-ke-lai-trang-chu.md`.
  Thêm component shadcn: `npx shadcn@latest add <tên>` (tự vào `src/shared/ui`), rồi export ở `shared/ui/index.ts`.
- **Mock API**: mỗi module một file `mocks/handlers/<module>.ts`, gộp tại `handlers.ts`; dữ liệu chung ở
  `db.ts`, tác vụ tự động A1–A5 và giả lập webhook ở `logic.ts`. Realtime khi mock đi qua bus trong bộ nhớ
  (`publishLocal`). Khi backend có endpoint thật, tắt mock bằng `.env.development.local`.
