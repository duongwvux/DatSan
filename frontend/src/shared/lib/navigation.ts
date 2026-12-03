/**
 * Chỉ nhận đường dẫn nội bộ (bắt đầu bằng một dấu `/`) để tránh open redirect, ví dụ
 * `//evil.example` hay `https://evil.example` lọt vào `state.from` hoặc sessionStorage.
 */
export function safeRedirectPath(value: unknown, fallback = '/'): string {
  if (typeof value !== 'string') return fallback
  if (!value.startsWith('/') || value.startsWith('//') || value.startsWith('/\\')) return fallback
  return value
}

/**
 * Đọc tham số trong fragment, ví dụ `#token=abc`. Backend đặt token email ở fragment
 * để token không bị gửi lên server qua URL hay header Referer.
 */
export function readHashParam(hash: string, name: string): string | null {
  const value = new URLSearchParams(hash.replace(/^#/, '')).get(name)
  return value && value.trim() ? value.trim() : null
}
