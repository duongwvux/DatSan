const enableMocks = import.meta.env.VITE_ENABLE_MOCKS === 'true'

/** Biến môi trường đã kiểm tra kiểu. Chỉ biến có tiền tố VITE_ mới vào được bundle. */
export const env = {
  apiBaseUrl: import.meta.env.VITE_API_BASE_URL ?? '/api/v1',
  wsUrl: import.meta.env.VITE_WS_URL ?? '/ws',
  enableMocks,
  /**
   * Hiện nút đăng nhập Google. Mặc định tắt khi dùng mock (MSW không chặn được điều hướng cả trang)
   * và bật khi gọi backend thật. Backend chỉ có Google khi chạy với profile `google`.
   */
  googleLoginEnabled: (import.meta.env.VITE_ENABLE_GOOGLE_LOGIN ?? String(!enableMocks)) === 'true',
  isDev: import.meta.env.DEV,
} as const
