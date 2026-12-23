# Kế hoạch phân công viết báo cáo IT4409 — Dự án DatSan

**Học phần:** IT4409 - Công nghệ Web và dịch vụ trực tuyến  
**Đề tài:** Website đặt sân thể thao (DatSan)  
**Cấu trúc áp dụng:** Template báo cáo IT4409 chính thức (101 trang — Phần đầu, **10 chương**, Phần cuối, **7 phụ lục A–G**)  
**Ngày lập:** 21/12/2026  
**Mốc tham chiếu hiện tại trên `main`:** commit `a0657e4` (18/12/2026) — **66 commit** (không tính merge), **23 PR** đã hợp nhất  

> **Lưu ý:** Tài liệu này **thay thế** bảng gợi ý chia 8 chương cũ tại mục 7 của [ke-hoach-do-an-dat-san-java.md](ke-hoach-do-an-dat-san-java.md) để bám đúng cấu trúc, yêu cầu minh chứng, thang mức độ sử dụng AI và bộ mã định danh của Template báo cáo IT4409 mới.

---

## 1. Thông tin chung & Nguyên tắc phối hợp

### 1.1. Mô hình phân công: Lai (Hybrid — Chia Ngang + Chia Dọc + Rà soát chéo)

Do nhóm lập trình chủ yếu theo **lát cắt dọc** (mỗi người phụ trách BE/FE cho module nghiệp vụ) kết hợp một số mảng **ngang** tập trung (TV1 nắm chủ lực Frontend, TV5 nắm Auth/Bảo mật/DevOps), trong khi Template IT4409 chia **10 chương theo tầng kiến trúc Web**, nhóm áp dụng mô hình lai:

1. **Chia NGANG để gán Chủ biên từng chương:** Mỗi chương có đúng **1 Chủ biên** (riêng Chương 5 đồng chủ biên TV2 + TV3) chịu trách nhiệm giữ văn phong thống nhất, mạch lập luận chuẩn (*yêu cầu → các phương án → lựa chọn & lý do → thiết kế, cài đặt chính → minh chứng → tự đánh giá*), kiểm soát dung lượng và đảm bảo liên kết mã định danh xuyên suốt.
2. **Chia DỌC để cấp nguyên liệu từ đúng người code:** Ở các chương đa-module (Chương 4, 5, 8, 9, 10 và các Phụ lục A, B, C, E), từng thành viên tự cung cấp bảng API, nghiệp vụ, test case, nhật ký AI và phiếu đóng góp cá nhân của module mình. Chủ biên không tự bịa số liệu của phần người khác.
3. **Rà soát chéo vòng tròn:** Thực hiện theo đúng vòng **`TV1 → TV2 → TV3 → TV4 → TV5 → TV1`**. Mọi chương đều phải được ít nhất 1 thành viên **không viết chương đó** đọc lại toàn bộ (theo checklist trang 5 Template) và điền tên vào cột *"Người rà soát"* ở bảng cuối chương (`Người rà soát ≠ Người thực hiện`).

### 1.2. Quy ước mốc chốt dữ liệu (Single Source of Truth)

- **Chốt 1 Git tag/commit cố định** cho bản nộp (ví dụ: `v1.0.0-submission`, tách/gắn tại `main` sau khi dừng sửa code).
- **Mọi số liệu** (số commit, PR, số API, số màn hình, số bảng dữ liệu, số file kiểm thử, điểm Lighthouse, thời gian phản hồi, header bảo mật, ảnh chụp màn hình) **bắt buộc đo và chụp trên cùng tag này**, ghi rõ công cụ, điều kiện và thời điểm đo.
- **Quy tắc trích mã nguồn trong báo cáo:** Chỉ trích đoạn ngắn (thường dưới 20 dòng) minh họa quyết định kỹ thuật quan trọng, kèm đường dẫn tệp trong repository. Không dán toàn bộ tệp mã nguồn.
- **Quy tắc bảo mật thông tin:** Tuyệt đối không đưa mật khẩu thật, API key, chuỗi kết nối CSDL, tệp `.env`, địa chỉ IP quản trị hoặc dữ liệu cá nhân của người thật vào báo cáo, ảnh chụp, thư mục nhật ký AI hay repository.

---

## 2. Bức tranh đóng góp thực tế làm căn cứ phân công

Số liệu thống kê từ lịch sử Git trên `main` (không tính merge commit) tới mốc `a0657e4`:

| Thành viên | Tài khoản Git / Email | Số commit (no-merge) | Mảng code & kỹ thuật chính | Tài liệu đã có sẵn trong repo |
|---|---|---:|---|---|
| **TV1** | `SonNguyen-25` / `sonnguyen28` (`sonlienbat@gmail.com`) | **15** *(+39.747 / −1.107)* | **Frontend Lead:** khung React 19 + Vite + TS + FSD, Tailwind v4 + shadcn/ui, design tokens, PWA, Leaflet, Recharts, MSW, hầu hết trang v3, 18 unit test FE. **Backend:** `search`, `review`, `offer` (`V8`, `V13`) | [frontend/README.md](../frontend/README.md), [tv1/README.md](tv1/README.md), [dac-ta-chuc-nang.md](dac-ta-chuc-nang.md) |
| **TV2** | `CuongPhung` (`cuongdac24022005@gmail.com`) | **8** *(+15.848 / −332)* | **Đặc tả v3 + CSDL + Lõi đặt sân:** ERD v1.1, migration `V2`–`V7` & PG exclusion constraint (`V2_1`), `booking` (HOLD/PAYMENT_GRACE, đặt hộ Guest, hủy/lịch sử, tác vụ A1–A3), `realtime` (WebSocket STOMP lịch sân), k6 load test + Virtual Threads | [Use-Case-Specification-DatSan-v3.md](Use-Case-Specification-DatSan-v3.md), [Business-Rules-Catalog-DatSan-v3.md](Business-Rules-Catalog-DatSan-v3.md), [Booking-State-Machine-DatSan-v3.md](Booking-State-Machine-DatSan-v3.md), [Role-Permission-Matrix-DatSan-v3.md](Role-Permission-Matrix-DatSan-v3.md), [DatSan-ERD-v1.1-Chu-thich.md](DatSan-ERD-v1.1-Chu-thich.md), [openapi-tv2.yaml](openapi-tv2.yaml), [tv2-week6-load-test.md](tv2-week6-load-test.md), [tv2-tong-hop-cong-viec-tuan-5-7.md](tv2-tong-hop-cong-viec-tuan-5-7.md) |
| **TV3** | `Lê Xuân Trường` (`lxt@MacBook-Air-cua-Le-7.local`) | **7** *(+9.269 / −1.352)* | **Thanh toán & Thông báo:** `payment` (VNPAY sandbox HMAC-SHA512, IPN/Return URL, `REQUIRES_REVIEW`, hoàn tiền 2 chiều), `notification` (email SMTP + STOMP realtime + tác vụ A4–A6), migration `V5`/`V5_2`/`V10`, FE payment/notification | [openapi-tv3.yaml](openapi-tv3.yaml), [tv3/README.md](tv3/README.md), [tv3/luong-thanh-toan-vnpay.md](tv3/luong-thanh-toan-vnpay.md), [tv3/kich-ban-demo-thanh-toan.md](tv3/kich-ban-demo-thanh-toan.md) |
| **TV4** | `ManhIT2BK` (`tienmanh2401@gmail.com`) | **3** *(+5.430 / −7)* | **Backend Chủ sân, Thống kê & Quản trị:** `venue` (17 API, bảng giá Q10, court block, blacklist), `stats` (4 API, hoa hồng 30%), `admin` (6 API, duyệt Owner, khóa tài khoản), `V11`/`V11_1`, 3 file integration test *(chưa chạm FE/DevOps)* | [tv4/2026-12-09-backend-chu-san-thong-ke-quan-tri.md](tv4/2026-12-09-backend-chu-san-thong-ke-quan-tri.md) |
| **TV5** | `duongwvux` (`vuducduong2906@gmail.com` & `147370796+duongwvux@users.noreply.github.com`) | **33** *(+13.527 / −1.665)* + merge hầu hết 23 PRs | **Trưởng nhóm, Backend Lead, Bảo mật & DevOps:** `auth` (JWT + Refresh Cookie HttpOnly xoay vòng + Google OAuth2 + lockout), `common` (`GlobalExceptionHandler`, Bucket4j, Swagger), `user`/upload magic bytes, `report`, `V1`/`V9`/`V12`, FE auth, `vercel.json` (CSP/XSS/HTTPS/WSS proxy), Docker, CI/CD GitHub Actions, deploy Vercel + EC2 (`datsan.duckdns.org`), E2E Playwright | [thiet-ke-xac-thuc-jwt-google.md](thiet-ke-xac-thuc-jwt-google.md), [tv5/README.md](tv5/README.md), [tv5/2026-12-11-hoan-thien-backend-tv5.md](tv5/2026-12-11-hoan-thien-backend-tv5.md), [frontend/e2e/README.md](../frontend/e2e/README.md) |

