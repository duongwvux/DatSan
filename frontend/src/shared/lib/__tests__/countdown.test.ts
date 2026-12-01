import { formatCountdown, formatDurationLong, secondsUntil } from '../countdown'

describe('đếm ngược', () => {
  const now = new Date('2026-12-01T10:00:00Z').getTime()

  it('secondsUntil làm tròn lên và không âm', () => {
    expect(secondsUntil('2026-12-01T10:05:00Z', now)).toBe(300)
    expect(secondsUntil('2026-12-01T10:00:00.400Z', now)).toBe(1)
    expect(secondsUntil('2026-12-01T09:59:00Z', now)).toBe(0)
    expect(secondsUntil(null, now)).toBe(0)
  })

  it('formatCountdown hiển thị mm:ss, có giờ khi cần', () => {
    expect(formatCountdown(300)).toBe('05:00')
    expect(formatCountdown(90)).toBe('01:30')
    expect(formatCountdown(0)).toBe('00:00')
    expect(formatCountdown(3725)).toBe('1:02:05')
  })

  it('formatDurationLong cho hạn dài', () => {
    expect(formatDurationLong(45 * 60)).toBe('45 phút')
    expect(formatDurationLong(3 * 3600 + 20 * 60)).toBe('3 giờ 20 phút')
    expect(formatDurationLong(26 * 3600)).toBe('1 ngày 2 giờ')
  })
})
