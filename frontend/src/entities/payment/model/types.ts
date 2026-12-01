import type { IsoDateTime, Money, Uuid } from '@/shared/api'

/** PaymentRequest — chỉ có ở đơn thành viên, mỗi đơn một yêu cầu (mục 3.3, 4.3). */
export interface PaymentRequest {
  id: Uuid
  bookingId: Uuid
  amount: Money
  currency: 'VND'
  /** Nội dung chuyển khoản = bookingCode. */
  transferContent: string
  bankName: string
  /** Trong yêu cầu thanh toán của chính đơn, số tài khoản được trả đầy đủ (mục 7). */
  accountNumber: string
  accountHolder: string
  /** Ảnh mã VietQR do backend tạo. */
  qrImageUrl: string
  status: 'PENDING' | 'PAID' | 'EXPIRED'
  /** = holdExpiresAt của đơn. */
  expiresAt: IsoDateTime
  createdAt: IsoDateTime
}