---

## 3. Bảng phân công chi tiết từng phần, chương và tiểu mục

### 3.1. Phân công chi tiết theo cấu trúc Template IT4409

| Phần / Chương / Mục | Dung lượng gợi ý | Chủ biên | Đóng góp dọc (nguyên liệu cần nhận) | Rà soát chéo | Tài liệu đầu vào sẵn có |
|---|---:|---|---|---|---|
| **PHẦN ĐẦU** | — | **TV5** | | TV1 | |
| Trang bìa, Thông tin sản phẩm nộp *(bảng 9 sản phẩm, tài khoản dùng thử, môi trường kiểm tra)* | 2 tr | TV5 | Cả nhóm gửi MSSV, email, GitHub, link tài liệu/nhật ký AI | TV1 | `main` tag, URL demo |
| Cam kết của nhóm *(đọc xong ký trực tiếp)* | 1 tr | Cả nhóm | Cả 5 người tự ký, nội dung phụ trách khớp Chương 10 | TV5 | — |
| Lời nói đầu *(4 ý, viết cuối cùng sau khi đủ số liệu)* | ≤ 1 tr | TV5 | — | TV1 | Chương 1, 8 |
| Mục lục, Danh mục hình/bảng *(cập nhật tự động `Ctrl+A → F9`)*, Danh mục thuật ngữ | — | TV1 | Chủ biên từng chương gửi thuật ngữ mới xuất hiện | TV5 | — |
| **CHƯƠNG 1. MÔ TẢ BÀI TOÁN VÀ YÊU CẦU NGHIỆP VỤ** | **5–7 tr** | **TV2** | **TV4** (mục 1.4); Cả nhóm duyệt `FR/NFR/MT` | **TV1** | Bộ đặc tả v3 |
| 1.1 Bối cảnh và bài toán *(kèm phát biểu bài toán 3–5 câu)* | ~1 tr | TV2 | TV5 rà soát đoạn phát biểu dùng lại ở Lời nói đầu/Kết luận | TV1 | [mo-ta-du-an.md](mo-ta-du-an.md) |
| 1.2 Người dùng và các bên liên quan *(Bảng 1.1: `TN-xx`)* | ~1 tr | TV2 | — | TV1 | [Role-Permission-Matrix-DatSan-v3.md](Role-Permission-Matrix-DatSan-v3.md) |
| 1.3 Mục tiêu sản phẩm *(Bảng 1.2: `MT-xx` đo được)* | ~0.5 tr | TV2 | Cả nhóm thống nhất ngưỡng đo khả thi | TV1 | — |
| **1.4 Khảo sát hệ thống tham khảo *(Bảng 1.3)*** | ~0.75 tr | **TV4** | — *(đồng bộ tiêu chí với mục 8.8 TV4 viết)* | TV1 | — |
| 1.5 Phạm vi, giả định và ràng buộc *(Bảng 1.4, `GĐ-xx`)* | ~0.75 tr | TV2 | — | TV1 | [use-case-api.md](use-case-api.md) mục 1 |
| 1.6 Yêu cầu chức năng *(Hình 1.1, Bảng 1.5: `FR-xx` MoSCoW)* | ~1.5 tr | TV2 | TV1/TV3/TV4/TV5 đối chiếu UC của mình | TV1 | [Use-Case-Specification-DatSan-v3.md](Use-Case-Specification-DatSan-v3.md) |
| 1.7 Quy trình nghiệp vụ chính *(Hình 1.2 swimlane/BPMN, Bảng 1.6)* | ~1.5 tr | TV2 | TV3 góp luồng thanh toán VNPAY & hoàn tiền | TV1 | [Booking-State-Machine-DatSan-v3.md](Booking-State-Machine-DatSan-v3.md), [tv3/luong-thanh-toan-vnpay.md](tv3/luong-thanh-toan-vnpay.md) |
| 1.8 Quy tắc nghiệp vụ *(Bảng 1.7: `QT-xx` + nơi kiểm soát)* | ~1 tr | TV2 | TV4 bổ sung Q10/hoa hồng; TV3 bổ sung quy tắc hoàn tiền | TV1 | [Business-Rules-Catalog-DatSan-v3.md](Business-Rules-Catalog-DatSan-v3.md) |
| 1.9 Yêu cầu phi chức năng *(Bảng 1.8: `NFR-xx` định lượng)* | ~0.75 tr | TV2 | TV1 xác nhận ngưỡng Lighthouse/mobile; TV5 xác nhận bảo mật | TV1 | — |
| 1.10 Đóng góp và sử dụng AI trong chương *(Bảng 1.9)* | ~0.5 tr | TV2 | TV4 điền dòng 1.4 | TV3 | Phụ lục A |
| **CHƯƠNG 2. KIẾN TRÚC TỔNG THỂ CỦA GIẢI PHÁP** | **3–5 tr** | **TV5** | TV1 (`QĐ-01`), TV2 (`QĐ-03/05`), TV3 (`QĐ-08`) | **TV4** | `ke-hoach`, `docker-compose.yml` |
| 2.1 Tổng quan giải pháp | ~0.5 tr | TV5 | — | TV4 | [mo-ta-du-an.md](mo-ta-du-an.md) |
| 2.2 Các yêu cầu định hướng kiến trúc *(Bảng 2.1)* | ~0.5 tr | TV5 | — | TV4 | Chương 1 |
| 2.3 Lựa chọn kiểu kiến trúc *(Bảng 2.2)* | ~0.75 tr | TV5 | — | TV4 | Modular monolith + SPA |
| 2.4 Sơ đồ kiến trúc tổng thể *(Hình 2.1 C4 Container, Bảng 2.3)* | ~1 tr | TV5 | — | TV4 | `docker-compose.yml`, [vercel.json](../frontend/vercel.json) |
| 2.5 Lựa chọn công nghệ *(Bảng 2.4 `QĐ-xx`, Bảng 2.5 phân tích 2–3 quyết định)* | ~1.25 tr | TV5 | TV1 (React/FSD), TV2 (PostgreSQL exclusion constraint & STOMP), TV3 (chuyển SePay → VNPAY sandbox) | TV4 | `docs/tv3/2026-12-06-*.md` |
| 2.6 Luồng dữ liệu đầu-cuối *(Hình 2.2 sequence diagram)* | ~0.75 tr | TV5 | TV2 (tạo đơn/giữ chỗ) & TV3 (VNPAY IPN) cung cấp bước chi tiết | TV4 | [tv3/luong-thanh-toan-vnpay.md](tv3/luong-thanh-toan-vnpay.md) |
| 2.7 Tổ chức mã nguồn *(Hình 2.3, Bảng 2.6 monorepo)* | ~0.5 tr | TV5 | — | TV4 | Repo root |
| 2.8 Đóng góp và sử dụng AI trong chương *(Bảng 2.7)* | ~0.5 tr | TV5 | Điền đúng người đề xuất/rà soát | TV3 | Phụ lục A |
| **CHƯƠNG 3. CÔNG NGHỆ WEB FRONTEND** | **4–6 tr** *(chưa tính ảnh)* | **TV1** | **TV5** gửi 1 đoạn cho mục **3.3.3** | **TV5** | [frontend/README.md](../frontend/README.md), `docs/tv1/` |
| 3.1 Tổng quan ứng dụng frontend *(Bảng 3.1, 3.2 chiến lược CSR)* | ~0.75 tr | TV1 | — | TV5 | `frontend/package.json` |
| 3.2 Màn hình và điều hướng *(Hình 3.1, Bảng 3.3: `MH-01`..`MH-34`)* | ~1 tr | TV1 | TV2/TV3/TV4/TV5 rà lại màn hình thuộc luồng mình | TV5 | [routes.ts](../frontend/src/shared/config/routes.ts) |
| 3.3 Tổ chức component, state, giao tiếp server *(Hình 3.2, Bảng 3.4)* | ~1.5 tr | TV1 | **TV5** viết đoạn 3.3.3 (cookie refresh HttpOnly, CSRF, đồng bộ tab, retry 401) | TV5 | `docs/tv5/2026-12-03-*.md` |
| 3.4 Thiết kế giao diện người dùng *(Bảng 3.5, Hình 3.3–3.4: 4–6 màn hình chính)* | ~1 tr + ảnh | TV1 | — | TV5 | `docs/tv1/2026-10-31-*.md` |
| 3.5 Thiết kế responsive & di động *(Bảng 3.6, Hình 3.5–3.6 desktop cạnh mobile)* | ~0.75 tr + ảnh | TV1 | — | TV5 | Chụp trên bản demo online |
| 3.6 Khả năng truy cập *(Bảng 3.7 WCAG)* | ~0.5 tr | TV1 | — | TV5 | Đối chiếu kết quả Lighthouse |
| 3.7 Hiệu năng phía client *(Bảng 3.8: trước/sau, bundle Vite, lazy-load)* | ~0.5 tr | TV1 | — | TV5 | Build report Vite + Lighthouse |
| 3.8 Tính năng web nâng cao *(Bảng 3.9: PWA, Leaflet, STOMP)* | ~0.75 tr | TV1 | TV2 gửi lưu ý `onRealtimeReconnect` nếu cần | TV5 | `vite-plugin-pwa`, `shared/realtime` |
| 3.9 Đóng góp và sử dụng AI trong chương *(Bảng 3.10)* | ~0.5 tr | TV1 | TV5 điền dòng 3.3.3 | TV3 | Phụ lục A |
| **CHƯƠNG 4. THIẾT KẾ WEB API VÀ GIAO TIẾP DỮ LIỆU** | **4–6 tr** | **TV3** | **5 TV** nộp API-xx; **TV5** (4.5, 4.9); **TV2** (4.6, 4.7 STOMP lịch sân) | **TV2** | [openapi-tv3.yaml](openapi-tv3.yaml), [openapi-tv2.yaml](openapi-tv2.yaml) |
| 4.1 Tổng quan các kênh giao tiếp *(Bảng 4.1: REST, STOMP, VNPAY IPN/Return, OAuth2)* | ~0.5 tr | TV3 | — | TV2 | Hình 2.1 |
| 4.2 Nguyên tắc và quy ước thiết kế API *(Bảng 4.2)* | ~0.75 tr | TV3 | — | TV2 | [use-case-api.md](use-case-api.md) |
| 4.3 Danh sách API *(Bảng 4.3: **89 endpoints**, dẫn link Swagger/OpenAPI)* | ~1.5 tr | TV3 *(gom)* | **Cả 5 TV** gửi danh sách & quyền cho dải `API-xx` module mình *(xem mục 5)* | TV2 | 32 `*Controller.java` |
| 4.4 Đặc tả 2–3 API tiêu biểu *(Bảng 4.4, dữ liệu thật)* | ~1 tr | TV3 | **TV2** cấp 1 API (`POST /bookings`); **TV3** chọn `GET /payments/vnpay/ipn` hoặc `POST /refunds/...` | TV2 | Kết quả gọi thật bản nộp |
| **4.5 Kiểm tra dữ liệu và xử lý lỗi *(Bảng 4.5 `ApiError`)*** | ~0.75 tr | **TV5** | TV3 ghép vào chương | TV2 | `common/exception` |
| 4.6 Tình huống đặc biệt *(Bảng 4.6: gửi trùng, đồng thời, dữ liệu lớn)* | ~0.75 tr | TV3 | **TV2** viết `Idempotency-Key` & race booking; **TV5** viết multipart upload | TV2 | `booking`, `payment`, `user` |
| 4.7 Giao tiếp thời gian thực *(Bảng 4.7, Hình 4.1 sequence STOMP)* | ~0.75 tr | TV3 *(thông báo)* | **TV2** gửi phần kênh lịch sân `/topic/courts/{id}/{date}` | TV2 | `realtime/`, `NotificationWebSocketTest` |
| 4.8 Giao tiếp hệ thống ngoài *(Bảng 4.8: VNPAY, SMTP, Google OAuth2, OSM)* | ~0.5 tr | TV3 | TV5 bổ sung Google OAuth2 | TV2 | `payment/`, `auth/` |
| **4.9 Tài liệu hóa và kiểm thử API *(Hình 4.2 Swagger UI)*** | ~0.5 tr | **TV5** | TV3 nhắc thêm `openapi-tv2.yaml` & `openapi-tv3.yaml` | TV2 | `/swagger-ui.html` |
| 4.10 Đóng góp và sử dụng AI trong chương *(Bảng 4.9)* | ~0.5 tr | TV3 | Tách dòng theo nhóm API của từng TV | TV3 | Phụ lục A |
| **CHƯƠNG 5. WEB BACKEND, CSDL VÀ DỊCH VỤ TÍCH HỢP** | **5–7 tr** | **TV2 + TV3** *(đồng chủ biên)* | **TV5** (5.1, 5.2, 5.7); **TV4** (5.3.3); **TV1** (dòng Bảng 5.2 cho `search`/`review`/`offer`) | **TV1** *(phần TV2/5)* & **TV2** *(phần TV3/4)* | `backend/`, migration `V1`–`V13` |
| **5.1 Tổng quan backend *(Bảng 5.1)*** | ~0.5 tr | **TV5** | — | TV1 | `backend/pom.xml` |
| **5.2 Kiến trúc & tổ chức mã nguồn *(Hình 5.1 filter chain, Bảng 5.2 12 module)*** | ~1 tr | **TV5** | TV1/TV2/TV3/TV4 điền 1 dòng mô-đun của mình ở Bảng 5.2 | TV1 | `backend/src/main/java/...` |
| 5.3.1 Nghiệp vụ 1: Đặt sân, giữ chỗ, chống trùng & khóa sân | ~1 tr | **TV2** | — | TV1 | `booking/`, `BookingIntegrityTest` |
| 5.3.2 Nghiệp vụ 2: Thanh toán VNPAY, xử lý trễ/trùng & hoàn tiền 2 chiều | ~1 tr | **TV3** | — | TV2 | `payment/`, `tv3/2026-12-09-*.md` |
| **5.3.3 Kiểm soát quy tắc nghiệp vụ *(Bảng 5.3 đối chiếu Bảng 1.7)*** | ~0.75 tr | **TV4** | Bao gồm kiểm soát Q10, hoa hồng 30%, duyệt Owner & dẫn chiếu QT của TV2/TV3 | TV2 | `venue/`, `stats/`, `admin/` |
| 5.4 Thiết kế CSDL *(5.4.1–5.4.4, Hình 5.2 ERD, Bảng 5.4 **46 bảng**, Bảng 5.5 index)* | ~2 tr | **TV2** | TV4 xác nhận bảng `V11`; TV5 xác nhận `V1`/`V12`; TV1 xác nhận `V8`/`V13` | TV1 | `db/migration/`, [DatSan-ERD-v1.1-Chu-thich.md](DatSan-ERD-v1.1-Chu-thich.md) |
| 5.5 Bộ nhớ đệm và xử lý bất đồng bộ *(Bảng 5.6, 5.7: tác vụ A1–A6)* | ~0.75 tr | **TV3** | TV2 gửi thông số A1–A3; TV3 viết A4–A6 & lý do chưa dùng Redis | TV2 | `@Scheduled` trong `booking`, `payment`, `notification` |
| 5.6 Các dịch vụ tích hợp *(Bảng 5.8, 5.6.1 chi tiết VNPAY + SMTP/Google)* | ~0.75 tr | **TV3** | TV5 bổ sung Google OAuth2 (nếu cần) | TV2 | `payment/`, `notification/` |
| **5.7 Ghi nhật ký và xử lý lỗi phía máy chủ** | ~0.5 tr | **TV5** | — | TV1 | `GlobalExceptionHandler`, `traceId` |
| 5.8 Đóng góp và sử dụng AI trong chương *(Bảng 5.9)* | ~0.5 tr | TV2 + TV3 | Cả 5 TV điền dòng module mình | TV3 | Phụ lục A |
| **CHƯƠNG 6. AN TOÀN VÀ BẢO MẬT WEB** | **3–5 tr** | **TV5** | **TV3** gửi đoạn HMAC-SHA512 VNPAY (6.7); **TV2/TV4** soát ma trận 6.3 | **TV4** | `auth/`, `common/`, [vercel.json](../frontend/vercel.json) |
| 6.1 Tài sản cần bảo vệ và mối đe dọa *(Bảng 6.1)* | ~0.5 tr | TV5 | — | TV4 | Mục 2.4 |
| 6.2 Xác thực và quản lý phiên *(Bảng 6.2 `BM-xx`, Hình 6.1 sequence)* | ~1 tr | TV5 | — | TV4 | [thiet-ke-xac-thuc-jwt-google.md](thiet-ke-xac-thuc-jwt-google.md) |
| 6.3 Phân quyền *(Bảng 6.3 ma trận RBAC + ownership chống IDOR)* | ~0.75 tr | TV5 | TV2 & TV4 đối chiếu quyền `MEMBER`/`OWNER`/`ADMIN` | TV4 | [Role-Permission-Matrix-DatSan-v3.md](Role-Permission-Matrix-DatSan-v3.md) |
| 6.4 Phòng chống lỗ hổng phổ biến *(Bảng 6.4 OWASP Top 10)* | ~0.75 tr | TV5 | — | TV4 | Kiểm tra query tham số hóa, XSS, CSRF, SSRF |
| 6.5 Bảo mật đường truyền & trình duyệt *(Bảng 6.5, Hình 6.2 header thật)* | ~0.5 tr | TV5 | Chụp DevTools từ `datsan.duckdns.org` / Vercel | TV4 | [vercel.json](../frontend/vercel.json) |
| 6.6 Bảo vệ dữ liệu và quản lý bí mật | ~0.5 tr | TV5 | — | TV4 | `.env.example`, `.gitignore`, private upload |
| 6.7 Chống lạm dụng & đặc thù bài toán *(Bảng 6.6: Bucket4j + VNPAY + booking)* | ~0.5 tr | TV5 | **TV3** gửi đoạn xác minh chữ ký HMAC-SHA512 & đối soát số tiền VNPAY | TV4 | `RateLimitFilter`, `VnpayGateway` |
| 6.8 Kiểm thử bảo mật và rủi ro còn tồn tại *(Bảng 6.7: `npm audit`, test thủ công)* | ~0.5 tr | TV5 | Chạy mới trên tag nộp *(ghi trung thực rủi ro còn tồn tại)* | TV4 | — |
| 6.9 Đóng góp và sử dụng AI trong chương *(Bảng 6.8)* | ~0.5 tr | TV5 | TV3 điền dòng 6.7 | TV3 | Phụ lục A |
| **CHƯƠNG 7. TRIỂN KHAI ỨNG DỤNG WEB** | **3–4 tr** | **TV5** | TV2/TV3 góp sự cố triển khai thực tế vào Bảng 7.7 | **TV4** | [docker-compose.yml](../docker-compose.yml), [ci.yml](../.github/workflows/ci.yml) |
| 7.1 Mô hình & môi trường triển khai *(Bảng 7.1)* | ~0.5 tr | TV5 | — | TV4 | Vercel + EC2 + DuckDNS |
| 7.2 Kiến trúc triển khai *(Hình 7.1, Bảng 7.2 cấu hình/chi phí/giới hạn)* | ~0.75 tr | TV5 | — | TV4 | — |
| 7.3 Đóng gói ứng dụng *(trích `Dockerfile`, Docker Compose, env build)* | ~0.5 tr | TV5 | — | TV4 | `backend/Dockerfile` |
| 7.4 Tích hợp và triển khai liên tục CI/CD *(Bảng 7.3, Hình 7.2 lịch sử Actions)* | ~0.75 tr | TV5 | — | TV4 | [ci.yml](../.github/workflows/ci.yml) |
| 7.5 Cấu hình môi trường triển khai *(Bảng 7.4 biến môi trường — không ghi giá trị bí mật)* | ~0.5 tr | TV5 | — | TV4 | `.env.example` |
| 7.6 Giám sát, nhật ký và sao lưu *(Bảng 7.5 — ghi trung thực phần chưa làm)* | ~0.5 tr | TV5 | — | TV4 | — |
| 7.7 Hướng dẫn cài đặt và chạy hệ thống *(Bảng 7.6 + lệnh chính)* | ~0.5 tr | TV5 | — | TV4 | README |
| 7.8 Bản demo online & đánh giá triển khai *(Hình 7.3 HTTPS, Bảng 7.7 sự cố)* | ~0.75 tr | TV5 | TV2 góp sự cố Flyway out-of-order (`V6`/`V7` vs `V8`/`V9`); TV4 góp đổi `V10→V11`; TV3 góp Java 25→21 | TV4 | [tv2-tong-hop-cong-viec-tuan-5-7.md](tv2-tong-hop-cong-viec-tuan-5-7.md) |
| 7.9 Đóng góp và sử dụng AI trong chương *(Bảng 7.8)* | ~0.5 tr | TV5 | — | TV3 | Phụ lục A |
| **CHƯƠNG 8. KIỂM THỬ VÀ ĐÁNH GIÁ GIẢI PHÁP** | **4–6 tr** | **TV4** | **TV2** (8.3); **TV1** (8.4); **TV5** (E2E + 8.5); **5 TV** (`TC-xx` Phụ lục C) | **TV3** | 37 test BE, 18 FE, 3 E2E, k6 |
| 8.1 Chiến lược kiểm thử *(Bảng 8.1: 37 BE, 18 FE, 3 E2E, k6)* | ~0.75 tr | TV4 | TV5 xác nhận E2E Playwright chạy/chưa chạy trong CI | TV3 | [ci.yml](../.github/workflows/ci.yml), [frontend/e2e/README.md](../frontend/e2e/README.md) |
| 8.2 Kiểm thử chức năng *(Bảng 8.2 test tiêu biểu, Bảng 8.3 tổng hợp, coverage)* | ~1 tr | TV4 | Cả 5 TV gửi kết quả test module mình; kiểm tra lại trạng thái JaCoCo | TV3 | Test suites |
| **8.3 Kiểm thử hiệu năng và khả năng chịu tải *(Bảng 8.4, Hình 8.1)*** | ~1 tr | **TV2** | — *(dẫn số liệu gốc từ `backend/load-tests/results/`)* | TV3 | [tv2-week6-load-test.md](tv2-week6-load-test.md) |
| **8.4 Đánh giá giao diện, di động & khả năng truy cập *(Bảng 8.5, 8.6)*** | ~1 tr | **TV1** | — *(đo Lighthouse Desktop & Mobile trên bản demo online)* | TV3 | Cần đo mới trên tag nộp |
| 8.5 Tổng hợp kiểm thử bảo mật *(tóm tắt 1 đoạn từ mục 6.8)* | ~0.25 tr | TV4 | **TV5** cung cấp số liệu sau khi chạy mục 6.8 | TV3 | Mục 6.8 |
| 8.6 Lỗi phát hiện và xử lý *(Bảng 8.7: `BUG-xxx`)* | ~0.5 tr | TV4 | Cả 5 TV gửi các bug đáng kể đã sửa từ commit/PR/Issues | TV3 | Git log + GitHub Issues |
| 8.7 Đánh giá mức độ đáp ứng yêu cầu & mục tiêu *(Bảng 8.8 ma trận 2 chiều, 8.9, 8.10)* | ~1 tr | TV4 | Đối chiếu khớp 100% mã `FR`, `NFR`, `MT` ở Chương 1 | TV3 | Chương 1 |
| 8.8 Đánh giá tổng thể giải pháp *(Bảng 8.11 so với 1.4, Bảng 8.12 tự đánh giá)* | ~0.75 tr | TV4 | Khớp tiêu chí ở mục 1.4 (TV4) & hệ quả thực tế ở 2.5.2 (TV5) | TV3 | Mục 1.4, 2.5.2 |
| 8.9 Đóng góp và sử dụng AI trong chương *(Bảng 8.13)* | ~0.5 tr | TV4 | Điền TV1 (8.4), TV2 (8.3), TV5 (E2E/8.5) | TV3 | Phụ lục A |
| **CHƯƠNG 9. SỬ DỤNG AI TRONG DỰ ÁN** | **3–5 tr** | **TV3** | **Bắt buộc cả 5 TV** nộp nhật ký AI cá nhân + 1 tình huống AI sai | **TV2** | Nhật ký cá nhân + Phụ lục A |
| 9.1 Quy ước sử dụng AI *(Bảng 9.1)* | ~0.5 tr | TV3 | Cả nhóm xác nhận mức độ tuân thủ trung thực | TV2 | — |
| 9.2 Công cụ AI đã sử dụng *(Bảng 9.2)* | ~0.5 tr | TV3 | Cả 5 TV kê khai đủ tool/model/cách dùng | TV2 | — |
| 9.3 Tổng hợp theo khía cạnh *(Bảng 9.3, 9.4 — khớp 100% Phụ lục A)* | ~1 tr | TV3 | Đối chiếu mọi mã `AI-xxx` xuất hiện ở đúng 1 dòng | TV2 | Phụ lục A |
| 9.4 Tình huống điển hình *(Bảng 9.5, 9.6 — ít nhất 1 tình huống AI sai)* | ~1 tr | TV3 | Ưu tiên lỗi kỹ thuật cốt lõi (realtime, bảo mật, đồng thời, deploy) | TV2 | Hội thoại gốc |
| 9.5 Kiểm chứng kết quả của AI *(Bảng 9.7)* | ~0.75 tr | TV3 | Nêu rõ nguồn kiểm chứng độc lập (chạy thử, test, đo đạc, docs) | TV2 | — |
| 9.6 Đánh giá và bài học *(Bảng 9.8)* | ~0.5 tr | TV3 | Gắn với mã `AI-xxx` cụ thể | TV2 | — |
| 9.7 Đóng góp và sử dụng AI trong chương *(Bảng 9.9)* | ~0.25 tr | TV3 | — | TV2 | — |
| **CHƯƠNG 10. TỔ CHỨC NHÓM VÀ ĐÓNG GÓP CỦA THÀNH VIÊN** | **3–5 tr** *(chưa tính phiếu)* | **TV4** *(TV5 duyệt cuối)* | **Bắt buộc cả 5 TV** tự viết phiếu 10.4 & họp chốt 10.6 | **TV3** | Git log, PRs, bảng công việc |
| 10.1 Tổ chức nhóm và phân công *(Bảng 10.1 + người dự phòng)* | ~0.75 tr | TV4 | — | TV3 | [ke-hoach-do-an-dat-san-java.md](ke-hoach-do-an-dat-san-java.md) |
| 10.2 Quản lý tiến độ *(Bảng 10.2 giữ nguyên KH gốc, Hình 10.1)* | ~0.75 tr | TV4 | TV5 cung cấp link/ảnh bảng quản lý công việc | TV3 | Mục 3 & 3a `ke-hoach` |
| 10.3 Quy trình làm việc với mã nguồn *(Bảng 10.3, Hình 10.2 GitHub Contributors)* | ~0.75 tr | TV4 | Giải thích rõ gộp tài khoản/email của TV1, TV3, TV5 *(mục 6.1)* | TV3 | `git shortlog` |
| **10.4 Đóng góp của từng thành viên *(Bảng 10.4 — tối đa 1 tr/người)*** | 5 tr | **Cả 5 TV tự viết** | Gồm phần tự làm, phần có AI, cách kiểm chứng, 3–5 ý sẵn sàng vấn đáp | TV5 kiểm khớp | Commit/PR thật |
| 10.5 Tổng hợp đóng góp *(Bảng 10.5 khớp file Excel & Git)* | ~0.75 tr | TV4 | Giải thích chênh lệch commit TV5 (33) vs TV4 (3) *(mục 6.2)* | TV5 | `git shortlog -sne --no-merges <tag>` |
| 10.6 Đánh giá chéo *(Bảng 10.6 — tổng = 100%)* | ~0.5 tr | TV4 *(ghi nhận)* | Cả 5 TV đánh giá độc lập rồi họp thống nhất | Cả nhóm | Biên bản họp |
| 10.7 Bài học về làm việc nhóm *(Bảng 10.7)* | ~0.5 tr | TV4 | Gắn sự việc cụ thể (trễ mốc 1, đổi baseline v3, đổi VNPAY, trùng migration) | TV3 | — |
| 10.8 Đóng góp và sử dụng AI trong chương *(Bảng 10.8)* | ~0.25 tr | TV4 | — | TV3 | Phụ lục A |
| **PHẦN CUỐI** | — | **TV5** | | TV1 | |
| Kết luận và hướng phát triển *(tối đa 2 trang, không đưa tin mới)* | ≤ 2 tr | TV5 | — | TV1 | Tóm tắt Bảng 8.10, 1.4, 6.8, 7.8, 8.6 |
| Tài liệu tham khảo *(chuẩn IEEE, chỉ nguồn có thật đã đọc)* | ~1 tr | TV5 *(gom)* | Chủ biên mỗi chương gửi danh sách nguồn đã trích dẫn | TV1 | Tài liệu chính thức, RFC, OWASP |
| **PHỤ LỤC A–G** | — | | | | |
| Phụ lục A. Nhật ký sử dụng AI *(Bảng A.1, A.2 + link hội thoại)* | — | **TV3** *(gom)* | **Cả 5 TV** tự nộp dòng AI cá nhân & link/file xuất hội thoại | TV2 | Đánh số `AI-001..` |
| Phụ lục B. Đặc tả bổ sung *(Bảng B.1, B.2)* | — | **TV4** *(B.2)* + **TV1** *(MH/ảnh)* + **TV3** *(link API)* | TV2 gửi `FR` mức Could/Won't & kết quả khảo sát (nếu có) | TV5 | `db/migration/`, `frontend/src/pages/` |
| Phụ lục C. Bộ test case đầy đủ *(Bảng C.1 + chi tiết/link)* | — | **TV4** *(gom)* | **Cả 5 TV** nộp danh sách `TC-xx` & đường dẫn file test module mình | TV3 | 37 BE + 18 FE + 3 E2E |
| Phụ lục D. Hướng dẫn cài đặt và vận hành | — | **TV5** | — *(dẫn README hoặc liệt kê đầy đủ bước cài đặt, vận hành, sao lưu)* | TV4 | `README.md`, `docker-compose.yml` |
| Phụ lục E. Nhật ký pull request *(Bảng E.1: 23 PRs)* | — | **TV4** | Xuất từ GitHub PR #1–#23, điền cột người review/mã CV/mã AI | TV5 | GitHub PR list |
| Phụ lục F. Biên bản họp nhóm *(Bảng F.1, F.2)* | — | **TV4** | Chọn 1–2 biên bản tiêu biểu (chốt kiến trúc/v3, thống nhất đánh giá chéo) | TV5 | Ghi chép họp nhóm |
| Phụ lục G. Checklist sản phẩm nộp *(Bảng G.1: 24 đầu mục)* | — | **TV4** | Khớp 100% file Excel `IT4409_Nhom_xx_Checklist_Template.xlsx` | TV5 | Chương 1–10 |

