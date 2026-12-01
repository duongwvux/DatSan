import type { IsoDate, IsoDateTime, Money, Uuid } from '@/shared/api'

export interface StatisticsPoint {
  /** Đầu kỳ của điểm (ngày, tuần hoặc tháng). */
  period: IsoDate
  invoicedAmount: Money
  actualReceived: Money
  bookingCount: number
}

/** GET /owner/statistics?from=&to=&granularity= — chỉ tính đơn CONFIRMED/COMPLETED/NO_SHOW là doanh thu. */
export interface OwnerStatistics {
  from: IsoDate
  to: IsoDate
  granularity: 'DAY' | 'WEEK' | 'MONTH'
  totalInvoiced: Money
  actualReceived: Money
  refundedAmount: Money
  commissionDue: Money
  bookingCount: number
  cancelledCount: number
  /** 0–1. */
  cancellationRate: number
  /** 0–1: phút CONFIRMED/COMPLETED/NO_SHOW trên phút mở cửa có thể bán. */
  occupancyRate: number
  pendingApprovalCount: number
  series: StatisticsPoint[]
}

export interface CommissionLine {
  bookingId: Uuid
  bookingCode: string
  bookingType: 'MEMBER_BOOKING' | 'OWNER_GUEST_BOOKING'
  status: 'COMPLETED' | 'NO_SHOW'
  endAt: IsoDateTime
  actualReceived: Money
  commission: Money
}

/** GET /owner/commissions?month=YYYY-MM — hoa hồng 30% tiền thực nhận. */
export interface MonthlyCommission {
  month: string
  rate: number
  totalReceived: Money
  totalCommission: Money
  lines: CommissionLine[]
}

/** Sao kê tháng (nên có, UC-16). */
export interface CommissionStatement {
  id: Uuid
  month: string
  totalReceived: Money
  commissionAmount: Money
  status: 'ISSUED' | 'REMITTED' | 'CONFIRMED'
  issuedAt: IsoDateTime
  dueAt: IsoDateTime
  remittance: { amount: Money; remittedAt: IsoDateTime; transferReference: string } | null
}

export interface RemitStatementRequest {
  amount: Money
  remittedAt: IsoDateTime
  transferReference: string
  proofFileId?: Uuid | null
}
