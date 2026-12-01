import { setupWorker } from 'msw/browser'
import { persist } from './db'
import { handlers } from './handlers'
import { tick } from './logic'

export const worker = setupWorker(...handlers)

/** Chạy tác vụ tự động theo chu kỳ để realtime (HOLD → PAYMENT_GRACE → EXPIRED, giả lập webhook) diễn ra cả khi không có request. */
export function startMockScheduler() {
  window.setInterval(() => {
    if (tick()) persist()
  }, 2_000)
}