### 3.2. Tóm tắt khối lượng & trách nhiệm theo từng thành viên

| Thành viên | Vai trò chủ biên | Đóng góp phụ & việc ngoài báo cáo | Ước lượng nội dung chính |
|---|---|---|---|
| **TV1** | **Chương 3** *(Frontend)* | Mục **8.4** (Lighthouse + thiết bị); Phụ lục B (màn hình `MH-xx` & ảnh bổ sung); Mục lục/Danh mục & định dạng hình ảnh cuối; **Slide & Video demo** | **~8–10 trang** *(+ chụp ảnh desktop/mobile, đo Lighthouse, slide & video)* |
| **TV2** | **Chương 1** *(trừ 1.4)* + **Chương 5 (5.3.1, 5.4 CSDL)** | Mục **8.3** (k6 & Virtual Threads — có sẵn 90% số liệu); `POST /bookings` cho 4.4; phần STOMP lịch sân & idempotency cho 4.6–4.7; sự cố Flyway cho 7.8 | **~10–12 trang** *(tận dụng bộ v3, ERD v1.1 & báo cáo tải tuần 6)* |
| **TV3** | **Chương 4** *(Web API)* + **Chương 5 (5.3.2, 5.5, 5.6)** + **Chương 9 & Phụ lục A** *(AI)* | Đoạn HMAC-SHA512 VNPAY cho mục **6.7**; kiểm soát chéo toàn bộ mã `AI-xxx` giữa Ch. 1–8 ↔ Ch. 9 ↔ Phụ lục A ↔ Phiếu 10.4 | **~11–13 trang** *(tận dụng `openapi-tv3.yaml` & docs VNPAY)* |
| **TV4** | **Chương 8 & Phụ lục C** *(Kiểm thử)* + **Chương 10 & Phụ lục E, F, G** *(Nhóm)* | Mục **1.4** (Khảo sát); Mục **5.3.3** (Kiểm soát `QT-xx`/Q10/hoa hồng); Phụ lục B (Bảng B.2 đặc tả bảng CSDL); kiểm tra chéo số liệu Checklist Excel | **~11–13 trang** *(cân bằng đóng góp toàn dự án do ít commit Git nhất)* |
| **TV5** | **Chương 2** *(Kiến trúc)* + **Chương 5 (5.1, 5.2, 5.7)** + **Chương 6** *(Bảo mật)* + **Chương 7 & Phụ lục D** *(Deploy)* | **Phần đầu** (Thông tin nộp, Lời nói đầu) + **Kết luận & TLTK**; đoạn **3.3.3** (auth FE) & **4.5, 4.9** (`ApiError`, Swagger); chạy `npm audit`/header bảo mật; **tổng biên tập bản cuối** | **~12–14 trang** *(100% đúng mảng trực tiếp triển khai)* |

