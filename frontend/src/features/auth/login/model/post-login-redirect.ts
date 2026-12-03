import { safeRedirectPath } from '@/shared/lib'

/**
 * Đăng nhập Google rời khỏi SPA (điều hướng cả trang sang Google rồi quay về `/auth/callback`),
 * nên `location.state.from` bị mất. Lưu tạm trang cần quay lại vào sessionStorage của tab.
 */
const KEY = 'datsan.auth.redirect'

export const postLoginRedirect = {
  save(path: string) {
    try {
      sessionStorage.setItem(KEY, safeRedirectPath(path))
    } catch {
      // sessionStorage bị chặn: sau khi đăng nhập về trang chủ.
    }
  },
  consume(fallback = '/'): string {
    try {
      const value = sessionStorage.getItem(KEY)
      sessionStorage.removeItem(KEY)
      return safeRedirectPath(value, fallback)
    } catch {
      return fallback
    }
  },
}
