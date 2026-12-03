/**
 * Access token chỉ giữ trong bộ nhớ (không localStorage) để giảm rủi ro XSS.
 * Refresh token nằm trong cookie HttpOnly do backend quản lý (use-case-api.md mục 5).
 *
 * `generation` chỉ tăng khi người dùng chủ động đăng xuất (`revoke`). Tác vụ refresh/khôi phục
 * phiên bắt đầu trước đó so sánh generation để không đăng nhập lại người vừa đăng xuất.
 */
let accessToken: string | null = null
let generation = 0

export const accessTokenStore = {
  get: () => accessToken,
  set(token: string | null) {
    accessToken = token
  },
  generation: () => generation,
  /** Đăng xuất: xóa token và vô hiệu mọi kết quả refresh đang bay. */
  revoke() {
    accessToken = null
    generation += 1
  },
}