### 3.3. Bốn đầu việc dọc bắt buộc của cả 5 thành viên

Mọi thành viên (không ngoại lệ) đều phải tự thực hiện đủ 4 việc sau cho riêng mình:

1. **Phiếu đóng góp cá nhân (Bảng 10.4):** tối đa 1 trang, nêu rõ phần tự làm, phần có AI hỗ trợ, cách kiểm chứng, minh chứng mở được và 3–5 ý sẵn sàng trình bày khi vấn đáp.
2. **Nhật ký sử dụng AI cá nhân (gửi TV3 cho Phụ lục A):** ghi đủ công cụ, mô hình, prompt chính, **giữ/sửa/bỏ & lý do**, cách kiểm chứng, mức độ AI (0–3) và link/bản xuất hội thoại (không chứa bí mật).
3. **Danh sách sản phẩm module mình code:** dải `API-xx` (gửi TV3), kiểm tra `MH-xx` (xác nhận với TV1), danh sách `TC-xx` & đường dẫn file test (gửi TV4), bug đáng kể đã sửa (gửi TV4).
4. **Đọc chéo & ký Cam kết:** đọc toàn bộ các chương được giao rà soát theo vòng tròn `TV1 → TV2 → TV3 → TV4 → TV5 → TV1`, phản hồi chỉnh sửa, và đọc bản cuối trước khi ký tên.

