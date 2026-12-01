import { BOOKING_STATUSES } from '../../model/types'
import {
  BOOKING_STATUS_VIEW,
  bookingStatusLabel,
  canContinuePayment,
  canEditReview,
  checkMemberCancel,
  formatDuration,
  isResultWindowOpen,
} from '../rules'

const HOUR = 3_600_000
const now = new Date('2026-12-01T10:00:00Z').getTime()
const iso = (ms: number) => new Date(ms).toISOString()

describe('nhãn trạng thái', () => {
  it('có nhãn tiếng Việt và màu cho đủ 9 trạng thái', () => {
    expect(BOOKING_STATUSES).toHaveLength(9)
    for (const status of BOOKING_STATUSES) {
      expect(bookingStatusLabel(status)).toMatch(/\S/)
      expect(BOOKING_STATUS_VIEW[status].className).toMatch(/\S/)
    }
    expect(bookingStatusLabel('PAYMENT_GRACE')).toBe('Đang chờ đối soát')
    expect(bookingStatusLabel('PAID')).toBe('Chờ chủ sân xác nhận')
  })

  it('các nhãn không trùng nhau', () => {
    const labels = BOOKING_STATUSES.map(bookingStatusLabel)
    expect(new Set(labels).size).toBe(labels.length)
  })
})

describe('checkMemberCancel (T07, T10, T13, T15)', () => {
  it('HOLD và PAYMENT_GRACE hủy ngay, không hoàn tiền', () => {
    expect(checkMemberCancel({ status: 'HOLD', startAt: iso(now + HOUR) }, now)).toEqual({
      allowed: true,
      refund: false,
    })
    expect(checkMemberCancel({ status: 'PAYMENT_GRACE', startAt: iso(now + HOUR) }, now)).toEqual({
      allowed: true,
      refund: false,
    })
  })

  it('PAID/CONFIRMED: đúng 12 giờ được hủy và hoàn tiền, 11 giờ 59 phút thì không', () => {
    expect(checkMemberCancel({ status: 'CONFIRMED', startAt: iso(now + 12 * HOUR) }, now)).toEqual({
      allowed: true,
      refund: true,
    })
    expect(checkMemberCancel({ status: 'PAID', startAt: iso(now + 12 * HOUR - 60_000) }, now)).toEqual({
      allowed: false,
      reason: 'WINDOW_CLOSED',
    })
  })

  it('trạng thái kết thúc không hủy được', () => {
    expect(checkMemberCancel({ status: 'COMPLETED', startAt: iso(now - HOUR) }, now)).toEqual({
      allowed: false,
      reason: 'INVALID_STATE',
    })
  })
})

describe('isResultWindowOpen ([endAt, endAt + 24h])', () => {
  const endAt = iso(now)
  it('trước endAt và sau endAt + 24h thì đóng', () => {
    expect(isResultWindowOpen({ status: 'CONFIRMED', endAt }, now - 1)).toBe(false)
    expect(isResultWindowOpen({ status: 'CONFIRMED', endAt }, now + 24 * HOUR + 1)).toBe(false)
  })
  it('trong khoảng thì mở, kể cả hai biên', () => {
    expect(isResultWindowOpen({ status: 'CONFIRMED', endAt }, now)).toBe(true)
    expect(isResultWindowOpen({ status: 'CONFIRMED', endAt }, now + 24 * HOUR)).toBe(true)
  })
  it('chỉ áp dụng cho đơn CONFIRMED', () => {
    expect(isResultWindowOpen({ status: 'PAID', endAt }, now + HOUR)).toBe(false)
  })
})

describe('canContinuePayment', () => {
  it('HOLD còn hạn thì tiếp tục được, hết hạn thì không', () => {
    const booking = {
      status: 'HOLD' as const,
      holdExpiresAt: iso(now + 60_000),
      graceExpiresAt: iso(now + 150_000),
    }
    expect(canContinuePayment(booking, now)).toBe(true)
    expect(canContinuePayment({ ...booking, holdExpiresAt: iso(now) }, now)).toBe(false)
  })
})

describe('canEditReview (Q12)', () => {
  it('chỉ sửa được trước editableUntil', () => {
    expect(canEditReview({ editableUntil: iso(Date.now() + 60_000) })).toBe(true)
    expect(canEditReview({ editableUntil: iso(Date.now() - 60_000) })).toBe(false)
    expect(canEditReview(null)).toBe(false)
  })
})

it('formatDuration', () => {
  expect(formatDuration(90)).toBe('1 giờ 30 phút')
  expect(formatDuration(120)).toBe('2 giờ')
})
