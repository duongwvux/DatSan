import { paymentPhase } from '../payment-phase'

const now = new Date('2026-12-01T10:00:00Z').getTime()
const iso = (offsetSeconds: number) => new Date(now + offsetSeconds * 1000).toISOString()

describe('paymentPhase (HOLD 5 phút → PAYMENT_GRACE 90 giây)', () => {
  it('HOLD còn hạn → cho thanh toán', () => {
    expect(paymentPhase({ status: 'HOLD', holdExpiresAt: iso(120), graceExpiresAt: iso(210) }, now)).toBe(
      'hold',
    )
  })

  it('HOLD đã quá hạn giữ nhưng còn hạn đối soát → grace, kể cả khi tác vụ nền chưa chạy', () => {
    expect(paymentPhase({ status: 'HOLD', holdExpiresAt: iso(0), graceExpiresAt: iso(90) }, now)).toBe(
      'grace',
    )
    expect(
      paymentPhase({ status: 'PAYMENT_GRACE', holdExpiresAt: iso(-10), graceExpiresAt: iso(80) }, now),
    ).toBe('grace')
  })

  it('quá hạn đối soát → expired', () => {
    expect(
      paymentPhase({ status: 'PAYMENT_GRACE', holdExpiresAt: iso(-100), graceExpiresAt: iso(0) }, now),
    ).toBe('expired')
    expect(paymentPhase({ status: 'EXPIRED', holdExpiresAt: null, graceExpiresAt: null }, now)).toBe(
      'expired',
    )
  })

  it('đã thanh toán / đã hủy', () => {
    expect(paymentPhase({ status: 'PAID', holdExpiresAt: iso(100), graceExpiresAt: iso(190) }, now)).toBe(
      'paid',
    )
    expect(paymentPhase({ status: 'CANCELLED', holdExpiresAt: null, graceExpiresAt: null }, now)).toBe(
      'cancelled',
    )
  })
})