---

## 4. Lộ trình & Deadline đề xuất (7 ngày)

| Ngày | Mốc | Nội dung công việc chính | Đầu ra / Tiêu chí qua mốc |
|---|---|---|---|
| **Ngày 1** | **M1 — Chốt nền** | TV5 gắn tag nộp cố định trên `main` (ví dụ `v1.0.0-submission`). Cả nhóm thống nhất Bộ mã định danh gốc (mục 5) và tạo Google Sheet/thư mục chung cho Nhật ký AI + Phiếu 10.4. | Có 1 tag Git cố định; khóa bảng mã `MT/TN/FR/QT/NFR/QĐ/MH/API/BM`. |
| **Ngày 2–3** | **M2 — Nguyên liệu dọc & Đo đạc** | 5 TV nộp dải `API-xx`, `TC-xx`, bug đáng kể, nhật ký AI cá nhân, phiếu 10.4. **TV1** đo Lighthouse Desktop/Mobile & chụp ảnh đối sánh. **TV5** chụp Header bảo mật từ bản demo online, chạy `npm audit`/kiểm thử bảo mật, chụp lịch sử CI/CD & Swagger UI. **TV4** xuất danh sách 23 PRs & chạy `git shortlog`. | Đủ 100% ảnh chụp, số liệu đo và bảng nguyên liệu thô. |
| **Ngày 4–5** | **M3 — Bản nháp chương** | Các chủ biên viết trọn chương mình phụ trách, chèn sơ đồ (có giải thích), trích đoạn mã (< 20 dòng + đường dẫn repo), điền bảng đóng góp cuối chương và gửi danh sách nguồn tham khảo IEEE cho TV5. | Bản nháp đầy đủ Chương 1–10 & Phụ lục A–G. |
| **Ngày 6** | **M4 — Rà soát chéo & Đối chiếu** | Thực hiện vòng đọc chéo `TV1 → TV2 → TV3 → TV4 → TV5 → TV1`. **TV3** kiểm khớp 100% mã `AI-xxx` giữa Ch. 1–8 ↔ Ch. 9 ↔ Phụ lục A ↔ Phiếu 10.4. **TV4** kiểm khớp số liệu Ch. 3–8 ↔ Ch. 10 ↔ Phụ lục E, G & file Excel checklist. Cả nhóm họp chốt **Bảng 10.6** (tổng 100%). | Không còn mã mồ côi, không còn lệch số liệu giữa 4 nơi. |
| **Ngày 7** | **M5 — Đóng gói bản nộp** | **TV5** viết Lời nói đầu & Kết luận, ghép toàn bộ file Word/PDF. **TV1** rà soát căn chỉnh hình/bảng. Xóa trang hướng dẫn & toàn bộ chữ xanh, nhấn `Ctrl+A → F9` cập nhật Mục lục/Danh mục, mở thử toàn bộ link bằng cửa sổ ẩn danh/tài khoản ngoài nhóm, cả 5 TV đọc và ký trang Cam kết. | Bản PDF/DOCX hoàn chỉnh + file Checklist Excel + Slide + Video demo. |

