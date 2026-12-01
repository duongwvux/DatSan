import { adminHandlers } from './handlers/admin'
import { authHandlers } from './handlers/auth'
import { bookingHandlers } from './handlers/bookings'
import { notificationHandlers } from './handlers/notifications'
import { ownerHandlers } from './handlers/owner'
import { uploadHandlers } from './handlers/uploads'
import { venueHandlers } from './handlers/venues'

/**
 * Mock API theo hợp đồng docs/use-case-api.md. Mỗi module một file trong `handlers/`, gộp tại đây.
 * Dữ liệu dùng chung ở `db.ts`; tác vụ tự động A1–A5 và giả lập webhook ở `logic.ts`.
 * Đăng nhập demo: demo@datsan.vn / password
 */
export const handlers = [
  ...authHandlers,
  ...uploadHandlers,
  ...venueHandlers,
  ...bookingHandlers,
  ...notificationHandlers,
  ...ownerHandlers,
  ...adminHandlers,
]
