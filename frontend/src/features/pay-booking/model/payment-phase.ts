import type { Booking } from '@/entities/booking'
import { secondsUntil } from '@/shared/lib'

export type PaymentPhase = 'hold' | 'grace' | 'expired' | 'paid' | 'cancelled'

/**
 * Giai đoạn thanh toán theo use-case-api.md mục 3.1: HOLD 5 phút được thanh toán qua VNPAY, sau đó
 * PAYMENT_GRACE 90 giây chỉ chờ kết quả, không cho thanh toán mới. `now ≥ hạn` coi như đã quá mốc kể cả khi tác vụ nền chưa chạy.
 */
export function paymentPhase(
  booking: Pick<Booking, 'status' | 'holdExpiresAt' | 'graceExpiresAt'>,
  now: number = Date.now(),
): PaymentPhase {
  switch (booking.status) {
    case 'PAID':
    case 'CONFIRMED':
    case 'COMPLETED':
    case 'NO_SHOW':
      return 'paid'
    case 'CANCELLED':
    case 'REFUNDED':
      return 'cancelled'
    case 'EXPIRED':
      return 'expired'
    case 'HOLD':
    case 'PAYMENT_GRACE': {
      if (booking.status === 'HOLD' && secondsUntil(booking.holdExpiresAt, now) > 0) return 'hold'
      return secondsUntil(booking.graceExpiresAt, now) > 0 ? 'grace' : 'expired'
    }
  }
}