---

## 5. Bộ khung mã định danh gốc (Master ID Registry)

> Mọi mã chỉ được **định nghĩa một lần** ở chương gốc; các chương khác dẫn chiếu lại đúng mã.

### 5.1. Tổng quan dải mã & người chốt

| Đối tượng | Mã | Chương gốc | Người chốt | Căn cứ hiện có trong repo |
|---|---|---|---|---|
| Tác nhân | `TN-01`..`TN-08` | Ch. 1 (Bảng 1.1) | TV2 | Khách chưa đăng nhập, `MEMBER`, `OWNER`, `ADMIN`, Guest (đặt hộ), VNPAY Sandbox, Google OAuth2, SMTP/OSM |
| Mục tiêu sản phẩm | `MT-01`..`MT-05` | Ch. 1 (Bảng 1.2) | TV2 | Ví dụ: 0 đặt trùng khi 100 req đồng thời; tốc độ tải/LCP; tự động đối soát thanh toán; responsive ≥ 360px; hoàn thành 100% Must |
| Giả định | `GĐ-01`..`GĐ-05` | Ch. 1 (mục 1.5) | TV2 | Múi giờ `Asia/Ho_Chi_Minh`, quy mô demo, 1 terminal VNPAY sandbox (Q16), gói hạ tầng miễn phí/học thuật |
| Yêu cầu chức năng | `FR-01`..`FR-21` | Ch. 1 (Bảng 1.5) | TV2 | Ánh xạ từ `UC-01`..`UC-21` ([use-case-api.md](use-case-api.md)): **Must** = G1–G6; **Should** = G7 (`offer`, `blacklist`, `report`, sao kê); **Won't** = `UC-21` (cấu hình động), ghép kèo, đổi lịch |
| Quy tắc nghiệp vụ | `QT-01`..`QT-15` | Ch. 1 (Bảng 1.7) | TV2 *(phối TV4/TV3)* | Đơn vị 30p (60–240p); cửa sổ 3h–30 ngày; HOLD 5p + GRACE 90s; hạn mức 2 `CONFIRMED`/ngày tạo; hạn duyệt `min(paidAt+24h, startAt-2h)`; hủy ≥ 12h; hoàn tiền hạn 12h/24h (admin 48h); giá Q10; hoa hồng 30% thực nhận; đánh giá 1 lần/`COMPLETED` (sửa 7 ngày); blacklist; kiểm tra chủ sở hữu; không chồng giờ |
| Yêu cầu phi chức năng | `NFR-01`..`NFR-07` | Ch. 1 (Bảng 1.8) | TV2 *(phối TV1/TV5)* | Hiệu năng & chịu tải (k6); LCP trang chính; độ trễ realtime STOMP; responsive ≥ 360px; bảo mật (HTTPS, bcrypt/JWT, RBAC, rate limit); Accessibility (Lighthouse); kiểm thử tự động/CI |
| Quyết định công nghệ | `QĐ-01`..`QĐ-09` | Ch. 2 (Bảng 2.4) | TV5 | `QĐ-01` React 19+Vite+TS+FSD · `QĐ-02` REST `/api/v1` + OpenAPI · `QĐ-03` STOMP WebSocket (`/ws`) · `QĐ-04` Java 21 + Spring Boot · `QĐ-05` PostgreSQL 17 + Flyway · `QĐ-06` `@Scheduled` (A1–A6) & Bucket4j in-memory · `QĐ-07` Spring Security + JWT + Refresh Cookie HttpOnly + Google OAuth2 · `QĐ-08` VNPAY Sandbox + Spring Mail + Leaflet/OSM · `QĐ-09` Vercel (proxy same-origin) + EC2 Docker + DuckDNS HTTPS + GitHub Actions |
| Màn hình giao diện | `MH-01`..`MH-34` | Ch. 3 (Bảng 3.3) | TV1 | **34 trang thực tế** *(chi tiết ở mục 5.2)* |
| API endpoint | `API-01`..`API-89` | Ch. 4 (Bảng 4.3) | TV3 *(gom 5 TV)* | **89 endpoints / 32 controllers** *(chi tiết ở mục 5.3)* |
| Biện pháp bảo mật | `BM-01`..`BM-15` | Ch. 6 (Bảng 6.2–6.6) | TV5 *(phối TV3)* | JWT + Refresh Cookie xoay vòng; Google OAuth2; băm mật khẩu; lockout 5 lần sai; CSRF/Origin + SameSite same-origin proxy; RBAC + ownership (chống IDOR); Bean Validation/DTO (chống mass assignment); Upload magic bytes + 5MB + private `?key=`; CSP/X-Frame-Options/nosniff/Referrer-Policy (`vercel.json`); HTTPS/WSS; quản lý bí mật `.env`; Bucket4j rate limit; VNPAY HMAC-SHA512; khóa dòng & PG exclusion constraint; ẩn chi tiết lỗi nội bộ |
| Test case | `TC-xx` | Ch. 8 / Phụ lục C | TV4 *(gom 5 TV)* | Từ **37 file test BE**, **18 unit test FE**, **3 E2E Playwright**, **1 bộ k6** |
| Lỗi phát hiện | `BUG-001`.. | Ch. 8 (Bảng 8.7) | TV4 *(gom 5 TV)* | Bug thực tế ghi nhận từ commit `fix(...)`, PR review, GitHub Issues |
| Lần sử dụng AI | `AI-001`.. | Phụ lục A (Bảng A.1) | TV3 *(đánh số liên tục)* | Xếp theo thứ tự thời gian cho cả nhóm; mỗi mã xuất hiện ở đúng 1 dòng Bảng 9.3 và bảng cuối chương tương ứng |

