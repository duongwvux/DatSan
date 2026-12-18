/**
 * Cấu hình môi trường E2E. Backend phải chạy với cùng giá trị VNPAY và APP_PUBLIC_BASE_URL
 * (xem e2e/README.md), vì test đóng vai VNPAY và ký kết quả thanh toán bằng hash secret này.
 */
const appPort = Number(process.env.E2E_APP_PORT ?? 5174)

export const E2E = {
  appPort,
  appUrl: `http://localhost:${appPort}`,
  apiUrl: process.env.E2E_API_URL ?? 'http://localhost:8080',
  databaseUrl: process.env.E2E_DATABASE_URL ?? 'postgres://datsan:datsan@localhost:5432/datsan',
  vnpayHashSecret: process.env.E2E_VNPAY_HASH_SECRET ?? 'E2EHASHSECRETE2EHASHSECRET123456',
  password: 'mat-khau-e2e-123',
  seedFile: new URL('../.seed.json', import.meta.url),
}
