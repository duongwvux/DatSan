import type { IsoDateTime, Money, Uuid } from '@/shared/api'

/**
 * PaymentRequest — một lần thanh toán qua cổng VNPAY của đơn thành viên (mục 3.3, 4.3). Mỗi lần bấm
 * thanh toán là một yêu cầu mới, nên lần trước bị hủy thì thanh toán lại được.
 */
export interface PaymentRequest {
  id: Uuid
  bookingId: Uuid
  provider: 'VNPAY'
  amount: Money
  currency: 'VND'
  /** Link sang trang thanh toán VNPAY; chỉ có khi status là PENDING. */
  paymentUrl: string | null
  status: 'PENDING' | 'PAID' | 'FAILED' | 'EXPIRED'
  /** Lý do không thành công (khách hủy, thẻ lỗi…) khi status là FAILED. */
  resultMessage: string | null
  /** = holdExpiresAt của đơn; quá mốc này VNPAY không cho thanh toán. */
  expiresAt: IsoDateTime
  createdAt: IsoDateTime
}