> **Lưu ý số lượng bảng CSDL:** [DatSan-ERD-v1.1-Chu-thich.md](DatSan-ERD-v1.1-Chu-thich.md) thiết kế ban đầu **35 bảng**. Trên mã nguồn thực tế (`V1`–`V13`), tổng số bảng tạo ra qua **14 migration chung** (+ 5 migration PG vendor, 2 migration H2 vendor) là **46 bảng**. Khi viết Chương 5.4 và Phụ lục B.2, cần dùng con số **46 bảng** khớp với schema ở tag nộp và giải thích rõ phần bổ sung từ `V11`–`V13`.

### 5.2. Danh sách 34 màn hình thực tế (`MH-01`..`MH-34`) — TV1 rà chốt

Trích từ [routes.ts](../frontend/src/shared/config/routes.ts) và `frontend/src/pages/`:

| Dải mã | Nhóm | Đường dẫn / Trang |
|---|---|---|
| `MH-01`..`MH-05` | Công khai (5) | `/` (home), `/venues`, `/map`, `/featured`, `/venues/:venueId` |
| `MH-06`..`MH-11` | Xác thực (6) | `/login`, `/register`, `/verify-email`, `/forgot-password`, `/reset-password`, `/auth/callback` |
| `MH-12`..`MH-17` | Thành viên `/me` (6) | `/me`, `/me/owner-application`, `/me/bookings`, `/me/bookings/:bookingId`, `/me/bookings/:bookingId/payment`, `/me/reports` |
| `MH-18`..`MH-28` | Chủ sân `/owner` (11) | `/owner` (overview), `/owner/venue`, `/owner/courts`, `/owner/pricing`, `/owner/bookings`, `/owner/schedule`, `/owner/refunds`, `/owner/statistics`, `/owner/statements`, `/owner/blacklist`, `/owner/offers` |
| `MH-29`..`MH-33` | Quản trị `/admin` (5) | `/admin/owner-applications`, `/admin/users`, `/admin/refunds`, `/admin/content`, `/admin/reports` |
| `MH-34` | Khác (1) | `*` (`not-found`) |

