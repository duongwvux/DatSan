import { defineConfig, devices } from '@playwright/test'
import { E2E } from './e2e/support/env.ts'

/**
 * Test E2E 3 luồng chính (đặt sân, thanh toán, chủ sân duyệt đơn) chạy với backend và PostgreSQL thật.
 * Cách chạy: e2e/README.md. Playwright tự bật Vite (không mock) ở cổng riêng {@link E2E.appUrl}.
 */
export default defineConfig({
  testDir: './e2e',
  testMatch: '**/*.e2e.ts',
  globalSetup: './e2e/global-setup.ts',
  // Các test dùng chung một địa điểm và một thành viên do global setup tạo: chạy tuần tự.
  fullyParallel: false,
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: E2E.appUrl,
    locale: 'vi-VN',
    timezoneId: 'Asia/Ho_Chi_Minh',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: {
    command: `npx vite --port ${E2E.appPort} --strictPort`,
    url: E2E.appUrl,
    reuseExistingServer: !process.env.CI,
    timeout: 120_000,
    env: {
      VITE_ENABLE_MOCKS: 'false',
      VITE_BACKEND_URL: E2E.apiUrl,
    },
  },
})
