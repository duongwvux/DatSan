import { readHashParam, safeRedirectPath } from '../navigation'

describe('safeRedirectPath', () => {
  it('giữ đường dẫn nội bộ', () => {
    expect(safeRedirectPath('/me/bookings?tab=upcoming')).toBe('/me/bookings?tab=upcoming')
  })

  it.each(['//evil.example', '/\\evil.example', 'https://evil.example', 'javascript:alert(1)', '', null, 42])(
    'chặn %s',
    (value) => {
      expect(safeRedirectPath(value, '/home')).toBe('/home')
    },
  )
})

describe('readHashParam', () => {
  it('đọc token trong fragment', () => {
    expect(readHashParam('#token=abc-123', 'token')).toBe('abc-123')
  })

  it('giải mã ký tự đã encode', () => {
    expect(readHashParam('#token=a%2Bb', 'token')).toBe('a+b')
  })

  it('trả null khi thiếu hoặc rỗng', () => {
    expect(readHashParam('', 'token')).toBeNull()
    expect(readHashParam('#token=', 'token')).toBeNull()
    expect(readHashParam('#other=1', 'token')).toBeNull()
  })
})