### 5.3. Phân dải 89 API endpoints theo 12 module (`API-01`..`API-89`) — TV3 gom chốt

Trích từ 32 tệp `*Controller.java` trong `backend/src/main/java/vn/datsan/backend/`:

| Dải mã | Module | Số API | Phụ trách điền chi tiết |
|---|---|---:|---|
| `API-01`..`API-11` | `auth` *(AuthController, PasswordChangeController, SignInMethodsController)* | 11 | TV5 |
| `API-12`..`API-17` | `user` *(UserController, OwnerApplicationController, UploadController)* | 6 | TV5 |
| `API-18`..`API-20` | `search` *(VenueSearchController)* | 3 | TV1 |
| `API-21`..`API-23` | `review` *(ReviewController)* | 3 | TV1 |
| `API-24`..`API-32` | `offer` *(AnnouncementController, OwnerOfferController, AdminOfferController)* | 9 | TV1 |
| `API-33`..`API-45` | `booking` *(CourtAvailabilityController, MemberBookingController, OwnerBookingController)* | 13 | TV2 |
| `API-46`..`API-56` | `payment` *(PaymentRequest, Vnpay, Refund, OwnerRefund, AdminRefund, AdminPaymentReview)* | 11 | TV3 |
| `API-57`..`API-58` | `notification` *(NotificationController)* | 2 | TV3 |
| `API-59`..`API-75` | `venue` *(OwnerVenue, OwnerCourt, PriceRule, CourtBlock, OwnerBlacklist)* | 17 | TV4 |
| `API-76`..`API-79` | `stats` *(OwnerStatisticsController, OwnerCommissionController)* | 4 | TV4 |
| `API-80`..`API-85` | `admin` *(AdminOwnerApplicationController, AdminUserController)* | 6 | TV4 |
| `API-86`..`API-89` | `report` *(ReportController, AdminReportController)* | 4 | TV5 |
| **Tổng** | **12 module / 32 controller** | **89** | *Cần đối chiếu khớp Swagger `/v3/api-docs` tại tag nộp* |

---

## 6. Các điểm "bẫy" & minh chứng còn thiếu cần xử lý ngay

### 6.1. Lệch tài khoản/email trong lịch sử Git (Chương 10.3 & 10.5)

- **TV1** commit dưới 2 tên: `SonNguyen-25` và `sonnguyen28` (cùng email `sonlienbat@gmail.com`).
- **TV5** commit dưới 2 email: `vuducduong2906@gmail.com` và `147370796+duongwvux@users.noreply.github.com`.
- **TV3** commit bằng email máy local: `lxt@MacBook-Air-cua-Le-7.local` (trên `GitHub Insights → Contributors` có thể không cộng vào tài khoản GitHub thật).
- **Cách xử lý:** Không tự ý rewrite lịch sử Git. Khi chạy `git shortlog -sne --no-merges <tag>`, **ghi chú và giải thích rõ cách gộp định danh** trong mục 10.3 và 10.5 theo đúng hướng dẫn trang 87–88 của Template.

### 6.2. Chênh lệch số commit giữa TV5 (33) và TV4 (3)

- Template trang 88 yêu cầu giải thích rõ các chênh lệch lớn trong mục 10.5.
- Giải thích trung thực bằng dữ liệu thực tế: TV5 làm khung dự án, cấu hình CI/Docker/Vercel/CSP theo nhiều commit tinh chỉnh nhỏ, trong khi TV4 đóng gói trọn 3 module backend lớn (`venue`, `stats`, `admin` — **27 API**, **+5.430 dòng**, 3 integration test) trong một đợt PR lớn (#18).

### 6.3. Minh chứng bắt buộc của Template hiện CHƯA có trong repo

| Minh chứng còn thiếu | Vị trí trong báo cáo | Người làm | Trạng thái |
|---|---|---|---|
| Kết quả đo **Lighthouse** (Desktop & Mobile) trên bản demo online | Bảng 8.5 (và dẫn chiếu 3.6, 3.7) | TV1 | ☐ Chưa làm |
| Ảnh chụp **2 màn hình chính đặt cạnh nhau Desktop vs. Mobile** (ghi rõ thiết bị/độ phân giải) | Hình 3.5, 3.6 | TV1 | ☐ Chưa làm |
| Ảnh chụp **Header bảo mật thực tế** từ `datsan.duckdns.org` / Vercel | Hình 6.2 | TV5 | ☐ Chưa làm |
| Kết quả **kiểm thử bảo mật** (`npm audit`, test thủ công IDOR/vượt quyền, OWASP ZAP nếu có) | Bảng 6.7 & mục 8.5 | TV5 | ☐ Chưa làm |
| Ảnh chụp **lịch sử chạy GitHub Actions** & **Swagger UI** | Hình 7.2, Hình 4.2 | TV5 | ☐ Chưa làm |
| Ảnh chụp **bảng quản lý công việc** (thấy tên người được giao) | Hình 10.1 | TV4 + TV5 | ☐ Chưa làm |
| Trạng thái **JaCoCo coverage** & danh sách **GitHub Issues** (nếu có) | Mục 8.2, 8.6 | TV4 + TV5 | ☐ Cần kiểm tra |
| **Biên bản họp nhóm** (đầy đủ danh sách + 1–2 biên bản mẫu) | Phụ lục F | TV4 | ☐ Chưa tổng hợp |
| **Thư mục Nhật ký hội thoại AI** (link/file xuất không chứa bí mật) | Phụ lục A & Thông tin nộp | TV3 *(gom 5 TV)* | ☐ Chưa tổng hợp |
| **File Excel Checklist** (`IT4409_Nhom_xx_Checklist_Template.xlsx`) | Phụ lục G & Thông tin nộp | TV4 | ☐ Chưa làm |

---

## 7. Checklist kiểm tra cuối cùng trước khi nộp *(theo trang 5 Template)*

- [ ] Đã xóa trang hướng dẫn (trang 2–5 template), mọi đoạn hướng dẫn chữ xanh in nghiêng và mọi chỗ trống `[...]`.
- [ ] Mục lục, Danh mục hình, Danh mục bảng đã cập nhật (`Ctrl+A → F9`); không còn lỗi tham chiếu.
- [ ] Link demo online truy cập được từ mạng ngoài và từ điện thoại; các tài khoản dùng thử đăng nhập bình thường.
- [ ] Mọi link (repository, tài liệu API, video, slide, bảng quản lý công việc, nhật ký AI) mở được bằng tài khoản giảng viên và trong cửa sổ ẩn danh.
- [ ] Mọi số liệu, ảnh chụp và kết quả kiểm thử lấy từ **cùng một phiên bản (tag/commit)** ghi ở trang Thông tin sản phẩm nộp.
- [ ] Toàn bộ mã định danh (`MT`, `TN`, `FR`, `NFR`, `QT`, `GĐ`, `QĐ`, `MH`, `API`, `BM`, `TC`, `BUG`, `AI`) được dẫn chiếu đều tồn tại ở chương gốc.
- [ ] Bảng đóng góp cuối Chương 1–8, Chương 9, Nhật ký AI (Phụ lục A) và Phiếu đóng góp cá nhân (10.4) khớp nhau 100%.
- [ ] Số liệu đóng góp ở Chương 10 khớp với file Checklist Excel (Phụ lục G) và lịch sử commit GitHub.
- [ ] Báo cáo, ảnh chụp, thư mục nhật ký AI và repository không chứa mật khẩu, khóa API, chuỗi kết nối CSDL, tệp `.env`, IP quản trị hay dữ liệu cá nhân thật.
- [ ] Mỗi chương đã được ít nhất một thành viên **không viết chương đó** đọc lại toàn bộ.
